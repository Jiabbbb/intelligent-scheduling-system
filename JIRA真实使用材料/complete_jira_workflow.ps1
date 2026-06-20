param(
    [string]$SecretFile = "D:\MyProject\Soft_test\jira-local-secret.ps1",
    [string]$OutDir = ".\jira_complete_workflow_20260608"
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path -LiteralPath $SecretFile)) {
    throw "Secret file not found: $SecretFile"
}

. $SecretFile

if (-not $env:JIRA_SITE_URL -or -not $env:JIRA_EMAIL -or -not $env:JIRA_API_TOKEN -or -not $env:JIRA_PROJECT_KEY) {
    throw "Please set JIRA_SITE_URL, JIRA_EMAIL, JIRA_API_TOKEN, and JIRA_PROJECT_KEY."
}

$SiteUrl = $env:JIRA_SITE_URL.TrimEnd("/")
$ProjectKey = $env:JIRA_PROJECT_KEY
$OutPath = Join-Path (Get-Location) $OutDir
New-Item -ItemType Directory -Force -Path $OutPath | Out-Null

$basic = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes($env:JIRA_EMAIL + ":" + $env:JIRA_API_TOKEN))
$headers = @{
    Authorization = "Basic $basic"
    Accept        = "application/json"
}
$jsonHeaders = @{
    Authorization  = "Basic $basic"
    Accept         = "application/json"
    "Content-Type" = "application/json; charset=utf-8"
}

function Invoke-Jira {
    param(
        [string]$Method,
        [string]$Uri,
        $Body = $null
    )
    if ($null -eq $Body) {
        return Invoke-RestMethod -Method $Method -Uri $Uri -Headers $headers
    }
    $json = $Body | ConvertTo-Json -Depth 50
    return Invoke-RestMethod -Method $Method -Uri $Uri -Headers $jsonHeaders -Body ([Text.Encoding]::UTF8.GetBytes($json))
}

function New-Adf {
    param([string]$Text)
    $content = @()
    foreach ($line in ($Text -split "`r?`n")) {
        if ($line.Trim().Length -eq 0) { continue }
        $content += @{
            type = "paragraph"
            content = @(@{ type = "text"; text = $line })
        }
    }
    if ($content.Count -eq 0) {
        $content += @{
            type = "paragraph"
            content = @(@{ type = "text"; text = "N/A" })
        }
    }
    return @{ type = "doc"; version = 1; content = $content }
}

function Get-TypeId {
    param([string]$UntranslatedName)
    $item = $script:IssueTypes.issueTypes | Where-Object { $_.untranslatedName -eq $UntranslatedName } | Select-Object -First 1
    if (-not $item) {
        throw "Jira issue type not found: $UntranslatedName"
    }
    return $item.id
}

function New-Issue {
    param(
        [string]$TypeId,
        [string]$Summary,
        [string]$Description,
        [string[]]$Labels,
        [string]$Priority = "Medium",
        [string]$ParentKey = "",
        [string]$AssigneeAccountId = "",
        [object[]]$FixVersions = @()
    )

    $fields = @{
        project = @{ key = $ProjectKey }
        summary = $Summary
        issuetype = @{ id = $TypeId }
        description = New-Adf $Description
        labels = $Labels
        priority = @{ name = $Priority }
    }
    if ($ParentKey) {
        $fields.parent = @{ key = $ParentKey }
    }
    if ($AssigneeAccountId) {
        $fields.assignee = @{ accountId = $AssigneeAccountId }
    }
    if ($FixVersions.Count -gt 0) {
        $fields.fixVersions = $FixVersions
    }

    return Invoke-Jira -Method Post -Uri ($SiteUrl + "/rest/api/3/issue") -Body @{ fields = $fields }
}

function Add-Comment {
    param([string]$IssueKey, [string]$Text)
    Invoke-Jira -Method Post -Uri ($SiteUrl + "/rest/api/3/issue/" + $IssueKey + "/comment") -Body @{ body = New-Adf $Text } | Out-Null
}

function Add-Worklog {
    param([string]$IssueKey, [string]$Text, [int]$Seconds)
    $body = @{
        comment = New-Adf $Text
        timeSpentSeconds = $Seconds
        started = "2026-06-08T09:00:00.000+0800"
    }
    Invoke-Jira -Method Post -Uri ($SiteUrl + "/rest/api/3/issue/" + $IssueKey + "/worklog") -Body $body | Out-Null
}

