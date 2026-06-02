param(
    [int]$TargetPid = 0,
    [string]$ResultName = "20260602-complete",
    [string]$GatewayPort = "6010",
    [string]$RedisPort = "6380",
    [string]$RedisPass = "12345678",
    [switch]$SkipAgentAttach
)

$ErrorActionPreference = "Stop"

$BaseDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = Resolve-Path (Join-Path $BaseDir "..\..\..")
$JProfilerHome = Join-Path $RepoRoot ".tools\JProfiler16"
$JProfilerBin = Join-Path $JProfilerHome "bin"
$JpEnable = Join-Path $JProfilerBin "jpenable.exe"
$JpController = Join-Path $JProfilerBin "jpcontroller.exe"
$JpDump = Join-Path $JProfilerBin "jpdump.exe"
$Config = Join-Path $JProfilerHome "config\config_template.xml"

if (-not (Test-Path $JpEnable)) {
    throw "JProfiler not found: $JProfilerHome"
}

if ($TargetPid -le 0) {
    $process = Get-CimInstance Win32_Process |
        Where-Object { $_.Name -like "java*" -and $_.CommandLine -like "*sss-aggregation-0.0.1-SNAPSHOT.jar*" } |
        Select-Object -First 1
    if ($null -eq $process) {
        throw "Cannot find sss-aggregation Java process. Start backend first or pass -TargetPid."
    }
    $TargetPid = [int]$process.ProcessId
}

$ReportDir = Join-Path $BaseDir "reports\$ResultName"
$WorkloadRoot = Join-Path $ReportDir "jmeter-workload-complete"
$WorkloadCsv = Join-Path $ReportDir "jmeter-workload-complete.csv"
$Snapshot = Join-Path $ReportDir "jprofiler-complete-core-workload-cpu-20260602.jps"
$HeapDump = Join-Path $ReportDir "jprofiler-complete-core-workload-heap-20260602.hprof"
$StartFile = Join-Path $ReportDir "jpcontroller-start-cpu.txt"
$StopFile = Join-Path $ReportDir "jpcontroller-stop-save-cpu.txt"

New-Item -ItemType Directory -Force -Path $ReportDir | Out-Null

Write-Host "Target JVM PID: $TargetPid"

if (-not $SkipAgentAttach) {
    Write-Host "Enabling JProfiler agent..."
    & $JpEnable -d $TargetPid -n -o -c $Config -i 82
}

Set-Content -LiteralPath $StartFile -Encoding ASCII -Value "startCPURecording true"
Set-Content -LiteralPath $StopFile -Encoding ASCII -Value @(
    "stopCPURecording",
    "saveSnapshot `"$Snapshot`""
)

if (Test-Path -LiteralPath $WorkloadCsv) {
    Remove-Item -LiteralPath $WorkloadCsv -Force
}
if (Test-Path -LiteralPath $WorkloadRoot) {
    Remove-Item -LiteralPath $WorkloadRoot -Recurse -Force
}
if (Test-Path -LiteralPath $Snapshot) {
    Remove-Item -LiteralPath $Snapshot -Force
}
if (Test-Path -LiteralPath $HeapDump) {
    Remove-Item -LiteralPath $HeapDump -Force
}

Write-Host "Starting JProfiler CPU recording..."
& $JpController -n -f $StartFile $TargetPid

$Scripts = @(
    "01-login-50threads.jmx",
    "02-query-user-50threads.jmx",
    "03-scheduling-task-50threads.jmx",
    "04-scheduling-result-50threads.jmx",
    "05-scheduling-calculate-50threads.jmx"
)

foreach ($Script in $Scripts) {
    $Jmx = Join-Path $RepoRoot "Dev\performance\jmeter\scripts\$Script"
    Write-Host "Running JMeter workload: $Script"
    & (Join-Path $RepoRoot "Dev\performance\jmeter\run-one-jmeter-script.ps1") `
        -Jmx $Jmx `
        -GatewayPort $GatewayPort `
        -RedisPort $RedisPort `
        -RedisPass $RedisPass `
        -ResultRoot $WorkloadRoot `
        -ResultsCsv $WorkloadCsv `
        -SkipHtml
}

Write-Host "Stopping JProfiler CPU recording and saving snapshot..."
& $JpController -n -f $StopFile $TargetPid

Write-Host "Creating heap dump..."
& $JpDump -p $TargetPid -a -f $HeapDump

Write-Host "JProfiler complete analysis finished."
Write-Host "Snapshot: $Snapshot"
Write-Host "Heap dump: $HeapDump"
Write-Host "Workload CSV: $WorkloadCsv"
