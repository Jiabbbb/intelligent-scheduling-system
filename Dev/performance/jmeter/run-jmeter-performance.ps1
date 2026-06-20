param(
    [string]$ResultName = "",
    [string]$OutputDir = "",
    [string]$Jmx = "",
    [string]$ScriptsDir = "",
    [string]$JMeterHome = "",
    [string]$GatewayProtocol = "http",
    [string]$GatewayHost = "127.0.0.1",
    [string]$GatewayPort = "6001",
    [string]$TestDataFile = "",
    [string]$RedisCli = "",
    [string]$RedisHost = "127.0.0.1",
    [string]$RedisPort = "6379",
    [string]$RedisPass = "12345678",
    [int[]]$ThreadLevels = @(1, 5, 10, 20, 35, 50, 80, 100, 600, 1200, 1600, 2000, 3000),
    [int]$ThreadsOverride = 0,
    [int]$Loops = 0,
    [switch]$Duration,
    [int]$DurationSeconds = 300,
    [int]$RampUpSeconds = 30,
    [switch]$CollectResources,
    [int]$SampleIntervalSeconds = 2,
    [switch]$SkipHtml
)

$ErrorActionPreference = "Stop"

$BaseDir = Split-Path -Parent $MyInvocation.MyCommand.Path
if ([string]::IsNullOrWhiteSpace($JMeterHome)) {
    $JMeterHome = (Resolve-Path (Join-Path $BaseDir "..\..\..\.tools\apache-jmeter-5.6.3")).Path
}
if ([string]::IsNullOrWhiteSpace($TestDataFile)) {
    $TestDataFile = Join-Path $BaseDir "test-data.csv"
}
if ([string]::IsNullOrWhiteSpace($RedisCli)) {
    $RedisCli = Join-Path $BaseDir "redis-cli-wrapper.cmd"
}
if ([string]::IsNullOrWhiteSpace($ResultName)) {
    $ResultName = if ($Duration) { "results-duration-" + (Get-Date -Format "yyyyMMdd-HHmmss") } else { "results-performance-" + (Get-Date -Format "yyyyMMdd-HHmmss") }
}
if ([string]::IsNullOrWhiteSpace($OutputDir)) {
    $OutputDir = $BaseDir
}

$JMeterBat = Join-Path $JMeterHome "bin\jmeter.bat"
$ResultsCsv = Join-Path $OutputDir "$ResultName.csv"
$ResultRoot = Join-Path $OutputDir $ResultName
$ResourceCsv = Join-Path $OutputDir "$ResultName-resource.csv"

if (-not (Test-Path $JMeterBat)) { throw "JMeter not found: $JMeterBat" }
if (-not (Test-Path $TestDataFile)) { throw "Test data file not found: $TestDataFile" }
New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null
if (Test-Path $ResultsCsv) { Remove-Item -LiteralPath $ResultsCsv -Force }
if (Test-Path $ResultRoot) { Remove-Item -LiteralPath $ResultRoot -Recurse -Force }
if (Test-Path $ResourceCsv) { Remove-Item -LiteralPath $ResourceCsv -Force }
New-Item -ItemType Directory -Force -Path $ResultRoot | Out-Null

function Get-Percentile {
    param([double[]]$Values, [double]$Percentile)
    if ($Values.Count -eq 0) { return 0 }
    $sorted = $Values | Sort-Object
    $index = [Math]::Ceiling(($Percentile / 100) * $sorted.Count) - 1
    $index = [Math]::Max(0, [Math]::Min($index, $sorted.Count - 1))
    return [double]$sorted[$index]
}

function Get-TestPoint {
    param([string]$Name)
    if ($Name -match "01-login") { return "login" }
    if ($Name -match "02-query-user") { return "query-user" }
    if ($Name -match "03-scheduling-task") { return "scheduling-task" }
    if ($Name -match "04-scheduling-result") { return "scheduling-result" }
    if ($Name -match "05-scheduling-calculate") { return "scheduling-calculate" }
    return "unknown"
}

function Get-ThreadsFromName {
    param([string]$Name)
    if ($Name -match "-(\d+)threads") { return [int]$Matches[1] }
    return 0
}

function Get-TargetRows {
    param([object[]]$Rows, [string]$TestPoint)
    if ($TestPoint -eq "login") {
        return @($Rows | Where-Object { $_.label -eq "POST login token" })
    }
    return @($Rows | Where-Object { $_.label -like "TARGET *" })
}

function Add-RunNote {
    param([System.Collections.Generic.List[string]]$Notes, [string]$Text)
    if (-not [string]::IsNullOrWhiteSpace($Text)) {
        $Notes.Add($Text) | Out-Null
    }
}

