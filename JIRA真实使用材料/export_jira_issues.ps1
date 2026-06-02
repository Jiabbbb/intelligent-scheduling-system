param(
    [string]$SiteUrl = $env:JIRA_SITE_URL,
    [string]$Email = $env:JIRA_EMAIL,
    [string]$ApiToken = $env:JIRA_API_TOKEN,
    [string]$ProjectKey = $env:JIRA_PROJECT_KEY,
    [string]$OutFile = ".\jira_current_issues.csv"
)

$ErrorActionPreference = "Stop"

if (-not $SiteUrl -or -not $Email -or -not $ApiToken -or -not $ProjectKey) {
    throw "Please set JIRA_SITE_URL, JIRA_EMAIL, JIRA_API_TOKEN, and JIRA_PROJECT_KEY first."
}

$SiteUrl = $SiteUrl.TrimEnd("/")
$basic = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes($Email + ":" + $ApiToken))
$headers = @{
    Authorization = "Basic $basic"
    Accept        = "application/json"
}

$jql = [Uri]::EscapeDataString("project = $ProjectKey ORDER BY key ASC")
$fields = [Uri]::EscapeDataString("summary,status,issuetype,priority,labels,assignee,created,updated,duedate,customfield_10015")
$uri = "$SiteUrl/rest/api/3/search/jql?jql=$jql&fields=$fields&maxResults=100"

$result = Invoke-RestMethod -Method Get -Uri $uri -Headers $headers

$rows = $result.issues | ForEach-Object {
    [pscustomobject]@{
        Key      = $_.key
        Type     = $_.fields.issuetype.name
        Status   = $_.fields.status.name
        Priority = $_.fields.priority.name
        Summary  = $_.fields.summary
        Labels   = ($_.fields.labels -join ",")
        Assignee = $_.fields.assignee.displayName
        StartDate = $_.fields.customfield_10015
        DueDate  = $_.fields.duedate
        Created  = $_.fields.created
        Updated  = $_.fields.updated
    }
}

$outPath = Resolve-Path -LiteralPath (Split-Path -Parent $OutFile) -ErrorAction SilentlyContinue
if ($null -eq $outPath) {
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $OutFile) | Out-Null
}

$rows | Export-Csv -LiteralPath $OutFile -NoTypeInformation -Encoding UTF8
$rows | Format-Table -AutoSize
Write-Host "Jira issue export: $OutFile"
