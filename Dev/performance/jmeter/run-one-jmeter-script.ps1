param(
    [Parameter(Mandatory = $true)]
    [string]$Jmx,
    [string]$JMeterHome = "",
    [string]$ResultRoot = "",
    [string]$ResultsCsv = "",
    [string]$GatewayProtocol = "http",
    [string]$GatewayHost = "127.0.0.1",
    [string]$GatewayPort = "6001",
    [string]$TestDataFile = "",
    [string]$RedisCli = "",
    [string]$RedisHost = "127.0.0.1",
    [string]$RedisPort = "6379",
    [string]$RedisPass = "",
    [switch]$SkipHtml
)

$ErrorActionPreference = "Stop"

$BaseDir = Split-Path -Parent $MyInvocation.MyCommand.Path
if ([string]::IsNullOrWhiteSpace($JMeterHome)) {
    $JMeterHome = (Resolve-Path (Join-Path $BaseDir "..\..\..\.tools\apache-jmeter-5.6.3")).Path
}
if ([string]::IsNullOrWhiteSpace($ResultRoot)) {
    $ResultRoot = Join-Path $BaseDir "results"
}
if ([string]::IsNullOrWhiteSpace($ResultsCsv)) {
    $ResultsCsv = Join-Path $BaseDir "results.csv"
}
if ([string]::IsNullOrWhiteSpace($TestDataFile)) {
    $TestDataFile = Join-Path $BaseDir "test-data.csv"
}
if ([string]::IsNullOrWhiteSpace($RedisCli)) {
    $RedisCli = Join-Path $BaseDir "redis-cli-wrapper.cmd"
}

function Get-Percentile {
    param(
        [double[]]$Values,
        [double]$Percentile
    )
    if ($Values.Count -eq 0) {
        return 0
    }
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

function Get-Threads {
    param([string]$Name)
    if ($Name -match "-(\d+)threads$") {
        return [int]$Matches[1]
    }
    return 0
}

function Get-TargetRows {
    param(
        [object[]]$Rows,
        [string]$TestPoint
    )
    if ($TestPoint -eq "login") {
        return @($Rows | Where-Object { $_.label -eq "POST login token" })
    }
    return @($Rows | Where-Object { $_.label -like "TARGET *" })
}

$jmeter = Join-Path $JMeterHome "bin\jmeter.bat"
if (-not (Test-Path $jmeter)) {
    throw "JMeter not found: $jmeter"
}
if (-not (Test-Path $Jmx)) {
    throw "JMX not found: $Jmx"
}
if (-not (Test-Path $TestDataFile)) {
    throw "Test data file not found: $TestDataFile"
}

New-Item -ItemType Directory -Force -Path $ResultRoot | Out-Null
if (-not (Test-Path $ResultsCsv)) {
    "runOrder,script,testPoint,threads,startTime,endTime,durationSeconds,samples,errors,errorRate,avgMs,minMs,maxMs,p90Ms,p95Ms,p99Ms,throughputPerSec,jtl,log,html,status,notes" |
        Set-Content -LiteralPath $ResultsCsv -Encoding UTF8
}

$scriptName = [System.IO.Path]::GetFileNameWithoutExtension($Jmx)
$testPoint = Get-TestPoint -Name $scriptName
$threads = Get-Threads -Name $scriptName
$runDir = Join-Path $ResultRoot ((Get-Date -Format "yyyyMMdd-HHmmss") + "-" + $scriptName)
New-Item -ItemType Directory -Force -Path $runDir | Out-Null

$jtl = Join-Path $runDir "$scriptName.jtl"
$log = Join-Path $runDir "$scriptName.log"
$html = Join-Path $runDir "$scriptName-html"

$existingRows = @()
if (Test-Path $ResultsCsv) {
    $existingRows = @(Import-Csv -LiteralPath $ResultsCsv -Encoding UTF8)
}
$runOrder = $existingRows.Count + 1

$start = Get-Date
$args = @(
    "-n", "-t", $Jmx, "-l", $jtl, "-j", $log,
    "-JgatewayProtocol=$GatewayProtocol",
    "-JgatewayHost=$GatewayHost",
    "-JgatewayPort=$GatewayPort",
    "-Jdata.file=$TestDataFile",
    "-Jredis.cli=$RedisCli",
    "-Jredis.host=$RedisHost",
    "-Jredis.port=$RedisPort",
    "-Jredis.pass=$RedisPass"
)
if (-not $SkipHtml) {
    $args += @("-e", "-o", $html)
}

Write-Host "RUN $scriptName"
& $jmeter @args
$exitCode = $LASTEXITCODE
$end = Get-Date

$status = if ($exitCode -eq 0) { "completed" } else { "jmeter_exit_$exitCode" }
$notes = ""
$samples = 0
$errors = 0
$errorRate = 0
$avgMs = 0
$minMs = 0
$maxMs = 0
$p90Ms = 0
$p95Ms = 0
$p99Ms = 0
$throughput = 0

if (Test-Path $jtl) {
    $rows = @(Import-Csv -LiteralPath $jtl -Encoding UTF8)
    $targetRows = @(Get-TargetRows -Rows $rows -TestPoint $testPoint)
    if ($targetRows.Count -eq 0) {
        $targetRows = $rows
        $notes = "No target-only rows found; summarized all samples."
    }
    $samples = $targetRows.Count
    if ($samples -gt 0) {
        $elapsed = @($targetRows | ForEach-Object { [double]$_.elapsed })
        $errors = @($targetRows | Where-Object { $_.success -ne "true" }).Count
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
    }
} else {
    $notes = "JTL not found."
}

$row = [PSCustomObject]@{
    runOrder = $runOrder
    script = ([System.IO.Path]::GetFileName($Jmx))
    testPoint = $testPoint
    threads = $threads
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
    notes = $notes
}

$row | Export-Csv -LiteralPath $ResultsCsv -Append -NoTypeInformation -Encoding UTF8

Write-Host "Result appended: $ResultsCsv"
Write-Host "JTL: $jtl"
Write-Host "Log: $log"
if (-not $SkipHtml) {
    Write-Host "HTML: $html"
}
Write-Host ("Summary: samples={0}, errors={1}, avgMs={2}, p95Ms={3}, throughput={4}/s" -f $samples, $errors, $avgMs, $p95Ms, $throughput)
