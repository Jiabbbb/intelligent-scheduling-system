param(
    [string]$Root = (Get-Location).Path
)

$ErrorActionPreference = "Stop"
$resolvedRoot = (Resolve-Path -LiteralPath $Root).Path

$rg = Get-Command rg -ErrorAction SilentlyContinue

function Get-InventoryFiles {
    if ($rg) {
        & rg --files $resolvedRoot `
            -g '!/.git/**' `
            -g '!**/node_modules/**' `
            -g '!**/uni_modules/**' `
            -g '!**/target/**' `
            -g '!**/dist/**' `
            -g '!**/.venv/**'
        return
    }

    Get-ChildItem -LiteralPath $resolvedRoot -Recurse -File -ErrorAction SilentlyContinue |
        Where-Object {
            $_.FullName -notmatch '\\\.git\\' -and
            $_.FullName -notmatch '\\node_modules\\' -and
            $_.FullName -notmatch '\\uni_modules\\' -and
            $_.FullName -notmatch '\\target\\' -and
            $_.FullName -notmatch '\\dist\\' -and
            $_.FullName -notmatch '\\\.venv\\'
        } |
        ForEach-Object { $_.FullName }
}

$files = @(Get-InventoryFiles)

function Count-Ext($extension) {
    @($files | Where-Object { [System.IO.Path]::GetExtension($_) -ieq $extension }).Count
}

function Count-Name($name) {
    @($files | Where-Object { [System.IO.Path]::GetFileName($_) -ieq $name }).Count
}

function First-Ext($extension, $limit = 20) {
    $files |
        Where-Object { [System.IO.Path]::GetExtension($_) -ieq $extension } |
        Select-Object -First $limit |
        ForEach-Object { Resolve-Path -LiteralPath $_ -Relative }
}

$summary = [ordered]@{
    root = $resolvedRoot
    scanned_files = $files.Count
    pom_files = Count-Name "pom.xml"
    package_json_files = Count-Name "package.json"
    jmeter_plans = Count-Ext ".jmx"
    python_files = Count-Ext ".py"
    markdown_reports = Count-Ext ".md"
    csv_results = Count-Ext ".csv"
    docx_reports = Count-Ext ".docx"
    pdf_reports = Count-Ext ".pdf"
}

Write-Output "== Test Inventory Summary =="
$summary.GetEnumerator() | ForEach-Object {
    Write-Output ("{0}: {1}" -f $_.Key, $_.Value)
}

Write-Output ""
Write-Output "== Representative JMeter Plans =="
First-Ext ".jmx" 15

Write-Output ""
Write-Output "== Representative Result Files =="
First-Ext ".csv" 15

Write-Output ""
Write-Output "== Representative Reports =="
First-Ext ".md" 15
