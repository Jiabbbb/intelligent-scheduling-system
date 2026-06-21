param(
    [string]$ProjectRoot = "",
    [string]$GatewayUrl = "http://127.0.0.1:6001",
    [string]$FrontendUrl = "http://127.0.0.1:6090",
    [string]$SystemUrl = "http://127.0.0.1:6000",
    [string]$RedisHost = "127.0.0.1",
    [int]$RedisPort = 6379,
    [int]$RedisDb = 0,
    [string]$RedisPassword = "",
    [string]$AdminUsername = "admin",
    [string]$AdminPassword = "123456",
    [string]$StoreUsername = "two",
    [string]$StorePassword = "123456"
)

# =============================================================================
# 智能排班系统项目专属业务安全补充测试脚本
# =============================================================================
# 通用漏洞扫描以OWASP ZAP和Trivy为主；本脚本仅补充认证、授权和业务数据边界。

# --------------------------- 一、测试参数与运行环境 ---------------------------
# 上方参数用于在不同电脑上复用脚本，默认连接本机已启动的前端、网关、
# 系统服务和Redis。这里的账号仅用于课程测试环境，不应直接用于生产环境。
$ErrorActionPreference = "Stop"
if ([string]::IsNullOrWhiteSpace($ProjectRoot)) {
    $ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
}
$BackendRoot = Join-Path $ProjectRoot "Dev\backend\smart-scheduling-system-server"
$ResultRoot = Join-Path $ProjectRoot ("安全测试结果-" + (Get-Date -Format "yyyyMMdd-HHmmss"))
$null = New-Item -ItemType Directory -Path $ResultRoot -Force
$results = New-Object System.Collections.Generic.List[object]
$temporaryRedisKeys = New-Object System.Collections.Generic.List[string]

# --------------------------- 二、公共结果记录工具 -----------------------------
# 每个测试都调用此函数写入统一结果，便于最后导出CSV、JSON和TXT。
function Add-SecurityResult {
    param(
        [string]$Id,
        [string]$Name,
        [ValidateSet("通过", "未通过", "风险提示", "执行错误")]
        [string]$Status,
        [string]$Actual
    )

    $results.Add([pscustomobject]@{
        Id = $Id
        Name = $Name
        Status = $Status
        Actual = $Actual
    })
    Write-Host ("[{0}] {1} {2}: {3}" -f $Status, $Id, $Name, $Actual)
}

# --------------------------- 三、Redis通信工具 --------------------------------
# Redis保存登录验证码和权限缓存。这里直接实现RESP协议，避免依赖redis-cli。
# Read-RedisLine和Read-RedisReply负责解析Redis返回的数据。
function Read-RedisLine {
    param([System.IO.Stream]$Stream)
    $bytes = New-Object System.Collections.Generic.List[byte]
    while ($true) {
        $value = $Stream.ReadByte()
        if ($value -lt 0) { throw "Redis连接意外关闭。" }
        if ($value -eq 13) {
            if ($Stream.ReadByte() -ne 10) { throw "Redis响应格式错误。" }
            break
        }
        $bytes.Add([byte]$value)
    }
    return [Text.Encoding]::UTF8.GetString($bytes.ToArray())
}

function Read-RedisReply {
    param([System.IO.Stream]$Stream)
    $prefix = [char]$Stream.ReadByte()
    switch ($prefix) {
        "+" { return Read-RedisLine $Stream }
        "-" { throw (Read-RedisLine $Stream) }
        ":" { return [long](Read-RedisLine $Stream) }
        '$' {
            $length = [int](Read-RedisLine $Stream)
            if ($length -lt 0) { return $null }
            $buffer = New-Object byte[] $length
            $offset = 0
            while ($offset -lt $length) {
                $offset += $Stream.Read($buffer, $offset, $length - $offset)
            }
            $null = $Stream.ReadByte()
            $null = $Stream.ReadByte()
            return [Text.Encoding]::UTF8.GetString($buffer)
        }
        '*' {
            $count = [int](Read-RedisLine $Stream)
            $items = @()
            for ($i = 0; $i -lt $count; $i++) {
                $items += Read-RedisReply $Stream
            }
            return $items
        }
        default { throw "无法识别的Redis响应前缀：$prefix" }
    }
}