function Get-ServiceProcesses {
    $patterns = @(
        @{ service = "gateway"; pattern = "sss-gateway" },
        @{ service = "system"; pattern = "sss-system-server" },
        @{ service = "enterprise"; pattern = "sss-enterprise" },
        @{ service = "scheduling"; pattern = "shift-scheduling-calculate-service" },
        @{ service = "aggregation"; pattern = "sss-aggregation" }
    )
    foreach ($item in $patterns) {
        Get-CimInstance Win32_Process |
            Where-Object { $_.Name -eq "java.exe" -and $_.CommandLine -match $item.pattern } |
            ForEach-Object {
                [PSCustomObject]@{
                    Service = $item.service
                    Pid = [int]$_.ProcessId
                }
            }
    }
}

function Get-RedisMetrics {
    $metrics = @{ usedMemoryMb = ""; connectedClients = "" }
    try {
        $info = docker exec sss-real-it-redis redis-cli -a $RedisPass INFO memory 2>$null
        $used = ($info | Where-Object { $_ -match "^used_memory:" } | Select-Object -First 1)
        if ($used) {
            $metrics.usedMemoryMb = [math]::Round(([double](($used -split ":")[1].Trim())) / 1MB, 2)
        }
        $clients = docker exec sss-real-it-redis redis-cli -a $RedisPass INFO clients 2>$null
        $connected = ($clients | Where-Object { $_ -match "^connected_clients:" } | Select-Object -First 1)
        if ($connected) {
            $metrics.connectedClients = (($connected -split ":")[1].Trim())
        }
    } catch {
    }
    return $metrics
}

function Get-MysqlMetrics {
    $metrics = @{ threadsConnected = ""; questions = "" }
    try {
        $out = mysql -uroot -p123456 -N -e "SHOW GLOBAL STATUS WHERE Variable_name IN ('Threads_connected','Questions');" 2>$null
        foreach ($line in $out) {
            $parts = $line -split "\s+"
            if ($parts.Count -ge 2) {
                if ($parts[0] -eq "Threads_connected") { $metrics.threadsConnected = $parts[1] }
                if ($parts[0] -eq "Questions") { $metrics.questions = $parts[1] }
            }
        }
    } catch {
    }
    return $metrics
}