function Move-Issue {
    param([string]$IssueKey, [string[]]$PreferredNames)
    $transitions = Invoke-Jira -Method Get -Uri ($SiteUrl + "/rest/api/3/issue/" + $IssueKey + "/transitions")
    foreach ($name in $PreferredNames) {
        $transition = $transitions.transitions | Where-Object { $_.name -eq $name -or $_.to.name -eq $name } | Select-Object -First 1
        if ($transition) {
            Invoke-Jira -Method Post -Uri ($SiteUrl + "/rest/api/3/issue/" + $IssueKey + "/transitions") -Body @{ transition = @{ id = $transition.id } } | Out-Null
            return $transition
        }
    }
    return $null
}

function Link-Issues {
    param([string]$Inward, [string]$Outward, [string]$TypeName = "Blocks")
    try {
        Invoke-Jira -Method Post -Uri ($SiteUrl + "/rest/api/3/issueLink") -Body @{
            type = @{ name = $TypeName }
            inwardIssue = @{ key = $Inward }
            outwardIssue = @{ key = $Outward }
        } | Out-Null
        return $true
    }
    catch {
        return $false
    }
}

$me = Invoke-Jira -Method Get -Uri ($SiteUrl + "/rest/api/3/myself")
$project = Invoke-Jira -Method Get -Uri ($SiteUrl + "/rest/api/3/project/" + $ProjectKey)
$script:IssueTypes = Invoke-Jira -Method Get -Uri ($SiteUrl + "/rest/api/3/issue/createmeta/" + $ProjectKey + "/issuetypes")
$boards = Invoke-Jira -Method Get -Uri ($SiteUrl + "/rest/agile/1.0/board?projectKeyOrId=" + $ProjectKey)
$roles = Invoke-Jira -Method Get -Uri ($SiteUrl + "/rest/api/3/project/" + $ProjectKey + "/role")
$linkTypes = Invoke-Jira -Method Get -Uri ($SiteUrl + "/rest/api/3/issueLinkType")

$epicType = Get-TypeId "Epic"
$storyType = Get-TypeId "Story"
$taskType = Get-TypeId "Task"
$subtaskType = Get-TypeId "Subtask"

$roleRows = @()
foreach ($roleName in $roles.PSObject.Properties.Name) {
    $roleUrl = $roles.$roleName
    try {
        $role = Invoke-Jira -Method Get -Uri $roleUrl
        $beforeActors = (($role.actors | ForEach-Object { $_.displayName }) -join ";")
        try {
            Invoke-Jira -Method Post -Uri $roleUrl -Body @{ user = @($me.accountId) } | Out-Null
            $result = "added_or_already_available"
        }
        catch {
            $result = "not_changed"
        }
        $roleRows += [pscustomobject]@{ Role = $role.name; ActorsBefore = $beforeActors; Action = $result }
    }
    catch {
        $roleRows += [pscustomobject]@{ Role = $roleName; ActorsBefore = "read_failed"; Action = "read_failed" }
    }
}

$versionsBefore = Invoke-Jira -Method Get -Uri ($SiteUrl + "/rest/api/3/project/" + $ProjectKey + "/versions")
$createdVersions = @()
foreach ($vn in @("ISS-Test-Baseline-2026.06", "ISS-Test-Fix-2026.06")) {
    $existing = $versionsBefore | Where-Object { $_.name -eq $vn } | Select-Object -First 1
    if (-not $existing) {
        $existing = Invoke-Jira -Method Post -Uri ($SiteUrl + "/rest/api/3/version") -Body @{
            name = $vn
            project = $ProjectKey
            description = "Created for software testing report evidence on 2026-06-08."
            startDate = "2026-06-01"
            releaseDate = "2026-06-08"
            released = $false
        }
    }
    $createdVersions += $existing
}
$fixVersion = @(@{ name = "ISS-Test-Fix-2026.06" })

