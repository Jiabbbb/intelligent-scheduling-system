param(
    [string]$ProjectRoot = "",
    [string]$ResultRoot = "",
    [string]$MavenRepository = "",
    [int]$ZapSpiderMinutes = 1,
    [switch]$SkipZap,
    [switch]$SkipTrivy
)

$ErrorActionPreference = "Stop"
if ([string]::IsNullOrWhiteSpace($ProjectRoot)) {
    $ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
}
$ZapImage = "zaproxy/zap-stable:latest"
$TrivyImage = "aquasec/trivy:latest"
if ([string]::IsNullOrWhiteSpace($MavenRepository)) {
    $MavenRepository = @(
        (Join-Path $env:USERPROFILE ".m2\repository"),
        "D:\apache-maven-3.9.9\repository"
    ) | Where-Object { Test-Path -LiteralPath $_ } | Select-Object -First 1
}
if ([string]::IsNullOrWhiteSpace($ResultRoot)) {
    $ResultRoot = Join-Path $ProjectRoot ("标准安全工具扫描结果-" + (Get-Date -Format "yyyyMMdd-HHmmss"))
}
$null = New-Item -ItemType Directory -Path $ResultRoot -Force

function Invoke-DockerTool {
    param([string]$Name, [string[]]$Arguments)
    Write-Host ""
    Write-Host "========== $Name =========="
    & docker @Arguments | Out-Host
    $code = $LASTEXITCODE
    Write-Host "$Name exit code: $code"
    return $code
}

function Get-ZapAlerts {
    param([string]$Path, [string]$TargetName)
    if (-not (Test-Path -LiteralPath $Path)) { return @() }
    $doc = Get-Content -LiteralPath $Path -Raw -Encoding UTF8 | ConvertFrom-Json
    return @(
        foreach ($site in @($doc.site)) {
            foreach ($alert in @($site.alerts)) {
                [pscustomobject]@{
                    Tool = "OWASP ZAP"
                    Target = $TargetName
                    Severity = switch ([string]$alert.riskcode) {
                        "3" { "High" }; "2" { "Medium" }; "1" { "Low" }; default { "Informational" }
                    }
                    Name = [string]$alert.name
                    Count = @($alert.instances).Count
                    FixedVersion = ""
                }
            }
        }
    )
}

function Get-TrivyFindings {
    param([string]$Path)
    if (-not (Test-Path -LiteralPath $Path)) { return @() }
    $doc = Get-Content -LiteralPath $Path -Raw -Encoding UTF8 | ConvertFrom-Json
    return @(
        foreach ($result in @($doc.Results)) {
            foreach ($item in @($result.Vulnerabilities)) {
                if ($null -eq $item) { continue }
                [pscustomobject]@{
                    Tool = "Trivy-Vulnerability"
                    Target = [string]$result.Target
                    Severity = (Get-Culture).TextInfo.ToTitleCase(([string]$item.Severity).ToLower())
                    Name = "{0} {1}" -f $item.VulnerabilityID, $item.PkgName
                    Count = 1
                    FixedVersion = [string]$item.FixedVersion
                }
            }
            foreach ($item in @($result.Secrets)) {
                if ($null -eq $item) { continue }
                [pscustomobject]@{
                    Tool = "Trivy-Secret"
                    Target = [string]$result.Target
                    Severity = (Get-Culture).TextInfo.ToTitleCase(([string]$item.Severity).ToLower())
                    Name = "{0} (line {1})" -f $item.Title, $item.StartLine
                    Count = 1
                    FixedVersion = ""
                }
            }
            foreach ($item in @($result.Misconfigurations)) {
                if ($null -eq $item) { continue }
                [pscustomobject]@{
                    Tool = "Trivy-Misconfiguration"
                    Target = [string]$result.Target
                    Severity = (Get-Culture).TextInfo.ToTitleCase(([string]$item.Severity).ToLower())
                    Name = "{0} {1}" -f $item.ID, $item.Title
                    Count = 1
                    FixedVersion = ""
                }
            }
        }
    )
}

