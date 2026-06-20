param(
    [string]$ResultsCsv = "",
    [string]$OutputCsv = ""
)

$ErrorActionPreference = "Stop"

$BaseDir = Split-Path -Parent $MyInvocation.MyCommand.Path
if ([string]::IsNullOrWhiteSpace($ResultsCsv)) {
    $ResultsCsv = Join-Path $BaseDir "results-20260602-real.csv"
}
if ([string]::IsNullOrWhiteSpace($OutputCsv)) {
    $name = [System.IO.Path]::GetFileNameWithoutExtension($ResultsCsv)
    $OutputCsv = Join-Path (Split-Path -Parent $ResultsCsv) "$name-validity.csv"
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

function Resolve-JtlPath {
    param([string]$PathFromCsv)
    if ([string]::IsNullOrWhiteSpace($PathFromCsv)) {
        return ""
    }
    if (Test-Path -LiteralPath $PathFromCsv) {
        return (Resolve-Path -LiteralPath $PathFromCsv).Path
    }
    $candidate = Join-Path $BaseDir $PathFromCsv
    if (Test-Path -LiteralPath $candidate) {
        return (Resolve-Path -LiteralPath $candidate).Path
    }
    return $PathFromCsv
}

if (-not (Test-Path -LiteralPath $ResultsCsv)) {
    throw "Results CSV not found: $ResultsCsv"
}

$summary = foreach ($row in Import-Csv -LiteralPath $ResultsCsv -Encoding UTF8) {
    $jtl = Resolve-JtlPath -PathFromCsv $row.jtl
    if (-not (Test-Path -LiteralPath $jtl)) {
        [PSCustomObject]@{
            script = $row.script
            testPoint = $row.testPoint
            threads = $row.threads
            samples = 0
            errors = 0
            errorRate = 0
            failureCodes = ""
            exampleUrls = ""
            validity = "invalid_missing_jtl"
        }
        continue
    }

    $rows = @(Import-Csv -LiteralPath $jtl -Encoding UTF8)
    $targetRows = @(Get-TargetRows -Rows $rows -TestPoint $row.testPoint)
    if ($targetRows.Count -eq 0) {
        [PSCustomObject]@{
            script = $row.script
            testPoint = $row.testPoint
            threads = $row.threads
            samples = $rows.Count
            errors = 0
            errorRate = 0
            failureCodes = ""
            exampleUrls = ""
            validity = "invalid_no_target_samples"
        }
        continue
    }

    $failedRows = @($targetRows | Where-Object { $_.success -ne "true" })
    $failureCodes = @(
        $failedRows |
            Group-Object responseCode |
            Sort-Object Count -Descending |
            ForEach-Object { "{0}={1}" -f $_.Name, $_.Count }
    )
    $exampleUrls = @(
        $failedRows |
            Where-Object { -not [string]::IsNullOrWhiteSpace($_.URL) } |
            Select-Object -ExpandProperty URL -Unique |
            Select-Object -First 3
    )

    $validity = "valid_success"
    if (@($failedRows | Where-Object { $_.responseCode -eq "404" }).Count -gt 0) {
        $validity = "invalid_target_404"
    } elseif (@($failedRows | Where-Object { $_.responseCode -in @("401", "403") }).Count -gt 0) {
        $validity = "invalid_auth_or_permission"
    } elseif ($failedRows.Count -gt 0) {
        $validity = "completed_with_target_errors"
    }

    [PSCustomObject]@{
        script = $row.script
        testPoint = $row.testPoint
        threads = $row.threads
        samples = $targetRows.Count
        errors = $failedRows.Count
        errorRate = [math]::Round($failedRows.Count / [Math]::Max(1, $targetRows.Count), 4)
        failureCodes = ($failureCodes -join "; ")
        exampleUrls = ($exampleUrls -join " | ")
        validity = $validity
    }
}

$summary | Export-Csv -LiteralPath $OutputCsv -NoTypeInformation -Encoding UTF8
$summary | Format-Table -AutoSize
Write-Host "Validity CSV: $OutputCsv"