$created = @()
$created += New-Issue -TypeId $epicType -Summary "JIRA complete test-management workflow for intelligent scheduling system" -Description "Evidence epic for account registration, kanban project usage, team responsibility, issue creation, worklog, status transition, report analysis, dependency links, and release version." -Labels @("jira-complete","test-management") -Priority "High" -AssigneeAccountId $me.accountId -FixVersions $fixVersion
$created += New-Issue -TypeId $storyType -Summary "As a test lead, I need Jira to track the complete software testing workflow" -Description "Story used to connect test tasks, defects, dependencies, work logs, and release evidence for the course report." -Labels @("jira-complete","story","kanban") -Priority "High" -AssigneeAccountId $me.accountId -FixVersions $fixVersion
$taskRegister = New-Issue -TypeId $taskType -Summary "Record Jira account registration and kanban project setup evidence" -Description "Record Jira Cloud login/account evidence, project access, kanban board usage, and report evidence archive." -Labels @("jira-complete","account-registration","kanban") -Priority "Medium" -AssigneeAccountId $me.accountId -FixVersions $fixVersion
$created += $taskRegister
$taskTeam = New-Issue -TypeId $taskType -Summary "Set project team responsibility and issue assignee evidence" -Description "Assign the current test lead to workflow evidence tasks and defects. If more team accounts are available later, they can be invited and assigned to project roles." -Labels @("jira-complete","team","assignee") -Priority "Medium" -AssigneeAccountId $me.accountId -FixVersions $fixVersion
$created += $taskTeam
$taskBoard = New-Issue -TypeId $taskType -Summary "Review Jira board and report-analysis evidence" -Description "Review the ISS board, issue list, status distribution, defect distribution, and release evidence for report chapter 7." -Labels @("jira-complete","board","report") -Priority "Medium" -AssigneeAccountId $me.accountId -FixVersions $fixVersion
$created += $taskBoard
$bugPermission = New-Issue -TypeId $taskType -Summary "Bug: store manager can access menu management directly" -Description "Selenium case AUTO-RBAC-17 found that store manager account two/123456 can directly access menu management. Expected: blocked by route guard or backend permission check. Actual: menu management content is visible." -Labels @("jira-complete","bug","permission","selenium") -Priority "High" -AssigneeAccountId $me.accountId -FixVersions $fixVersion
$created += $bugPermission
$bugStatistics = New-Issue -TypeId $taskType -Summary "Bug: monthly lunch statistics API misses totalLunchNumList" -Description "JUnit test found that the monthly lunch statistics API response does not include totalLunchNumList, affecting trend data consumers." -Labels @("jira-complete","bug","statistics","unit-test") -Priority "Medium" -AssigneeAccountId $me.accountId -FixVersions $fixVersion
$created += $bugStatistics
$subtask = New-Issue -TypeId $subtaskType -ParentKey $taskBoard.key -Summary "Export Jira evidence and write it into the test report" -Description "Export Jira issues, worklogs, versions, dependency links, and status transitions, then update chapter 7 of the test report." -Labels @("jira-complete","report-evidence") -Priority "Medium" -AssigneeAccountId $me.accountId -FixVersions $fixVersion
$created += $subtask

foreach ($issue in $created) {
    Add-Comment -IssueKey $issue.key -Text "Report evidence: this issue was created by Jira REST API to complete the software testing report's Jira workflow evidence."
    Add-Worklog -IssueKey $issue.key -Text "Added Jira project-management evidence, report notes, and workflow verification." -Seconds 1800
}

$links = @()
$story = $created[1]
$links += [pscustomobject]@{ From = $taskRegister.key; To = $story.key; Type = "Blocks"; Created = (Link-Issues -Inward $taskRegister.key -Outward $story.key) }
$links += [pscustomobject]@{ From = $taskTeam.key; To = $taskBoard.key; Type = "Blocks"; Created = (Link-Issues -Inward $taskTeam.key -Outward $taskBoard.key) }
$links += [pscustomobject]@{ From = $bugPermission.key; To = $taskBoard.key; Type = "Blocks"; Created = (Link-Issues -Inward $bugPermission.key -Outward $taskBoard.key) }
$links += [pscustomobject]@{ From = $bugStatistics.key; To = $taskBoard.key; Type = "Blocks"; Created = (Link-Issues -Inward $bugStatistics.key -Outward $taskBoard.key) }