function Sample-Resources {
    param(
        [string]$Stage,
        [string]$TestPoint,
        [int]$Threads,
        [hashtable]$PreviousCpu,
        [datetime]$PreviousTime
    )
    $now = Get-Date
    $elapsed = [Math]::Max(0.001, ($now - $PreviousTime).TotalSeconds)
    $logicalCpu = [Environment]::ProcessorCount
    $redis = Get-RedisMetrics
    $mysql = Get-MysqlMetrics
    foreach ($svc in Get-ServiceProcesses) {
        try {
            $p = Get-Process -Id $svc.Pid -ErrorAction Stop
            $key = "$($svc.Service)-$($svc.Pid)"
            $lastCpu = if ($PreviousCpu.ContainsKey($key)) { [double]$PreviousCpu[$key] } else { [double]$p.CPU }
            $cpuPercent = [math]::Round((([double]$p.CPU - $lastCpu) / $elapsed / $logicalCpu) * 100, 2)
            $PreviousCpu[$key] = [double]$p.CPU
            $line = '{0},{1},{2},{3},{4},{5},{6},{7},{8},{9},{10},{11},{12},{13}' -f `
                $now.ToString("s"), $Stage, $TestPoint, $Threads, $svc.Service, $svc.Pid, $cpuPercent, `
                ([math]::Round($p.WorkingSet64 / 1MB, 2)), ([math]::Round($p.PrivateMemorySize64 / 1MB, 2)), `
                $p.Threads.Count, $redis["usedMemoryMb"], $redis["connectedClients"], $mysql["threadsConnected"], $mysql["questions"]
            Add-Content -LiteralPath $ResourceCsv -Value $line -Encoding UTF8
        } catch {
        }
    }
}

function Invoke-Jmx {
    param(
        [string]$JmxPath,
        [int]$Threads,
        [int]$RunLoops,
        [int]$RunDurationSeconds,
        [int]$RunRampUpSeconds
    )

    if (-not (Test-Path $JmxPath)) { throw "JMX not found: $JmxPath" }
    if (-not (Test-Path $ResultsCsv)) {
        "runOrder,script,testPoint,threads,startTime,endTime,durationSeconds,samples,errors,errorRate,avgMs,minMs,maxMs,p90Ms,p95Ms,p99Ms,throughputPerSec,jtl,log,html,status,notes" |
            Set-Content -LiteralPath $ResultsCsv -Encoding UTF8
    }

    $scriptName = [System.IO.Path]::GetFileNameWithoutExtension($JmxPath)
    $testPoint = Get-TestPoint -Name $scriptName
    if ($Threads -le 0) { $Threads = Get-ThreadsFromName -Name $scriptName }
    $runDir = Join-Path $ResultRoot ((Get-Date -Format "yyyyMMdd-HHmmss") + "-" + $scriptName + "-$Threads")
    New-Item -ItemType Directory -Force -Path $runDir | Out-Null

    $jtl = Join-Path $runDir "$scriptName.jtl"
    $log = Join-Path $runDir "$scriptName.log"
    $html = Join-Path $runDir "$scriptName-html"

    $existingRows = @(Import-Csv -LiteralPath $ResultsCsv -Encoding UTF8)
    $runOrder = $existingRows.Count + 1
    $stage = "$testPoint-$Threads"
    $previousCpu = @{}
    $previousTime = Get-Date
    if ($CollectResources) {
        Sample-Resources -Stage "$stage-before" -TestPoint $testPoint -Threads $Threads -PreviousCpu $previousCpu -PreviousTime $previousTime
        $previousTime = Get-Date
    }

    $args = @(
        "-n", "-t", $JmxPath, "-l", $jtl, "-j", $log,
        "-JgatewayProtocol=$GatewayProtocol",
        "-JgatewayHost=$GatewayHost",
        "-JgatewayPort=$GatewayPort",
        "-Jdata.file=$TestDataFile",
        "-Jredis.cli=$RedisCli",
        "-Jredis.host=$RedisHost",
        "-Jredis.port=$RedisPort",
        "-Jredis.pass=$RedisPass"
    )
    if ($Threads -gt 0) { $args += "-Jthreads=$Threads" }
    if ($RunLoops -gt 0) { $args += "-Jloops=$RunLoops" }
    if ($RunDurationSeconds -gt 0) { $args += "-Jtest.duration=$RunDurationSeconds" }
    if ($RunRampUpSeconds -gt 0) { $args += "-Jramp.up=$RunRampUpSeconds" }
    if (-not $SkipHtml) { $args += @("-e", "-o", $html) }

    Write-Host ("RUN {0} threads={1} loops={2} duration={3}" -f $scriptName, $Threads, $RunLoops, $RunDurationSeconds)
    $start = Get-Date
    $process = Start-Process -FilePath $JMeterBat -ArgumentList $args -PassThru -NoNewWindow

    while (-not $process.HasExited) {
        Start-Sleep -Seconds $SampleIntervalSeconds
        if ($CollectResources) {
            Sample-Resources -Stage $stage -TestPoint $testPoint -Threads $Threads -PreviousCpu $previousCpu -PreviousTime $previousTime
            $previousTime = Get-Date
        }
    }
    $process.WaitForExit()
    $exitCode = $process.ExitCode
    $end = Get-Date

    if ($CollectResources) {
        Sample-Resources -Stage "$stage-after" -TestPoint $testPoint -Threads $Threads -PreviousCpu $previousCpu -PreviousTime $previousTime
    }

    $status = if ($exitCode -eq 0) { "completed" } else { "jmeter_exit_$exitCode" }
    $noteList = [System.Collections.Generic.List[string]]::new()
    $samples = 0; $errors = 0; $errorRate = 0
    $avgMs = 0; $minMs = 0; $maxMs = 0; $p90Ms = 0; $p95Ms = 0; $p99Ms = 0; $throughput = 0

    if (Test-Path $jtl) {
        $rows = @(Import-Csv -LiteralPath $jtl -Encoding UTF8)
        $targetRows = @(Get-TargetRows -Rows $rows -TestPoint $testPoint)
        if ($targetRows.Count -eq 0) {
            $targetRows = $rows
            if ($status -eq "completed") { $status = "invalid_no_target_samples" }
            Add-RunNote -Notes $noteList -Text "No target-only rows found; summarized all samples."
        }
        $samples = $targetRows.Count
        if ($samples -gt 0) {
            $elapsed = @($targetRows | ForEach-Object { [double]$_.elapsed })
            $failedRows = @($targetRows | Where-Object { $_.success -ne "true" })
            $errors = $failedRows.Count
            $errorRate = [math]::Round($errors / [Math]::Max(1, $samples), 4)
            $avgMs = [math]::Round(($elapsed | Measure-Object -Average).Average, 2)
            $minMs = [math]::Round(($elapsed | Measure-Object -Minimum).Minimum, 2)
            $maxMs = [math]::Round(($elapsed | Measure-Object -Maximum).Maximum, 2)
            $p90Ms = [math]::Round((Get-Percentile -Values $elapsed -Percentile 90), 2)
            $p95Ms = [math]::Round((Get-Percentile -Values $elapsed -Percentile 95), 2)
            $p99Ms = [math]::Round((Get-Percentile -Values $elapsed -Percentile 99), 2)
            $first = @($targetRows | ForEach-Object { [Int64]$_.timeStamp } | Sort-Object | Select-Object -First 1)
            $last = @($targetRows | ForEach-Object { [Int64]$_.timeStamp + [Int64]$_.elapsed } | Sort-Object | Select-Object -Last 1)
            $durationSec = [Math]::Max(0.001, (($last[0] - $first[0]) / 1000.0))
            $throughput = [math]::Round($samples / $durationSec, 2)
            if ($failedRows.Count -gt 0) {
                $failureCodes = @(
                    $failedRows |
                        Group-Object responseCode |
                        Sort-Object Count -Descending |
                        ForEach-Object { "{0}={1}" -f $_.Name, $_.Count }
                )
                Add-RunNote -Notes $noteList -Text ("Target failure response codes: " + ($failureCodes -join "; "))
                if ($status -eq "completed") { $status = "completed_with_target_errors" }
            }
        }
    } else {
        if ($status -eq "completed") { $status = "invalid_missing_jtl" }
        Add-RunNote -Notes $noteList -Text "JTL not found."
    }

    [PSCustomObject]@{
        runOrder = $runOrder
        script = ([System.IO.Path]::GetFileName($JmxPath))
        testPoint = $testPoint
        threads = $Threads
        startTime = $start.ToString("s")
        endTime = $end.ToString("s")
        durationSeconds = [math]::Round(($end - $start).TotalSeconds, 2)
        samples = $samples
        errors = $errors
        errorRate = $errorRate
        avgMs = $avgMs
        minMs = $minMs
        maxMs = $maxMs
        p90Ms = $p90Ms
        p95Ms = $p95Ms
        p99Ms = $p99Ms
        throughputPerSec = $throughput
        jtl = $jtl
        log = $log
        html = if ($SkipHtml) { "" } else { $html }
        status = $status
        notes = ($noteList -join " ")
    } | Export-Csv -LiteralPath $ResultsCsv -Append -NoTypeInformation -Encoding UTF8
}

if ($CollectResources) {
    "timestamp,stage,testPoint,threads,service,pid,cpuPercent,workingSetMb,privateMemoryMb,threadCount,redisUsedMemoryMb,redisConnectedClients,mysqlThreadsConnected,mysqlQuestions" |
        Set-Content -LiteralPath $ResourceCsv -Encoding UTF8
}

if (-not [string]::IsNullOrWhiteSpace($Jmx)) {
    Invoke-Jmx -JmxPath $Jmx -Threads $ThreadsOverride -RunLoops $Loops -RunDurationSeconds 0 -RunRampUpSeconds 0
} elseif ($Duration) {
    if ([string]::IsNullOrWhiteSpace($ScriptsDir)) { $ScriptsDir = Join-Path $BaseDir "scripts-duration" }
    Get-ChildItem $ScriptsDir -Filter "*.jmx" |
        Sort-Object Name |
        ForEach-Object {
            Invoke-Jmx -JmxPath $_.FullName -Threads 0 -RunLoops 0 -RunDurationSeconds $DurationSeconds -RunRampUpSeconds $RampUpSeconds
        }
} else {
    if ([string]::IsNullOrWhiteSpace($ScriptsDir)) { $ScriptsDir = Join-Path $BaseDir "scripts" }
    $baseScripts = @(
        "01-login-1threads.jmx",
        "02-query-user-1threads.jmx",
        "03-scheduling-task-1threads.jmx",
        "04-scheduling-result-1threads.jmx",
        "05-scheduling-calculate-1threads.jmx"
    )
    foreach ($script in $baseScripts) {
        $jmxPath = Join-Path $ScriptsDir $script
        foreach ($threads in $ThreadLevels) {
            Invoke-Jmx -JmxPath $jmxPath -Threads $threads -RunLoops $Loops -RunDurationSeconds 0 -RunRampUpSeconds 0
            Start-Sleep -Seconds 3
        }
    }
}

Write-Host "JMeter performance execution completed."
Write-Host "Summary CSV: $ResultsCsv"
if ($CollectResources) { Write-Host "Resource CSV: $ResourceCsv" }
Write-Host "Result root: $ResultRoot"
