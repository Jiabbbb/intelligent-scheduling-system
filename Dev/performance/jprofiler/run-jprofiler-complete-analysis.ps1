param(
    [int]$TargetPid = 0,
    [string]$ResultName = "20260602-complete",
    [string]$GatewayPort = "6010",
    [string]$RedisPort = "6380",
    [string]$RedisPass = "12345678",
    [int[]]$ThreadLevels = @(1, 20, 50, 100, 600, 1200, 1600, 2000),
    [switch]$SkipAgentAttach
)

$ErrorActionPreference = "Stop"

$BaseDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = Resolve-Path (Join-Path $BaseDir "..\..\..")
$JProfilerHome = Join-Path $RepoRoot ".tools\JProfiler16"
$JProfilerBin = Join-Path $JProfilerHome "bin"
$JpEnable = Join-Path $JProfilerBin "jpenable.exe"
$JpController = Join-Path $JProfilerBin "jpcontroller.exe"
$Config = Join-Path $JProfilerHome "config\config_template.xml"

if (-not (Test-Path $JpEnable)) {
    throw "JProfiler not found: $JProfilerHome"
}

$ProcessPatterns = @(
    @{ Service = "gateway"; Pattern = "sss-gateway" },
    @{ Service = "system"; Pattern = "sss-system-server" },
    @{ Service = "enterprise"; Pattern = "sss-enterprise" },
    @{ Service = "scheduling"; Pattern = "shift-scheduling-calculate-service" },
    @{ Service = "aggregation"; Pattern = "sss-aggregation" }
)

$Targets = @()
if ($TargetPid -le 0) {
    foreach ($item in $ProcessPatterns) {
        $matches = Get-CimInstance Win32_Process |
            Where-Object { $_.Name -like "java*" -and $_.CommandLine -match $item.Pattern }
        foreach ($process in $matches) {
            $Targets += [PSCustomObject]@{
                Service = $item.Service
                Pid = [int]$process.ProcessId
            }
        }
    }
    if ($Targets.Count -eq 0) {
        throw "Cannot find backend Java processes. Start backend first or pass -TargetPid."
    }
} else {
    $Targets += [PSCustomObject]@{
        Service = "target"
        Pid = $TargetPid
    }
}

$ReportDir = Join-Path $BaseDir "reports\$ResultName"
$WorkloadRoot = Join-Path $ReportDir "jmeter-workload-complete"
$WorkloadCsv = Join-Path $ReportDir "jmeter-workload-complete.csv"

New-Item -ItemType Directory -Force -Path $ReportDir | Out-Null

Write-Host "Target JVM processes:"
$Targets | ForEach-Object { Write-Host ("- {0}: PID {1}" -f $_.Service, $_.Pid) }

if (Test-Path -LiteralPath $WorkloadCsv) {
    Remove-Item -LiteralPath $WorkloadCsv -Force
}
if (Test-Path -LiteralPath $WorkloadRoot) {
    Remove-Item -LiteralPath $WorkloadRoot -Recurse -Force
}
$RecordingPlans = @()
foreach ($target in $Targets) {
    $safeService = $target.Service -replace "[^A-Za-z0-9_-]", "-"
    $snapshot = Join-Path $ReportDir ("jprofiler-complete-core-workload-{0}-{1}-cpu-20260602.jps" -f $safeService, $target.Pid)
    $startFile = Join-Path $ReportDir ("jpcontroller-start-cpu-{0}-{1}.txt" -f $safeService, $target.Pid)
    $stopFile = Join-Path $ReportDir ("jpcontroller-stop-save-cpu-{0}-{1}.txt" -f $safeService, $target.Pid)

    Set-Content -LiteralPath $startFile -Encoding ASCII -Value "startCPURecording true"
    Set-Content -LiteralPath $stopFile -Encoding ASCII -Value @(
        "stopCPURecording",
        "saveSnapshot `"$snapshot`""
    )
    if (Test-Path -LiteralPath $snapshot) {
        Remove-Item -LiteralPath $snapshot -Force
    }

    $RecordingPlans += [PSCustomObject]@{
        Service = $target.Service
        Pid = $target.Pid
        Snapshot = $snapshot
        StartFile = $startFile
        StopFile = $stopFile
    }
}

if (-not $SkipAgentAttach) {
    foreach ($plan in $RecordingPlans) {
        Write-Host ("Enabling JProfiler agent for {0} PID {1}..." -f $plan.Service, $plan.Pid)
        & $JpEnable -d $plan.Pid -n -o -c $Config -i 82
    }
}

Write-Host "Starting JProfiler CPU recording..."
foreach ($plan in $RecordingPlans) {
    & $JpController -n -f $plan.StartFile $plan.Pid
}

Write-Host ("Running JMeter workload: five core interfaces, thread levels {0}..." -f ($ThreadLevels -join ","))
& (Join-Path $RepoRoot "Dev\performance\jmeter\run-jmeter-performance.ps1") `
    -ResultName "jmeter-workload-complete" `
    -OutputDir $ReportDir `
    -GatewayPort $GatewayPort `
    -RedisPort $RedisPort `
    -RedisPass $RedisPass `
    -ThreadLevels $ThreadLevels `
    -SkipHtml

Write-Host "Stopping JProfiler CPU recording and saving snapshots..."
foreach ($plan in $RecordingPlans) {
    & $JpController -n -f $plan.StopFile $plan.Pid
}

Write-Host "JProfiler complete analysis finished."
foreach ($plan in $RecordingPlans) {
    Write-Host ("Snapshot ({0} PID {1}): {2}" -f $plan.Service, $plan.Pid, $plan.Snapshot)
}
Write-Host "Workload CSV: $WorkloadCsv"
