param(
    [string]$JMeterHome = "",
    [string]$ScriptsDir = "",
    [string]$ResultRoot = "",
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
if ([string]::IsNullOrWhiteSpace($ScriptsDir)) {
    $ScriptsDir = Join-Path $BaseDir "scripts"
}
if ([string]::IsNullOrWhiteSpace($ResultRoot)) {
    $ResultRoot = Join-Path $BaseDir "results"
}
if ([string]::IsNullOrWhiteSpace($TestDataFile)) {
    $TestDataFile = Join-Path $BaseDir "test-data.csv"
}
if ([string]::IsNullOrWhiteSpace($RedisCli)) {
    $RedisCli = Join-Path $BaseDir "redis-cli-wrapper.cmd"
}

$jmeter = Join-Path $JMeterHome "bin\jmeter.bat"
if (-not (Test-Path $jmeter)) {
    throw "JMeter not found: $jmeter"
}
if (-not (Test-Path $ScriptsDir)) {
    throw "Scripts directory not found: $ScriptsDir"
}
if (-not (Test-Path $TestDataFile)) {
    throw "Test data file not found: $TestDataFile"
}

$runRoot = Join-Path $ResultRoot ("interface-scripts-" + (Get-Date -Format "yyyyMMdd-HHmmss"))
New-Item -ItemType Directory -Force -Path $runRoot | Out-Null

$index = New-Object System.Collections.Generic.List[object]
Get-ChildItem -LiteralPath $ScriptsDir -Filter "*.jmx" | Sort-Object Name | ForEach-Object {
    $name = [System.IO.Path]::GetFileNameWithoutExtension($_.Name)
    $jtl = Join-Path $runRoot "$name.jtl"
    $log = Join-Path $runRoot "$name.log"
    $html = Join-Path $runRoot "$name-html"

    $args = @(
        "-n", "-t", $_.FullName, "-l", $jtl, "-j", $log,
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

    Write-Host "RUN $name"
    & $jmeter @args
    $exit = $LASTEXITCODE

    $index.Add([PSCustomObject]@{
        name = $name
        jmx = $_.FullName
        jtl = $jtl
        log = $log
        html = if ($SkipHtml) { "" } else { $html }
        exitCode = $exit
    })
}

$indexPath = Join-Path $runRoot "run-index.csv"
$index | Export-Csv -LiteralPath $indexPath -NoTypeInformation -Encoding UTF8

Write-Host "Run root: $runRoot"
Write-Host "Run index: $indexPath"