$transitionRows = @()
foreach ($issue in @($taskRegister, $taskTeam, $taskBoard, $subtask)) {
    $t1 = Move-Issue -IssueKey $issue.key -PreferredNames @("In Progress","Start progress")
    Start-Sleep -Milliseconds 200
    $t2 = Move-Issue -IssueKey $issue.key -PreferredNames @("Done","Complete")
    $transitionRows += [pscustomobject]@{ Key = $issue.key; FirstTransition = $t1.name; SecondTransition = $t2.name }
}
foreach ($issue in @($bugPermission, $bugStatistics)) {
    $t1 = Move-Issue -IssueKey $issue.key -PreferredNames @("In Progress","Start progress")
    $transitionRows += [pscustomobject]@{ Key = $issue.key; FirstTransition = $t1.name; SecondTransition = "" }
}

foreach ($ver in $createdVersions) {
    if ($ver.name -eq "ISS-Test-Fix-2026.06") {
        try {
            Invoke-Jira -Method Put -Uri ($SiteUrl + "/rest/api/3/version/" + $ver.id) -Body @{
                name = $ver.name
                project = $ProjectKey
                description = "Released for Jira workflow evidence in software testing report."
                startDate = "2026-06-01"
                releaseDate = "2026-06-08"
                released = $true
            } | Out-Null
        }
        catch {
        }
    }
}

$jql = [Uri]::EscapeDataString("project = $ProjectKey ORDER BY key ASC")
$fields = [Uri]::EscapeDataString("summary,status,issuetype,priority,labels,assignee,created,updated,duedate,fixVersions,issuelinks,parent")
$searchUri = $SiteUrl + "/rest/api/3/search/jql?jql=" + $jql + "&fields=" + $fields + "&maxResults=200"
$allIssues = Invoke-Jira -Method Get -Uri $searchUri
$versionsAfter = Invoke-Jira -Method Get -Uri ($SiteUrl + "/rest/api/3/project/" + $ProjectKey + "/versions")

$issueRows = $allIssues.issues | ForEach-Object {
    [pscustomobject]@{
        Key = $_.key
        Type = $_.fields.issuetype.name
        Status = $_.fields.status.name
        Priority = $_.fields.priority.name
        Summary = $_.fields.summary
        Labels = ($_.fields.labels -join ",")
        Assignee = $_.fields.assignee.displayName
        Parent = $_.fields.parent.key
        FixVersions = (($_.fields.fixVersions | ForEach-Object { $_.name }) -join ",")
        Links = (($_.fields.issuelinks | ForEach-Object {
            if ($_.outwardIssue) { "$($_.type.name)->$($_.outwardIssue.key)" }
            elseif ($_.inwardIssue) { "$($_.type.name)<-$($_.inwardIssue.key)" }
        }) -join ";")
        Created = $_.fields.created
        Updated = $_.fields.updated
    }
}

$createdRows = $created | ForEach-Object {
    [pscustomobject]@{
        Key = $_.key
        Url = ($SiteUrl + "/browse/" + $_.key)
        Summary = $_.fields.summary
        Type = $_.fields.issuetype.name
    }
}

$versionRows = $versionsAfter | ForEach-Object {
    [pscustomobject]@{
        Id = $_.id
        Name = $_.name
        Released = $_.released
        ReleaseDate = $_.releaseDate
        Description = $_.description
    }
}

$createdRows | Export-Csv -LiteralPath (Join-Path $OutPath "jira_created_complete_workflow.csv") -NoTypeInformation -Encoding UTF8
$issueRows | Export-Csv -LiteralPath (Join-Path $OutPath "jira_issues_after_complete_workflow.csv") -NoTypeInformation -Encoding UTF8
$links | Export-Csv -LiteralPath (Join-Path $OutPath "jira_issue_links.csv") -NoTypeInformation -Encoding UTF8
$transitionRows | Export-Csv -LiteralPath (Join-Path $OutPath "jira_status_transitions.csv") -NoTypeInformation -Encoding UTF8
$versionRows | Export-Csv -LiteralPath (Join-Path $OutPath "jira_versions.csv") -NoTypeInformation -Encoding UTF8
$roleRows | Export-Csv -LiteralPath (Join-Path $OutPath "jira_project_roles.csv") -NoTypeInformation -Encoding UTF8