# Invoke-Redis负责连接Redis，并按配置执行认证、数据库选择和具体命令。
function Invoke-Redis {
    param([Parameter(ValueFromRemainingArguments = $true)][string[]]$Arguments)

    $client = New-Object Net.Sockets.TcpClient
    try {
        $client.Connect($RedisHost, $RedisPort)
        $stream = $client.GetStream()

        function Send-RedisCommand([string[]]$CommandParts) {
            $builder = New-Object Text.StringBuilder
            $null = $builder.Append("*$($CommandParts.Count)`r`n")
            foreach ($part in $CommandParts) {
                $bytes = [Text.Encoding]::UTF8.GetBytes([string]$part)
                $null = $builder.Append("`$$($bytes.Length)`r`n")
                $null = $builder.Append([string]$part)
                $null = $builder.Append("`r`n")
            }
            $payload = [Text.Encoding]::UTF8.GetBytes($builder.ToString())
            $stream.Write($payload, 0, $payload.Length)
            $stream.Flush()
            return Read-RedisReply $stream
        }

        if (-not [string]::IsNullOrWhiteSpace($RedisPassword)) {
            $null = Send-RedisCommand @("AUTH", $RedisPassword)
        }
        if ($RedisDb -ne 0) {
            $null = Send-RedisCommand @("SELECT", [string]$RedisDb)
        }
        return Send-RedisCommand $Arguments
    }
    finally {
        $client.Dispose()
    }
}

# --------------------------- 四、HTTP请求与登录工具 ----------------------------
# 统一发送HTTP请求，并将401、403、404等错误响应保留下来供安全用例判断。
function Invoke-LocalHttp {
    param(
        [string]$Uri,
        [string]$Method = "GET",
        [hashtable]$Headers = @{},
        [object]$Body = $null,
        [int]$TimeoutSec = 60
    )

    $params = @{
        Uri = $Uri
        Method = $Method
        Headers = $Headers
        TimeoutSec = $TimeoutSec
        UseBasicParsing = $true
    }
    if ($null -ne $Body) {
        $params.ContentType = "application/json; charset=utf-8"
        $params.Body = if ($Body -is [string]) { $Body } else { $Body | ConvertTo-Json -Depth 12 -Compress }
    }

    try {
        $response = Invoke-WebRequest @params
        $content = $response.Content
        [pscustomobject]@{
            StatusCode = [int]$response.StatusCode
            Headers = $response.Headers
            Content = $content
            Json = if ($content) { try { $content | ConvertFrom-Json } catch { $null } } else { $null }
        }
    }
    catch [Net.WebException] {
        $response = $_.Exception.Response
        if ($null -eq $response) { throw }
        $reader = New-Object IO.StreamReader($response.GetResponseStream())
        $content = $reader.ReadToEnd()
        $reader.Dispose()
        [pscustomobject]@{
            StatusCode = [int]$response.StatusCode
            Headers = $response.Headers
            Content = $content
            Json = if ($content) { try { $content | ConvertFrom-Json } catch { $null } } else { $null }
        }
    }
}

