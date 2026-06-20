param(
    [string]$BackendRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path,
    [switch]$Execute,
    [switch]$ClassLevel,
    [switch]$IncludeFailsafe
)

$ErrorActionPreference = "Stop"

function Convert-ToMavenSelector {
    param(
        [string]$ClassName,
        [string]$MethodName,
        [bool]$ClassLevelOnly
    )

    if ($ClassLevelOnly -or [string]::IsNullOrWhiteSpace($MethodName)) {
        return $ClassName
    }

    # Parameterized JUnit names in XML may contain suffixes such as [0] or (case).
    # Maven -Dtest expects the actual Java method name.
    $cleanMethod = ($MethodName -replace "\[.*$", "") -replace "\(.*$", ""
    return "$ClassName#$cleanMethod"
}

function Get-ModulePathFromReport {
    param([string]$ReportPath)

    $relative = $ReportPath.Substring($BackendRoot.Length).TrimStart("\", "/")
    $parts = $relative -split "[\\/]"
    $targetIndex = [Array]::IndexOf($parts, "target")
    if ($targetIndex -le 0) {
        throw "Cannot locate module path for report: $ReportPath"
    }

    return ($parts[0..($targetIndex - 1)] -join "/")
}

function Get-FailedTestCases {
    param([string]$ReportKind)

    $reportDirName = if ($ReportKind -eq "failsafe") { "failsafe-reports" } else { "surefire-reports" }
    $reports = Get-ChildItem -Path $BackendRoot -Recurse -File -Filter "TEST-*.xml" |
        Where-Object { $_.FullName -match "[\\/]target[\\/]$reportDirName[\\/]" }

    foreach ($report in $reports) {
        [xml]$xml = Get-Content -LiteralPath $report.FullName
        $modulePath = Get-ModulePathFromReport -ReportPath $report.FullName

        foreach ($testcase in $xml.testsuite.testcase) {
            if ($null -ne $testcase.failure -or $null -ne $testcase.error) {
                $className = [string]$testcase.classname
                if ([string]::IsNullOrWhiteSpace($className)) {
                    $className = [string]$xml.testsuite.name
                }

                [pscustomobject]@{
                    ModulePath = $modulePath
                    ReportKind = $ReportKind
                    ClassName  = $className
                    MethodName = [string]$testcase.name
                    Selector   = Convert-ToMavenSelector -ClassName $className -MethodName ([string]$testcase.name) -ClassLevelOnly:$ClassLevel.IsPresent
                    ReportFile = $report.FullName
                }
            }
        }
    }
}

$failedCases = @()
$failedCases += Get-FailedTestCases -ReportKind "surefire"
if ($IncludeFailsafe) {
    $failedCases += Get-FailedTestCases -ReportKind "failsafe"
}

$failedCases = $failedCases |
    Sort-Object ModulePath, ReportKind, Selector -Unique

if ($failedCases.Count -eq 0) {
    Write-Host "No failed Surefire test cases were found under: $BackendRoot"
    if (-not $IncludeFailsafe) {
        Write-Host "Tip: add -IncludeFailsafe to also scan target/failsafe-reports."
    }
    exit 0
}

Write-Host "Failed test cases found:"
$failedCases | Format-Table ModulePath, ReportKind, Selector -AutoSize

$groups = $failedCases | Group-Object ModulePath, ReportKind

foreach ($group in $groups) {
    $first = $group.Group[0]
    $selectors = ($group.Group | Select-Object -ExpandProperty Selector -Unique) -join ","

    if ($first.ReportKind -eq "failsafe") {
        $arguments = @(
            "-pl", $first.ModulePath,
            "-am",
            "-Preal-it",
            "-DskipTests=false",
            "-Dmaven.test.skip=false",
            "-DskipITs=false",
            "-DfailIfNoTests=false",
            "-Dit.test=$selectors",
            "verify"
        )
    } else {
        $arguments = @(
            "-pl", $first.ModulePath,
            "-am",
            "-DskipTests=false",
            "-Dmaven.test.skip=false",
            "-DfailIfNoTests=false",
            "-Dtest=$selectors",
            "test"
        )
    }

    $commandText = "mvn " + ($arguments -join " ")
    Write-Host ""
    Write-Host "Rerun command for $($first.ModulePath) [$($first.ReportKind)]:"
    Write-Host $commandText

    if ($Execute) {
        Push-Location $BackendRoot
        try {
            & mvn @arguments
            if ($LASTEXITCODE -ne 0) {
                exit $LASTEXITCODE
            }
        } finally {
            Pop-Location
        }
    }
}

if (-not $Execute) {
    Write-Host ""
    Write-Host "Dry run only. Add -Execute to rerun these failed tests."
}