$evidence = [ordered]@{
    project = $project
    operator = @{ displayName = $me.displayName; accountId = $me.accountId }
    boards = $boards
    rolesBefore = $roleRows
    linkTypes = $linkTypes
    createdIssues = $createdRows
    issueRows = $issueRows
    links = $links
    transitions = $transitionRows
    versions = $versionRows
}
$evidence | ConvertTo-Json -Depth 60 | Set-Content -LiteralPath (Join-Path $OutPath "jira_complete_workflow_evidence.json") -Encoding UTF8

$htmlPath = Join-Path $OutPath "jira_complete_workflow_evidence.html"
$html = @"
<!doctype html>
<html>
<head>
<meta charset="utf-8">
<title>JIRA Complete Workflow Evidence</title>
<style>
body{font-family:Segoe UI,Arial,sans-serif;margin:0;background:#f5f7fb;color:#1f2937}
header{background:#0747a6;color:white;padding:24px 36px}
section{margin:24px 36px;background:white;border:1px solid #d8dee9;border-radius:8px;padding:20px}
h1{margin:0;font-size:28px} h2{margin:0 0 12px 0;color:#0747a6}
table{border-collapse:collapse;width:100%;font-size:13px} th,td{border:1px solid #d8dee9;padding:8px;text-align:left;vertical-align:top} th{background:#deebff}
.kpi{display:grid;grid-template-columns:repeat(4,1fr);gap:16px}.card{background:#eef4ff;border:1px solid #c8d9f4;border-radius:8px;padding:16px}.num{font-size:28px;color:#0747a6;font-weight:600}
</style>
</head>
<body>
<header><h1>JIRA Complete Workflow Evidence</h1><div>Project: $($project.key) - $($project.name) | Operator: $($me.displayName) | Generated: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')</div></header>
<section><div class="kpi"><div class="card">Created Issues<div class="num">$($createdRows.Count)</div></div><div class="card">Issue Links<div class="num">$($links.Count)</div></div><div class="card">Transitions<div class="num">$($transitionRows.Count)</div></div><div class="card">Versions<div class="num">$($versionRows.Count)</div></div></div></section>
<section><h2>Created Issues</h2><table><tr><th>Key</th><th>Type</th><th>Summary</th><th>URL</th></tr>
"@
foreach ($r in $createdRows) {
    $html += "<tr><td>$($r.Key)</td><td>$($r.Type)</td><td>$([System.Net.WebUtility]::HtmlEncode($r.Summary))</td><td>$($r.Url)</td></tr>`n"
}
$html += "</table></section><section><h2>Status Transitions</h2><table><tr><th>Key</th><th>First Transition</th><th>Second Transition</th></tr>"
foreach ($r in $transitionRows) {
    $html += "<tr><td>$($r.Key)</td><td>$($r.FirstTransition)</td><td>$($r.SecondTransition)</td></tr>`n"
}
$html += "</table></section><section><h2>Versions</h2><table><tr><th>Name</th><th>Released</th><th>Release Date</th><th>Description</th></tr>"
foreach ($r in $versionRows) {
    $html += "<tr><td>$($r.Name)</td><td>$($r.Released)</td><td>$($r.ReleaseDate)</td><td>$([System.Net.WebUtility]::HtmlEncode($r.Description))</td></tr>`n"
}
$html += "</table></section><section><h2>All ISS Issues After Workflow</h2><table><tr><th>Key</th><th>Type</th><th>Status</th><th>Assignee</th><th>Fix Versions</th><th>Parent</th><th>Links</th><th>Summary</th></tr>"
foreach ($r in $issueRows) {
    $html += "<tr><td>$($r.Key)</td><td>$($r.Type)</td><td>$($r.Status)</td><td>$($r.Assignee)</td><td>$($r.FixVersions)</td><td>$($r.Parent)</td><td>$($r.Links)</td><td>$([System.Net.WebUtility]::HtmlEncode($r.Summary))</td></tr>`n"
}
$html += "</table></section></body></html>"
$html | Set-Content -LiteralPath $htmlPath -Encoding UTF8

$createdRows | Format-Table -AutoSize
Write-Host "Evidence directory: $OutPath"
