param(
    [int]$TargetPid = 0,
    [string]$ResultName = "",
    [string]$GatewayPort = "6010",
    [string]$RedisPort = "6380",
    [string]$RedisPass = "12345678",
    [int]$RecordSeconds = 330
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

if ([string]::IsNullOrWhiteSpace($ResultName)) {
    $ResultName = Get-Date -Format "yyyyMMdd-HHmmss"
}

$ReportDir = Join-Path $BaseDir "reports\$ResultName"
New-Item -ItemType Directory -Force -Path $ReportDir | Out-Null

$Snapshot = Join-Path $ReportDir "jprofiler-aggregation-load-cpu-$ResultName.jps"
$HeapDump = Join-Path $ReportDir "jprofiler-aggregation-heap-$ResultName.hprof"
$CommandFile = Join-Path $ReportDir "jpcontroller-load-cpu-commands.txt"
$Stdout = Join-Path $ReportDir "jpcontroller-load-cpu.stdout.txt"
$Stderr = Join-Path $ReportDir "jpcontroller-load-cpu.stderr.txt"
$WorkloadCsv = Join-Path $ReportDir "jmeter-workload-during-jprofiler-cpu.csv"
$WorkloadRoot = Join-Path $ReportDir "jmeter-workload-cpu"

Write-Host "Target JVM PID: $TargetPid"
Write-Host "Enabling JProfiler agent..."
& $JpEnable -d $TargetPid -n -o -c $Config -i 82

@"
startCPURecording true
sleep $RecordSeconds
stopCPURecording
saveSnapshot "$Snapshot"
"@ | Set-Content -LiteralPath $CommandFile -Encoding ASCII

Write-Host "Starting JProfiler CPU recording..."
$controller = Start-Process -FilePath $JpController `
    -ArgumentList @("-n", "-f", $CommandFile, "$TargetPid") `
    -WindowStyle Hidden `
    -PassThru `
    -RedirectStandardOutput $Stdout `
    -RedirectStandardError $Stderr

Start-Sleep -Seconds 10

Write-Host "Running JMeter workload during JProfiler recording..."
if (Test-Path $WorkloadCsv) {
    Remove-Item -LiteralPath $WorkloadCsv -Force
}
if (Test-Path $WorkloadRoot) {
    Remove-Item -LiteralPath $WorkloadRoot -Recurse -Force
}

& (Join-Path $RepoRoot "Dev\performance\jmeter\run-one-jmeter-script.ps1") `
    -Jmx (Join-Path $RepoRoot "Dev\performance\jmeter\scripts\01-login-50threads.jmx") `
    -GatewayPort $GatewayPort `
    -RedisPort $RedisPort `
    -RedisPass $RedisPass `
    -ResultRoot $WorkloadRoot `
    -ResultsCsv $WorkloadCsv `
    -SkipHtml

Wait-Process -Id $controller.Id

Write-Host "Creating heap dump with JProfiler jpdump..."
if (Test-Path $HeapDump) {
    Remove-Item -LiteralPath $HeapDump -Force
}
& $JpDump -p $TargetPid -a -f $HeapDump

Write-Host "JProfiler analysis completed."
Write-Host "Snapshot: $Snapshot"
Write-Host "Heap dump: $HeapDump"
Write-Host "Workload CSV: $WorkloadCsv"
