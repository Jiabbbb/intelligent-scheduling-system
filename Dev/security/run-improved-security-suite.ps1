param(
    [string]$ProjectRoot = "",
    [string]$MavenRepository = "",
    [switch]$SkipBusinessTests,
    [switch]$SkipZap,
    [switch]$SkipTrivy
)

$ErrorActionPreference = "Stop"
if ([string]::IsNullOrWhiteSpace($ProjectRoot)) {
    $ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
}
$root = Join-Path $ProjectRoot "Dev\security"

# 成熟工具是主体：通用DAST、依赖、密钥和配置扫描。
& (Join-Path $root "run-standard-security-tools.ps1") -ProjectRoot $ProjectRoot -MavenRepository $MavenRepository -SkipZap:$SkipZap -SkipTrivy:$SkipTrivy

# 自写代码是补充：只处理通用工具无法理解的业务认证和授权语义。
if (-not $SkipBusinessTests) {
    & (Join-Path $root "run-security-tests.ps1") -ProjectRoot $ProjectRoot
}

Write-Host "改进后的安全测试套件执行完成。"

