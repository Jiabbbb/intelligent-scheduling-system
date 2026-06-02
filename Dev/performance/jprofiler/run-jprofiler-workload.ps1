param(
    [string]$BaseUrl = "http://127.0.0.1:6001",
    [string]$Username = "one",
    [string]$Password = "123456",
    [string]$VerificationCode = "8888",
    [string]$Uuid = "",
    [string]$TaskId = "1043",
    [string]$DateId = "31314",
    [int]$Loops = 20
)

$ErrorActionPreference = "Stop"

if ([string]::IsNullOrWhiteSpace($Uuid)) {
    $Uuid = [guid]::NewGuid().ToString("N")
}

function Invoke-Json {
    param(
        [string]$Method,
        [string]$Url,
        [object]$Body = $null,
        [hashtable]$Headers = @{}
    )

    $params = @{
        Method = $Method
        Uri = $Url
        Headers = $Headers
        TimeoutSec = 30
    }
    if ($null -ne $Body) {
        $params.ContentType = "application/json"
        $params.Body = ($Body | ConvertTo-Json -Depth 10)
    }
    return Invoke-RestMethod @params
}

Write-Host "BaseUrl: $BaseUrl"
Write-Host "This script only triggers workload. Start and attach JProfiler before running it."

try {
    $loginBody = @{
        username = $Username
        password = $Password
        code = $VerificationCode
        uuid = $Uuid
    }
    $login = Invoke-Json -Method "POST" -Url "$BaseUrl/system/login" -Body $loginBody
    $token = $login.data.token
    if ([string]::IsNullOrWhiteSpace($token)) {
        Write-Warning "Token not found in login response. Protected workload may fail."
    }
} catch {
    Write-Warning "Login request failed: $($_.Exception.Message)"
    $token = ""
}

$headers = @{}
if (-not [string]::IsNullOrWhiteSpace($token)) {
    $headers["token"] = $token
}

$requests = @(
    @{ name = "query-user"; method = "GET"; url = "$BaseUrl/system/user/page/1/10" },
    @{ name = "scheduling-task"; method = "GET"; url = "$BaseUrl/schedule/shiftSchedulingTask/page/1/10" },
    @{ name = "scheduling-result"; method = "GET"; url = "$BaseUrl/schedule/shiftSchedulingResult/list/date/$DateId" },
    @{ name = "scheduling-calculate"; method = "GET"; url = "$BaseUrl/schedule/shiftSchedulingTask/calculate/$TaskId" }
)

for ($i = 1; $i -le $Loops; $i++) {
    foreach ($request in $requests) {
        try {
            Write-Host ("[{0}/{1}] {2}" -f $i, $Loops, $request.name)
            Invoke-Json -Method $request.method -Url $request.url -Headers $headers | Out-Null
        } catch {
            Write-Warning ("{0} failed: {1}" -f $request.name, $_.Exception.Message)
        }
    }
}

Write-Host "Workload finished. Capture CPU, Memory, Threads and GC screenshots in JProfiler."