function Escape-Cell([object]$Value) {
    if ($null -eq $Value) { return "" }
    return ([string]$Value).Replace("|", "\|").Replace("`r", " ").Replace("`n", " ").Trim()
}

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) { throw "Docker未安装。" }
docker info *> $null
if ($LASTEXITCODE -ne 0) { throw "Docker Desktop未启动。" }

$runs = New-Object System.Collections.Generic.List[object]
if (-not $SkipZap) {
    foreach ($target in @(
        @{ Name = "frontend"; Url = "http://host.docker.internal:6090" },
        @{ Name = "system-service"; Url = "http://host.docker.internal:6000/swagger-ui.html" }
    )) {
        $args = @(
            "run", "--rm", "--add-host", "host.docker.internal:host-gateway",
            "--mount", "type=bind,source=$ResultRoot,target=/zap/wrk",
            $ZapImage, "zap-baseline.py", "-t", $target.Url,
            "-m", [string]$ZapSpiderMinutes, "-a", "-I", "-s",
            "-J", "zap-$($target.Name).json", "-r", "zap-$($target.Name).html",
            "-w", "zap-$($target.Name).md", "-x", "zap-$($target.Name).xml"
        )
        $code = Invoke-DockerTool "OWASP ZAP $($target.Name)" $args
        $runs.Add([pscustomobject]@{ Tool = "OWASP ZAP"; Target = $target.Name; ExitCode = $code })
    }
}

if (-not $SkipTrivy) {
    $trivyTargets = @(
        @{ Name = "backend"; Path = (Join-Path $ProjectRoot "Dev\backend\smart-scheduling-system-server") },
        @{ Name = "frontend"; Path = (Join-Path $ProjectRoot "Dev\frontend\smart-scheduling-system-front") }
    )
    foreach ($target in $trivyTargets) {
        $args = @("run", "--rm")
        if ($target.Name -eq "backend" -and (Test-Path -LiteralPath $MavenRepository)) {
            $args += @("--mount", "type=bind,source=$MavenRepository,target=/root/.m2/repository,readonly")
        }
        $args += @(
            "--mount", "type=bind,source=$($target.Path),target=/src,readonly",
            "--mount", "type=bind,source=$ResultRoot,target=/reports",
            "--mount", "type=volume,source=sss-trivy-cache,target=/root/.cache/trivy",
            $TrivyImage, "fs", "--scanners", "vuln,secret,misconfig",
            "--format", "json", "--output", "/reports/trivy-$($target.Name).json",
            "--timeout", "20m", "--skip-dirs", "**/node_modules", "--skip-dirs", "**/target",
            "--skip-dirs", "**/dist", "--skip-dirs", "**/reports", "--skip-dirs", "**/logs", "/src"
        )
        if ($target.Name -eq "backend") {
            $args = $args[0..($args.Count - 2)] + @("--offline-scan") + $args[-1]
        }
        $code = Invoke-DockerTool "Trivy $($target.Name)" $args
        $runs.Add([pscustomobject]@{ Tool = "Trivy"; Target = $target.Name; ExitCode = $code })
    }
}

$zap = @()
$zap += Get-ZapAlerts (Join-Path $ResultRoot "zap-frontend.json") "frontend"
$zap += Get-ZapAlerts (Join-Path $ResultRoot "zap-system-service.json") "system-service"
$trivy = @()
$trivy += Get-TrivyFindings (Join-Path $ResultRoot "trivy-backend.json")
$trivy += Get-TrivyFindings (Join-Path $ResultRoot "trivy-frontend.json")
$all = @($zap) + @($trivy)
$all | Export-Csv -LiteralPath (Join-Path $ResultRoot "standard-security-findings.csv") -NoTypeInformation -Encoding UTF8
if ($runs.Count -gt 0) {
    $runs | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $ResultRoot "tool-run-summary.json") -Encoding UTF8
}

