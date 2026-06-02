param(
    [string]$ResultName = "",
    [string]$GatewayPort = "6010",
    [string]$RedisPort = "6380",
    [string]$RedisPass = "12345678",
    [switch]$SkipHtml
)

$ErrorActionPreference = "Stop"

$BaseDir = Split-Path -Parent $MyInvocation.MyCommand.Path
if ([string]::IsNullOrWhiteSpace($ResultName)) {
    $ResultName = "results-" + (Get-Date -Format "yyyyMMdd-HHmmss")
}

$csv = Join-Path $BaseDir "$ResultName.csv"
$root = Join-Path $BaseDir $ResultName
if (Test-Path $csv) {
    Remove-Item -LiteralPath $csv -Force
}
if (Test-Path $root) {
    Remove-Item -LiteralPath $root -Recurse -Force
}

Get-ChildItem (Join-Path $BaseDir "scripts") -Filter "*.jmx" |
    Sort-Object Name |
    ForEach-Object {
        $args = @{
            Jmx = $_.FullName
            GatewayPort = $GatewayPort
            RedisPort = $RedisPort
            RedisPass = $RedisPass
            ResultRoot = $root
            ResultsCsv = $csv
        }
        if ($SkipHtml) {
            . (Join-Path $BaseDir "run-one-jmeter-script.ps1") @args -SkipHtml
        } else {
            . (Join-Path $BaseDir "run-one-jmeter-script.ps1") @args
        }
    }

Write-Host "Performance suite completed."
Write-Host "Summary CSV: $csv"
Write-Host "Result root: $root"