# 自动登录流程：生成随机UUID，将验证码8888临时写入Redis，调用真实登录
# 接口取得Token，然后删除临时验证码，避免污染测试环境。
function New-LoginToken {
    param([string]$Username, [string]$Password)
    $uuid = [Guid]::NewGuid().ToString("N")
    $captchaKey = "sss:login:verificationCode:$uuid"
    $temporaryRedisKeys.Add($captchaKey)
    $null = Invoke-Redis SET $captchaKey "8888" EX "90"
    $response = Invoke-LocalHttp `
        -Uri "$SystemUrl/system/login/login" `
        -Method POST `
        -Body @{
            username = $Username
            password = $Password
            uuid = $uuid
            verificationCode = "8888"
        }
    $null = Invoke-Redis DEL $captchaKey
    $token = [string]$response.Json.data.data.token
    if ([string]::IsNullOrWhiteSpace($token)) {
        $token = [string]$response.Json.data.token
    }
    return [pscustomobject]@{
        Response = $response
        Token = $token
    }
}

# 以下编码和压缩函数属于安全探针辅助能力，保留用于扩展JWT检查。
function ConvertTo-Base64Url {
    param([byte[]]$Bytes)
    return [Convert]::ToBase64String($Bytes).TrimEnd("=").Replace("+", "-").Replace("/", "_")
}

function Compress-Gzip {
    param([byte[]]$Bytes)
    $output = New-Object IO.MemoryStream
    $gzip = New-Object IO.Compression.GZipStream($output, [IO.Compression.CompressionMode]::Compress, $true)
    $gzip.Write($Bytes, 0, $Bytes.Length)
    $gzip.Dispose()
    $compressed = $output.ToArray()
    $output.Dispose()
    return $compressed
}

# 使用项目自身JwtUtil生成测试Token，验证固定签名密钥是否可能导致身份伪造。
# 这是对JWT密钥管理风险的受控复现，不会修改真实用户数据。
function New-ProjectJwt {
    param([string]$Username)

    $commonModule = Join-Path $BackendRoot "framework\sss-common"
    $classesDir = Join-Path $commonModule "target\classes"
    $jwtClass = Join-Path $classesDir "com\dam\utils\JwtUtil.class"
    if (-not (Test-Path -LiteralPath $jwtClass)) {
        & mvn.cmd -q -f (Join-Path $commonModule "pom.xml") compile "-DskipTests=true"
        if ($LASTEXITCODE -ne 0) { throw "sss-common编译失败，无法运行JWT验证。" }
    }

    $helperDir = Join-Path $env:TEMP ("sss-security-jwt-" + [Guid]::NewGuid().ToString("N"))
    $null = New-Item -ItemType Directory -Path $helperDir
    $classpathFile = Join-Path $helperDir "classpath.txt"
    $sourceFile = Join-Path $helperDir "SecurityJwtProbe.java"
    try {
        & mvn.cmd -q -f (Join-Path $commonModule "pom.xml") dependency:build-classpath `
            "-Dmdep.outputFile=$classpathFile" "-DincludeScope=runtime"
        if ($LASTEXITCODE -ne 0 -or -not (Test-Path -LiteralPath $classpathFile)) {
            throw "无法生成sss-common运行时类路径。"
        }

        $source = @'
import com.dam.utils.JwtUtil;

public class SecurityJwtProbe {
    public static void main(String[] args) {
        System.out.print(JwtUtil.createToken(1L, args[0], 1L, 1L, 0));
    }
}
'@
        [IO.File]::WriteAllText($sourceFile, $source, (New-Object Text.UTF8Encoding($false)))
        $dependencyClasspath = (Get-Content -LiteralPath $classpathFile -Raw).Trim()
        $compileClasspath = "$classesDir;$dependencyClasspath"
        & javac -encoding UTF-8 -cp $compileClasspath $sourceFile
        if ($LASTEXITCODE -ne 0) { throw "JWT验证辅助程序编译失败。" }
        $runtimeClasspath = "$helperDir;$compileClasspath"
        $token = (& java -cp $runtimeClasspath SecurityJwtProbe $Username | Out-String).Trim()
        if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($token)) {
            throw "项目JwtUtil未能生成临时Token。"
        }
        return $token
    }
    finally {
        Remove-Item -LiteralPath $helperDir -Recurse -Force -ErrorAction SilentlyContinue
    }
}

# --------------------------- 五、通用检查辅助函数 ------------------------------
# 分别用于安全统计数组数量和按正则表达式扫描项目源码。
function Get-ArrayCount {
    param($Value)
    if ($null -eq $Value) { return 0 }
    return @($Value).Count
}

function Test-SourcePattern {
    param([string]$RelativePath, [string]$Pattern)
    $path = Join-Path $BackendRoot $RelativePath
    if (-not (Test-Path -LiteralPath $path)) { return $false }
    return [regex]::IsMatch((Get-Content -LiteralPath $path -Raw -Encoding UTF8), $Pattern)
}