$trivyVulnerabilities = @($trivy | Where-Object Tool -eq "Trivy-Vulnerability")
$uniqueTrivyPackages = @($trivyVulnerabilities | Sort-Object Name -Unique)
$uniqueTrivyCves = @($trivyVulnerabilities | ForEach-Object { ($_.Name -split " ")[0] } | Sort-Object -Unique)
$uniqueZapAlerts = @($zap | Sort-Object Name -Unique)
$deduplicatedFindings = @($uniqueTrivyPackages) + @($uniqueZapAlerts)

$order = @{ Critical = 0; High = 1; Medium = 2; Low = 3; Informational = 4; Unknown = 5 }
$counts = foreach ($severity in @("Critical", "High", "Medium", "Low", "Informational", "Unknown")) {
    [pscustomobject]@{ Severity = $severity; Count = @($deduplicatedFindings | Where-Object Severity -eq $severity).Count }
}
$top = @($deduplicatedFindings | Sort-Object @{ Expression = { $order[$_.Severity] } }, Tool, Name | Select-Object -First 50)

$lines = @(
    "# 智能排班系统标准安全工具扫描报告", "",
    "生成时间：$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')", "",
    "## 1. 工具与范围", "",
    "| 工具 | 测试类型 | 扫描范围 |", "| --- | --- | --- |",
    "| OWASP ZAP Stable | DAST动态应用安全测试 | 前端6090、系统服务6000 Swagger入口 |",
    "| Trivy | SCA、密钥与配置扫描 | 项目文件、依赖描述和配置文件 |", "",
    "> ZAP使用Baseline被动扫描，不执行删除、暴力破解或主动攻击。业务越权由项目专属脚本补充。", "",
    "## 2. 结果汇总", "", "| 严重度 | 发现数 |", "| --- | ---: |"
)
$lines += $counts | ForEach-Object { "| $($_.Severity) | $($_.Count) |" }
$lines += "", "ZAP原始告警：$($zap.Count)项，按目标和名称去重后$($uniqueZapAlerts.Count)项；Trivy依赖漏洞原始命中：$($trivyVulnerabilities.Count)次，按CVE与组件去重后$($uniqueTrivyPackages.Count)项，唯一CVE为$($uniqueTrivyCves.Count)项。", "",
    "## 3. 主要发现（最多50项）", "", "| 工具 | 严重度 | 目标 | 发现 | 修复版本/实例数 |",
    "| --- | --- | --- | --- | --- |"
$lines += $top | ForEach-Object {
    $extra = if ($_.Tool -eq "OWASP ZAP") { "实例=$($_.Count)" } elseif ($_.FixedVersion) { "修复版本=$($_.FixedVersion)" } else { "未标明" }
    "| $(Escape-Cell $_.Tool) | $(Escape-Cell $_.Severity) | $(Escape-Cell $_.Target) | $(Escape-Cell $_.Name) | $(Escape-Cell $extra) |"
}
$lines += "", "## 4. 原始证据", "",
    "- `zap-frontend.html/json/xml/md`：前端ZAP报告。",
    "- `zap-system-service.html/json/xml/md`：系统服务ZAP报告。",
    "- `trivy-backend.json`、`trivy-frontend.json`：Trivy原始报告。",
    "- `standard-security-findings.csv`：统一发现清单。", "",
    "## 5. 结论边界", "",
    "成熟工具发现通用Web、依赖、密钥和配置问题；认证绕过、门店越权等业务语义仍需项目专属脚本验证。"

$report = Join-Path $ResultRoot "标准安全工具扫描报告.md"
$lines | Set-Content -LiteralPath $report -Encoding UTF8
Write-Host ""
Write-Host "标准工具扫描完成：$ResultRoot"
Write-Host "ZAP发现=$($zap.Count)，Trivy发现=$($trivy.Count)，合计=$($all.Count)"

$failedRuns = @($runs | Where-Object ExitCode -ne 0)
if ($failedRuns.Count -gt 0) {
    $failedNames = ($failedRuns | ForEach-Object { "$($_.Tool)/$($_.Target)=$($_.ExitCode)" }) -join ", "
    throw "标准安全工具存在执行失败：$failedNames。已保留成功工具的报告，请修复后重跑。"
}
