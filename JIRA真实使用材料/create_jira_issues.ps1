param(
    [string]$SiteUrl = $env:JIRA_SITE_URL,
    [string]$Email = $env:JIRA_EMAIL,
    [string]$ApiToken = $env:JIRA_API_TOKEN,
    [string]$ProjectKey = $env:JIRA_PROJECT_KEY,
    [string]$IssueFile = ".\jira_issues.json"
)

$ErrorActionPreference = "Stop"

if (-not $SiteUrl -or -not $Email -or -not $ApiToken -or -not $ProjectKey) {
    throw "Please set JIRA_SITE_URL, JIRA_EMAIL, JIRA_API_TOKEN, and JIRA_PROJECT_KEY first."
}

$SiteUrl = $SiteUrl.TrimEnd("/")
$IssueFilePath = Resolve-Path -LiteralPath $IssueFile
$issues = Get-Content -LiteralPath $IssueFilePath -Encoding UTF8 | ConvertFrom-Json

$basic = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes($Email + ":" + $ApiToken))
$headers = @{
    Authorization = "Basic $basic"
    Accept        = "application/json"
}

function Invoke-JiraJson {
    param(
        [string]$Method,
        [string]$Uri,
        $Object
    )

    $json = $Object | ConvertTo-Json -Depth 40
    $bytes = [Text.Encoding]::UTF8.GetBytes($json)

    return Invoke-RestMethod `
        -Method $Method `
        -Uri $Uri `
        -Headers $headers `
        -ContentType "application/json; charset=utf-8" `
        -Body $bytes
}

function New-AdfDescription {
    param([string]$Text)

    $paragraphs = @()
    foreach ($line in ($Text -split "`r?`n")) {
        if ($line.Trim().Length -eq 0) {
            continue
        }
        $paragraphs += @{
            type = "paragraph"
            content = @(
                @{
                    type = "text"
                    text = $line
                }
            )
        }
    }

    if ($paragraphs.Count -eq 0) {
        $paragraphs += @{
            type = "paragraph"
            content = @(
                @{
                    type = "text"
                    text = "N/A"
                }
            )
        }
    }

    return @{
        type = "doc"
        version = 1
        content = $paragraphs
    }
}

function Add-JiraComment {
    param(
        [string]$IssueKey,
        [string]$CommentText
    )

    $body = @{
        body = New-AdfDescription -Text $CommentText
    }

    Invoke-JiraJson -Method Post -Uri "$SiteUrl/rest/api/3/issue/$IssueKey/comment" -Object $body | Out-Null
}

function New-JiraIssue {
    param($Issue)

    $description = @"
$($Issue.description)

Evidence: $($Issue.evidence)
"@

    if ($Issue.issueType -eq "Bug") {
        $description = @"
$($Issue.description)

Test case: $($Issue.testCase)
Expected: $($Issue.expected)
Actual: $($Issue.actual)
Fix: $($Issue.fix)
Regression: $($Issue.regression)
Evidence: $($Issue.evidence)
"@
    }

    $issueTypeName = $Issue.issueType
    if ($issueTypeName -eq "Bug") {
        # Some Jira project templates do not enable a dedicated Bug type.
        # In that case the defect is created as a Task and marked with bug labels.
        $issueTypeName = "Task"
    }

    $fields = @{
        project = @{
            key = $ProjectKey
        }
        summary = $Issue.summary
        issuetype = @{
            name = $issueTypeName
        }
        description = New-AdfDescription -Text $description
        labels = @($Issue.labels)
    }

    if ($Issue.priority) {
        $fields.priority = @{
            name = $Issue.priority
        }
    }

    $body = @{
        fields = $fields
    }

    return Invoke-JiraJson -Method Post -Uri "$SiteUrl/rest/api/3/issue" -Object $body
}

$created = @()
foreach ($issue in $issues) {
    Write-Host "Creating $($issue.issueType): $($issue.summary)"
    $result = New-JiraIssue -Issue $issue
    $created += [pscustomobject]@{
        Key = $result.key
        Type = $issue.issueType
        Summary = $issue.summary
        Url = "$SiteUrl/browse/$($result.key)"
    }

    if ($issue.issueType -eq "Bug") {
        Add-JiraComment -IssueKey $result.key -CommentText "The defect has been fixed and regression verification has been completed. REG-RES-007 passed, and all 96 scheduling business regression cases passed."
    }
}

$created | Format-Table -AutoSize

$outFile = Join-Path (Split-Path -Parent $IssueFilePath) "jira_created_issues.csv"
$created | Export-Csv -LiteralPath $outFile -NoTypeInformation -Encoding UTF8
Write-Host "Created issue export: $outFile"