try {
    # ------------------------- 六、测试前环境检查 ------------------------------
    # 四个端口必须可访问，否则只能说明服务未启动，不能形成有效安全结论。
    Write-Host "检查本机测试环境..."
    foreach ($target in @(
        @{ Name = "前端"; Port = 6090 },
        @{ Name = "网关"; Port = 6001 },
        @{ Name = "系统服务"; Port = 6000 },
        @{ Name = "Redis"; Port = $RedisPort }
    )) {
        if (-not (Test-NetConnection $RedisHost -Port $target.Port -InformationLevel Quiet -WarningAction SilentlyContinue)) {
            throw "$($target.Name)端口 $($target.Port) 未启动。"
        }
    }
    $null = Invoke-Redis PING

    # ------------------------- 七、登录与身份认证测试 --------------------------
    # SEC-AUTH-01～06覆盖合法登录、错误密码、防暴力破解、Token缺失、
    # Token伪造和登出重放，回答“系统能否可靠确认请求者身份”。
    Write-Host "执行登录与认证安全测试..."

    # 合法账号应获得Token，这是后续用例的测试基线。
    $adminLogin = New-LoginToken $AdminUsername $AdminPassword
    $storeLogin = New-LoginToken $StoreUsername $StorePassword
    $adminToken = $adminLogin.Token
    $storeToken = $storeLogin.Token
    Add-SecurityResult "SEC-AUTH-01" "合法登录" `
        $(if ($adminToken -and $storeToken) { "通过" } else { "未通过" }) `
        "admin和two均完成登录：$([bool]($adminToken -and $storeToken))；admin=$($adminLogin.Response.Json.message)，two=$($storeLogin.Response.Json.message)"

    # 错误密码不能取得Token，验证基本口令校验。
    $wrongLogin = New-LoginToken $AdminUsername "security-test-wrong-password"
    Add-SecurityResult "SEC-AUTH-02" "错误密码" `
        $(if (-not $wrongLogin.Token) { "通过" } else { "未通过" }) `
        "错误密码返回业务码 $($wrongLogin.Response.Json.code)，未获得Token：$([bool](-not $wrongLogin.Token))"

    # 连续五次错误后立即正确登录；仍可登录说明没有账号锁定或延迟机制。
    $wrongCodes = @()
    for ($i = 1; $i -le 5; $i++) {
        $wrongCodes += (New-LoginToken $AdminUsername "security-test-wrong-password").Response.Json.code
    }
    $afterFailures = New-LoginToken $AdminUsername $AdminPassword
    Add-SecurityResult "SEC-AUTH-03" "连续登录失败锁定" `
        $(if ($afterFailures.Token) { "未通过" } else { "通过" }) `
        "连续5次错误后仍可立即正确登录：$([bool]$afterFailures.Token)"

    # 受保护接口在未携带Token时应拒绝请求。
    $noToken = Invoke-LocalHttp "$SystemUrl/system/menu/list?page=1&limit=100"
    Add-SecurityResult "SEC-AUTH-04" "未携带Token" `
        $(if ([string]$noToken.Json.data -eq "PERMISSION") { "通过" } else { "未通过" }) `
        "响应data=$($noToken.Json.data)"

    # 随机构造的无效Token不能被识别为合法身份。
    $badToken = Invoke-LocalHttp "$SystemUrl/system/menu/list?page=1&limit=100" -Headers @{ token = "invalid.jwt.token" }
    Add-SecurityResult "SEC-AUTH-05" "伪造格式Token" `
        $(if ([string]$badToken.Json.data -eq "PERMISSION") { "通过" } else { "未通过" }) `
        "响应data=$($badToken.Json.data)"

    # 登出后再次使用旧Token，验证服务端是否具备Token撤销能力。
    $logoutLogin = New-LoginToken $AdminUsername $AdminPassword
    $null = Invoke-LocalHttp "$SystemUrl/system/login/logout" -Method POST -Headers @{ token = $logoutLogin.Token }
    $afterLogout = Invoke-LocalHttp "$SystemUrl/system/menu/list?page=1&limit=100" -Headers @{ token = $logoutLogin.Token }
    Add-SecurityResult "SEC-AUTH-06" "登出后重放" `
        $(if ([string]$afterLogout.Json.data -eq "PERMISSION") { "通过" } else { "未通过" }) `
        "登出后响应data=$($afterLogout.Json.data)"

    $adminLogin = New-LoginToken $AdminUsername $AdminPassword
    $adminToken = $adminLogin.Token

    # ------------------------- 八、RBAC访问控制测试 ----------------------------
    # SEC-RBAC-01～05分别用管理员和门店管理员访问系统管理接口。
    # 核心不是“是否登录”，而是“当前角色是否有权访问该资源”。

    # 管理员能够读取菜单，证明管理员Token及测试接口本身有效。
    $adminMenu = Invoke-LocalHttp "$SystemUrl/system/menu/list?page=1&limit=100" -Headers @{ token = $adminToken }
    $adminMenuTotal = [int]$adminMenu.Json.page.totalCount
    Add-SecurityResult "SEC-RBAC-01" "管理员权限" `
        $(if ($adminMenuTotal -gt 0) { "通过" } else { "未通过" }) `
        "管理员读取菜单总数：$adminMenuTotal"

    # 门店管理员不应访问系统级菜单，否则属于垂直越权。
    $storeMenu = Invoke-LocalHttp "$SystemUrl/system/menu/list?page=1&limit=100" -Headers @{ token = $storeToken }
    $storeMenuTotal = [int]$storeMenu.Json.page.totalCount
    Add-SecurityResult "SEC-RBAC-02" "门店管理员访问系统菜单" `
        $(if ($storeMenuTotal -gt 0) { "未通过" } else { "通过" }) `
        "门店管理员读取菜单总数：$storeMenuTotal"

    # 检查低权限账号能否读取系统用户详情及password字段。
    $storeUser = Invoke-LocalHttp "$SystemUrl/system/user/info/1" -Headers @{ token = $storeToken }
    $storeUserHasPassword = $null -ne $storeUser.Json.data.password
    Add-SecurityResult "SEC-RBAC-03" "门店管理员读取系统用户" `
        $(if ($null -ne $storeUser.Json.data.id) { "未通过" } else { "通过" }) `
        "返回用户ID=$($storeUser.Json.data.id)，包含password字段=$storeUserHasPassword"

    # 菜单分配和角色分配均属于系统管理员权限，低权限角色不应获得数据。
    $menuAssign = Invoke-LocalHttp "$SystemUrl/system/menu/toAssign/1" -Headers @{ token = $storeToken }
    $menuAssignCount = Get-ArrayCount $menuAssign.Json.data
    Add-SecurityResult "SEC-RBAC-04" "门店管理员查看菜单分配" `
        $(if ($menuAssignCount -gt 0) { "未通过" } else { "通过" }) `
        "返回菜单分配记录：$menuAssignCount"

    $roleAssign = Invoke-LocalHttp "$SystemUrl/system/role/toAssign/1" -Headers @{ token = $storeToken }
    $roleDataPresent = $null -ne $roleAssign.Json.data.allRoles
    Add-SecurityResult "SEC-RBAC-05" "门店管理员查看角色分配" `
        $(if ($roleDataPresent) { "未通过" } else { "通过" }) `
        "返回allRoles和userRoleIds：$roleDataPresent"

    # ------------------------- 九、敏感数据暴露测试 ----------------------------
    # SEC-DATA-01～03在没有认证头的情况下访问用户接口，同时检查返回字段
    # 是否符合“最小必要数据”原则。

    # 匿名请求不应批量获得用户记录。
    $publicUsers = Invoke-LocalHttp "$SystemUrl/system/user/listUserEntityByStoreId?storeId=4"
    $publicUserCount = Get-ArrayCount $publicUsers.Json.userList
    Add-SecurityResult "SEC-DATA-01" "未认证批量用户查询" `
        $(if ($publicUserCount -gt 0) { "未通过" } else { "通过" }) `
        "未认证返回用户记录：$publicUserCount"

    # 即使业务允许查询，也不应返回密码、手机号、邮箱和openid等字段。
    $firstPublicUser = @($publicUsers.Json.userList) | Select-Object -First 1
    $sensitiveNames = @("password", "phone", "mail", "openid")
    $returnedSensitive = @($sensitiveNames | Where-Object { $null -ne $firstPublicUser.PSObject.Properties[$_] })
    Add-SecurityResult "SEC-DATA-02" "用户敏感字段最小化" `
        $(if ($returnedSensitive.Count -gt 0) { "未通过" } else { "通过" }) `
        "返回敏感字段：$($returnedSensitive -join ', ')"

    # Token放在URL参数中容易进入日志；接口也不应返回password字段。
    $tokenUser = Invoke-LocalHttp "$SystemUrl/system/user/getUserEntityByToken?token=$([Uri]::EscapeDataString($adminToken))"
    $tokenUserHasPassword = $null -ne $tokenUser.Json.user.password
    Add-SecurityResult "SEC-DATA-03" "Token查询用户实体" `
        $(if ($tokenUserHasPassword) { "未通过" } else { "通过" }) `
        "未带认证头仍返回用户且包含password字段：$tokenUserHasPassword"

    # ------------------------- 十、认证绕过组合测试 ----------------------------
    # SEC-AUTH-07验证匿名用户能否写入权限缓存，SEC-AUTH-08再验证测试Token
    # 能否使用该缓存访问菜单。两项组合用于复现完整认证绕过攻击链。

    # 使用随机用户名，避免覆盖真实账号的Redis权限数据。
    $shadowUsername = "security_test_shadow_" + [Guid]::NewGuid().ToString("N")
    $shadowKey = "sss:authority:permissionList:$shadowUsername"
    $temporaryRedisKeys.Add($shadowKey)
    $authorityWrite = Invoke-LocalHttp `
        "$SystemUrl/system/menu/storeAuthoritiesToRedis" `
        -Method POST `
        -Body @{ userId = 1; username = $shadowUsername }
    $authorityExists = [int](Invoke-Redis EXISTS $shadowKey)
    Add-SecurityResult "SEC-AUTH-07" "未认证权限缓存写入" `
        $(if ($authorityExists -eq 1) { "未通过" } else { "通过" }) `
        "接口业务码=$($authorityWrite.Json.code)，临时权限键存在=$authorityExists"

    # 若生成的测试Token能够读取菜单，说明固定JWT密钥与匿名缓存写入可组合利用。
    $forgedToken = New-ProjectJwt $shadowUsername
    $forgedMenu = Invoke-LocalHttp "$SystemUrl/system/menu/list?page=1&limit=100" -Headers @{ token = $forgedToken }
    $forgedMenuTotal = [int]$forgedMenu.Json.page.totalCount
    Add-SecurityResult "SEC-AUTH-08" "认证绕过组合验证" `
        $(if ($forgedMenuTotal -gt 0) { "未通过" } else { "通过" }) `
        "临时伪造Token读取菜单总数：$forgedMenuTotal"
    $null = Invoke-Redis DEL $shadowKey

    # ------------------------- 十一、第三方凭证接口测试 ------------------------
    # OSS策略包含accessId、policy、signature等临时凭证，匿名请求不应获得。
    $oss = Invoke-LocalHttp "$GatewayUrl/thirdParty/oss/policy"
    $ossFields = @("accessId", "policy", "signature", "host", "expire") |
        Where-Object { $null -ne $oss.Json.data.PSObject.Properties[$_] }
    Add-SecurityResult "SEC-DATA-04" "OSS上传签名" `
        $(if (@($ossFields).Count -ge 3) { "未通过" } else { "通过" }) `
        "未认证响应包含签名相关字段数：$(@($ossFields).Count)"

    # ------------------------- 十二、输入安全测试 ------------------------------
    # SQL注入测试比较正常基线与恶意输入的查询结果；XSS测试提交脚本标签，
    # 检查服务端是否将恶意内容原样反射到响应。
    $baseline = Invoke-LocalHttp "$SystemUrl/system/user/1/10" -Method POST -Headers @{ token = $adminToken } -Body @{ username = "security_test_nonexistent_user" }
    $sqlInput = Invoke-LocalHttp "$SystemUrl/system/user/1/10" -Method POST -Headers @{ token = $adminToken } -Body @{ username = "' OR 1=1 --" }
    $baselineTotal = [int]$baseline.Json.page.totalCount
    $sqlTotal = [int]$sqlInput.Json.page.totalCount
    Add-SecurityResult "SEC-INPUT-01" "SQL注入型输入" `
        $(if ($sqlInput.StatusCode -lt 500 -and $sqlTotal -eq $baselineTotal) { "通过" } else { "未通过" }) `
        "基线总数=$baselineTotal，注入型输入总数=$sqlTotal，HTTP=$($sqlInput.StatusCode)"

    $xssText = "<script>alert(1)</script>"
    $xssInput = Invoke-LocalHttp "$SystemUrl/system/user/1/10" -Method POST -Headers @{ token = $adminToken } -Body @{ username = $xssText }
    $xssReflected = $xssInput.Content.Contains($xssText)
    Add-SecurityResult "SEC-INPUT-02" "XSS型输入" `
        $(if ($xssInput.StatusCode -lt 500 -and -not $xssReflected) { "通过" } else { "未通过" }) `
        "HTTP=$($xssInput.StatusCode)，响应反射脚本=$xssReflected"

    # ------------------------- 十三、CORS跨域策略测试 --------------------------
    # 模拟恶意网站发起预检请求。若系统反射恶意Origin并允许携带凭证，
    # 第三方网页可能以当前用户身份跨域调用系统接口。
    $cors = Invoke-LocalHttp `
        "$GatewayUrl/system/login/login" `
        -Method OPTIONS `
        -Headers @{
            Origin = "https://evil.example"
            "Access-Control-Request-Method" = "POST"
            "Access-Control-Request-Headers" = "content-type,token"
        }
    $allowOrigin = [string]$cors.Headers["Access-Control-Allow-Origin"]
    $allowCredentials = [string]$cors.Headers["Access-Control-Allow-Credentials"]
    Add-SecurityResult "SEC-CORS-01" "恶意来源跨域" `
        $(if ($allowOrigin -eq "https://evil.example" -and $allowCredentials -eq "true") { "未通过" } else { "通过" }) `
        "Allow-Origin=$allowOrigin，Allow-Credentials=$allowCredentials"

    # ------------------------- 十四、传输与HTTP安全配置 ------------------------
    # 检查HTTPS和常见安全响应头，用于降低劫持、点击劫持、MIME嗅探等风险。
    $frontend = Invoke-LocalHttp $FrontendUrl
    $publicEndpoint = Invoke-LocalHttp "$SystemUrl/system/login/generateVerificationCode"
    $requiredHeaders = @(
        "Strict-Transport-Security",
        "Content-Security-Policy",
        "X-Content-Type-Options",
        "X-Frame-Options",
        "Referrer-Policy",
        "Permissions-Policy"
    )
    $missingHeaders = @($requiredHeaders | Where-Object {
        -not $frontend.Headers[$_] -or -not $publicEndpoint.Headers[$_]
    })
    Add-SecurityResult "SEC-CONFIG-01" "安全响应头与HTTPS" `
        $(if ($missingHeaders.Count -gt 0 -or $FrontendUrl.StartsWith("http://")) { "未通过" } else { "通过" }) `
        "使用HTTP，缺失或不完整的安全头：$($missingHeaders -join ', ')"

    # TRACE可能回显请求内容，生产环境通常应禁用；以下状态码均表示拒绝。
    $trace = Invoke-LocalHttp "$GatewayUrl/" -Method TRACE
    Add-SecurityResult "SEC-HTTP-01" "TRACE方法" `
        $(if ($trace.StatusCode -in @(400, 403, 404, 405, 501)) { "通过" } else { "未通过" }) `
        "TRACE返回HTTP $($trace.StatusCode)"

    # 生产环境公开Swagger会暴露接口路径、参数和数据结构。
    $swagger = Invoke-LocalHttp "$SystemUrl/swagger-ui.html"
    Add-SecurityResult "SEC-DOC-01" "API文档暴露" `
        $(if ($swagger.StatusCode -eq 200 -and $swagger.Content -match "swagger") { "未通过" } else { "通过" }) `
        "系统服务Swagger返回HTTP $($swagger.StatusCode)"

    # ------------------------- 十五、源码静态安全检查 --------------------------
    # 动态测试观察运行结果，本板块直接扫描源码和配置文件，检查固定JWT密钥、
    # Token过长有效期、敏感接口放行、敏感日志以及明文密码配置。
    $jwtWeak = Test-SourcePattern `
        "framework\sss-common\src\main\java\com\dam\utils\JwtUtil.java" `
        'tokenExpiration\s*=\s*365\s*\*|tokenSignKey\s*=\s*"[^"]+"'
    $ignoredSensitive = Test-SourcePattern `
        "framework\sss-security\src\main\java\com\dam\config\WebSecurityConfig.java" `
        'listUserEntityByStoreId|storeAuthoritiesToRedis|getUserEntityByToken'
    $sensitiveLogging = Test-SourcePattern `
        "framework\sss-security\src\main\java\com\dam\filter\TokenLoginFilter.java" `
        'loginVo:|token:'
    $configFiles = Get-ChildItem -LiteralPath $BackendRoot -Recurse -File -Include "*.yml", "*.yaml", "*.properties"
    $plainConfig = $null -ne ($configFiles | Select-String -Pattern '^\s*(password|app[_-]?secret)\s*[:=]\s*\S+' | Select-Object -First 1)
    Add-SecurityResult "SEC-CONFIG-02" "敏感配置与日志" `
        $(if ($jwtWeak -or $ignoredSensitive -or $sensitiveLogging -or $plainConfig) { "未通过" } else { "通过" }) `
        "固定JWT/长有效期=$jwtWeak，敏感接口放行=$ignoredSensitive，敏感日志=$sensitiveLogging，明文配置=$plainConfig"

    # BCrypt具有加盐和可调计算成本，适合密码存储；此处检查项目是否使用它。
    $bcryptFound = $null -ne (Get-ChildItem -LiteralPath $BackendRoot -Recurse -File -Filter "*.java" |
        Select-String -Pattern 'BCryptPasswordEncoder' |
        Select-Object -First 1)
    Add-SecurityResult "SEC-CRYPTO-01" "密码存储算法" `
        $(if ($bcryptFound) { "通过" } else { "未通过" }) `
        "源码使用BCryptPasswordEncoder：$bcryptFound"

    # 这里只按pom.xml识别明显旧版本，不等同于专业SCA或完整CVE漏洞扫描，
    # 所以结果记为“风险提示”，不能直接宣称组件一定存在可利用漏洞。
    $rootPom = Get-Content -LiteralPath (Join-Path $BackendRoot "pom.xml") -Raw -Encoding UTF8
    $oldDependencies = @()
    if ($rootPom -match '2\.1\.18\.RELEASE') { $oldDependencies += "Spring Boot 2.1.18.RELEASE" }
    if ($rootPom -match 'Greenwich\.SR6') { $oldDependencies += "Spring Cloud Greenwich.SR6" }
    if ($rootPom -match '<fastjson\.version>1\.2\.80</fastjson\.version>') { $oldDependencies += "Fastjson 1.2.80" }
    if ($rootPom -match '<jwt\.version>0\.7\.0</jwt\.version>') { $oldDependencies += "JJWT 0.7.0" }
    Add-SecurityResult "SEC-DEP-01" "依赖版本风险" "风险提示" `
        "识别到旧组件：$($oldDependencies -join ', ')；本项不等同于完整CVE扫描"

    # ------------------------- 十六、接口限流测试 ------------------------------
    # 连续发送130次请求，业务码201表示触发限流。它验证基础流量保护，
    # 但不能替代JMeter压力测试或专业DDoS防护测试。
    $rateSuccess = 0
    $rateLimited = 0
    for ($i = 1; $i -le 130; $i++) {
        $rateResponse = Invoke-LocalHttp "$SystemUrl/system/menu/list?page=1&limit=1"
        if ([int]$rateResponse.Json.code -eq 201) {
            $rateLimited++
        }
        else {
            $rateSuccess++
        }
    }
    Add-SecurityResult "SEC-RATE-01" "接口限流" `
        $(if ($rateLimited -gt 0) { "通过" } else { "未通过" }) `
        "130次请求中正常=$rateSuccess，受限=$rateLimited"
}
catch {
    # 这里处理的是环境、网络或脚本异常，与“安全用例未通过”含义不同。
    Write-Error $_
}
finally {
    # ------------------------- 十七、清理与结果输出 ----------------------------
    # 无论成功还是异常退出，都删除测试生成的验证码和权限缓存键。
    foreach ($key in $temporaryRedisKeys | Select-Object -Unique) {
        try { $null = Invoke-Redis DEL $key } catch { Write-Warning "临时Redis键清理失败：$key" }
    }

    $orderedIds = @(
        "SEC-AUTH-01", "SEC-AUTH-02", "SEC-AUTH-03", "SEC-AUTH-04", "SEC-AUTH-05", "SEC-AUTH-06",
        "SEC-RBAC-01", "SEC-RBAC-02", "SEC-RBAC-03", "SEC-RBAC-04", "SEC-RBAC-05",
        "SEC-DATA-01", "SEC-DATA-02", "SEC-DATA-03", "SEC-AUTH-07", "SEC-AUTH-08", "SEC-DATA-04",
        "SEC-INPUT-01", "SEC-INPUT-02", "SEC-CORS-01", "SEC-CONFIG-01", "SEC-HTTP-01",
        "SEC-RATE-01", "SEC-DOC-01", "SEC-CONFIG-02", "SEC-CRYPTO-01", "SEC-DEP-01"
    )
    $orderedResults = foreach ($id in $orderedIds) {
        $results | Where-Object Id -eq $id | Select-Object -First 1
    }
    $orderedResults = @($orderedResults | Where-Object { $null -ne $_ })

    # TXT用于阅读和插入报告，CSV用于表格统计，JSON便于程序继续处理。
    $csvPath = Join-Path $ResultRoot "security_results.csv"
    $jsonPath = Join-Path $ResultRoot "security_summary.json"
    $textPath = Join-Path $ProjectRoot "测试结果-安全测试.txt"
    $orderedResults | Export-Csv -LiteralPath $csvPath -NoTypeInformation -Encoding UTF8

    $summary = [ordered]@{
        generatedAt = (Get-Date).ToString("yyyy-MM-dd HH:mm:ss")
        total = $orderedResults.Count
        passed = @($orderedResults | Where-Object Status -eq "通过").Count
        failed = @($orderedResults | Where-Object Status -eq "未通过").Count
        warnings = @($orderedResults | Where-Object Status -eq "风险提示").Count
        errors = @($orderedResults | Where-Object Status -eq "执行错误").Count
        resultDirectory = $ResultRoot
    }
    $summary | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $jsonPath -Encoding UTF8

    $lines = @(
        "安全测试结果"
        "===================="
        "总数：$($summary.total)"
        "通过：$($summary.passed)"
        "未通过：$($summary.failed)"
        "风险提示：$($summary.warnings)"
        "执行错误：$($summary.errors)"
        "===================="
        ""
    )
    $lines += $orderedResults | ForEach-Object {
        "[$($_.Status)] $($_.Id) $($_.Name)：$($_.Actual)"
    }
    $lines | Set-Content -LiteralPath $textPath -Encoding UTF8

    Write-Host ""
    Write-Host "安全测试汇总"
    Write-Host "===================="
    Write-Host "总数：$($summary.total)"
    Write-Host "通过：$($summary.passed)"
    Write-Host "未通过：$($summary.failed)"
    Write-Host "风险提示：$($summary.warnings)"
    Write-Host "执行错误：$($summary.errors)"
    Write-Host "===================="
    Write-Host "文本结果：$textPath"
    Write-Host "CSV结果：$csvPath"
    Write-Host "JSON结果：$jsonPath"
}
