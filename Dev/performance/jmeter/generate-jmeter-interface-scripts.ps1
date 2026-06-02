param(
    [int[]]$ThreadLevels = @(1, 20, 50),
    [int]$LoopsPerThread = 100
)

$ErrorActionPreference = "Stop"

$BaseDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$ScriptsDir = Join-Path $BaseDir "scripts"
$DataFile = Join-Path $BaseDir "test-data.csv"
$DataFileForJMeter = $DataFile -replace "\\", "/"
New-Item -ItemType Directory -Force -Path $ScriptsDir | Out-Null

$csv = @(
    "username,password,taskId,dateId,startDate,endDate,verificationCode",
    "one,123456,1043,31314,2023-04-10,2023-04-16,8888"
)
$csv | Set-Content -LiteralPath $DataFile -Encoding UTF8

function Escape-Xml {
    param([string]$Value)
    if ($null -eq $Value) {
        return ""
    }
    return [System.Security.SecurityElement]::Escape($Value)
}

function New-UserVariableXml {
    param(
        [string]$Name,
        [string]$Value
    )

    $escapedName = Escape-Xml $Name
    $escapedValue = Escape-Xml $Value
@"
          <elementProp name="$escapedName" elementType="Argument">
            <stringProp name="Argument.name">$escapedName</stringProp>
            <stringProp name="Argument.value">$escapedValue</stringProp>
            <stringProp name="Argument.metadata">=</stringProp>
          </elementProp>
"@
}

function New-HeaderXml {
    param(
        [string]$Name,
        [string]$Value
    )

    $escapedName = Escape-Xml $Name
    $escapedValue = Escape-Xml $Value
@"
          <elementProp name="" elementType="Header">
            <stringProp name="Header.name">$escapedName</stringProp>
            <stringProp name="Header.value">$escapedValue</stringProp>
          </elementProp>
"@
}

function New-JsonExtractorXml {
    param(
        [string]$Name,
        [string]$Variable,
        [string]$Path,
        [string]$DefaultValue
    )

    $escapedName = Escape-Xml $Name
    $escapedVariable = Escape-Xml $Variable
    $escapedPath = Escape-Xml $Path
    $escapedDefault = Escape-Xml $DefaultValue
@"
        <JSONPostProcessor guiclass="JSONPostProcessorGui" testclass="JSONPostProcessor" testname="$escapedName" enabled="true">
          <stringProp name="JSONPostProcessor.referenceNames">$escapedVariable</stringProp>
          <stringProp name="JSONPostProcessor.jsonPathExprs">$escapedPath</stringProp>
          <stringProp name="JSONPostProcessor.match_numbers">1</stringProp>
          <stringProp name="JSONPostProcessor.defaultValues">$escapedDefault</stringProp>
        </JSONPostProcessor>
        <hashTree/>
"@
}

function New-HttpSamplerXml {
    param(
        [string]$Name,
        [string]$Method,
        [string]$Path,
        [string]$Body = ""
    )

    $escapedName = Escape-Xml $Name
    $escapedMethod = Escape-Xml $Method
    $escapedPath = Escape-Xml $Path
    $escapedBody = Escape-Xml $Body
    $postBodyRaw = if ([string]::IsNullOrEmpty($Body)) { "false" } else { "true" }
    $argumentCollection = if ([string]::IsNullOrEmpty($Body)) {
@"
            <collectionProp name="Arguments.arguments"/>
"@
    } else {
@"
            <collectionProp name="Arguments.arguments">
              <elementProp name="" elementType="HTTPArgument">
                <boolProp name="HTTPArgument.always_encode">false</boolProp>
                <stringProp name="Argument.value">$escapedBody</stringProp>
                <stringProp name="Argument.metadata">=</stringProp>
              </elementProp>
            </collectionProp>
"@
    }

@"
      <HTTPSamplerProxy guiclass="HttpTestSampleGui" testclass="HTTPSamplerProxy" testname="$escapedName" enabled="true">
        <boolProp name="HTTPSampler.postBodyRaw">$postBodyRaw</boolProp>
        <elementProp name="HTTPsampler.Arguments" elementType="Arguments" guiclass="HTTPArgumentsPanel" testclass="Arguments" enabled="true">
$argumentCollection
        </elementProp>
        <stringProp name="HTTPSampler.domain">`${gatewayHost}</stringProp>
        <stringProp name="HTTPSampler.port">`${gatewayPort}</stringProp>
        <stringProp name="HTTPSampler.protocol">`${gatewayProtocol}</stringProp>
        <stringProp name="HTTPSampler.path">$escapedPath</stringProp>
        <stringProp name="HTTPSampler.method">$escapedMethod</stringProp>
        <boolProp name="HTTPSampler.follow_redirects">true</boolProp>
        <boolProp name="HTTPSampler.auto_redirects">false</boolProp>
        <boolProp name="HTTPSampler.use_keepalive">true</boolProp>
        <boolProp name="HTTPSampler.DO_MULTIPART_POST">false</boolProp>
        <boolProp name="HTTPSampler.BROWSER_COMPATIBLE_MULTIPART">false</boolProp>
      </HTTPSamplerProxy>
"@
}

function New-Jsr223RedisSamplerXml {
    $script = @'
def uuid = vars.get('uuid')
if (uuid == null || uuid.trim().length() == 0 || uuid == 'UUID_NOT_FOUND') {
    throw new IllegalStateException('uuid not found before writing captcha to Redis')
}

def redisCli = props.get('redis.cli') ?: 'C:/Program Files/Redis/redis-cli.exe'
def redisHost = props.get('redis.host') ?: '127.0.0.1'
def redisPort = props.get('redis.port') ?: '6379'
def redisPass = props.get('redis.pass') ?: '12345678'
def keyPrefix = props.get('redis.key.prefix') ?: 'sss:login:verificationCode:'
def code = vars.get('verificationCode') ?: '8888'

def command = [redisCli, '-h', redisHost, '-p', redisPort]
if (redisPass != null && redisPass.trim().length() > 0) {
    command.add('-a')
    command.add(redisPass)
}
command.add('SET')
command.add(keyPrefix + uuid)
command.add(code)
command.add('EX')
command.add('60')

def process = new ProcessBuilder(command).redirectErrorStream(true).start()
def output = process.inputStream.getText('UTF-8')
def exitCode = process.waitFor()
SampleResult.setResponseData(output, 'UTF-8')
SampleResult.setResponseCode(exitCode == 0 ? '200' : '500')
SampleResult.setResponseMessage(output)
SampleResult.setSuccessful(exitCode == 0)
if (exitCode != 0) {
    throw new IllegalStateException('redis-cli failed: ' + output)
}
'@
    $escapedScript = Escape-Xml $script
@"
      <JSR223Sampler guiclass="TestBeanGUI" testclass="JSR223Sampler" testname="SET captcha in Redis" enabled="true">
        <stringProp name="cacheKey">true</stringProp>
        <stringProp name="filename"></stringProp>
        <stringProp name="parameters"></stringProp>
        <stringProp name="script">$escapedScript</stringProp>
        <stringProp name="scriptLanguage">groovy</stringProp>
      </JSR223Sampler>
      <hashTree/>
"@
}

function New-Jsr223UuidSamplerXml {
    $script = @'
vars.put('uuid', java.util.UUID.randomUUID().toString().replace('-', ''))
'@
    $escapedScript = Escape-Xml $script
@"
      <JSR223Sampler guiclass="TestBeanGUI" testclass="JSR223Sampler" testname="Generate local uuid" enabled="true">
        <stringProp name="cacheKey">true</stringProp>
        <stringProp name="filename"></stringProp>
        <stringProp name="parameters"></stringProp>
        <stringProp name="script">$escapedScript</stringProp>
        <stringProp name="scriptLanguage">groovy</stringProp>
      </JSR223Sampler>
      <hashTree/>
"@
}

function New-LoginFlowXml {
    param(
        [bool]$UseCaptchaEndpoint = $false
    )

    $loginBody = '{"username":"${username}","password":"${password}","uuid":"${uuid}","verificationCode":"${verificationCode}"}'
    if ($UseCaptchaEndpoint) {
        $uuidSetup = New-HttpSamplerXml -Name "GET captcha uuid" -Method "GET" -Path "/system/login/generateVerificationCode"
        $uuidSetupHashTree = @"
      <hashTree>
$(New-JsonExtractorXml -Name "Extract uuid" -Variable "uuid" -Path '$.uuid' -DefaultValue "UUID_NOT_FOUND")
      </hashTree>
"@
    } else {
        $uuidSetup = New-Jsr223UuidSamplerXml
        $uuidSetupHashTree = ""
    }
    $redis = New-Jsr223RedisSamplerXml
    $login = New-HttpSamplerXml -Name "POST login token" -Method "POST" -Path "/system/login/login" -Body $loginBody
    $tokenExtractor = New-JsonExtractorXml -Name "Extract token" -Variable "token" -Path '$.data.token' -DefaultValue "TOKEN_NOT_FOUND"
@"
$uuidSetup
$uuidSetupHashTree
$redis
$login
      <hashTree>
$tokenExtractor
      </hashTree>
"@
}

function New-OnceOnlyLoginXml {
    $loginFlow = New-LoginFlowXml
@"
      <OnceOnlyController guiclass="OnceOnlyControllerGui" testclass="OnceOnlyController" testname="Login once per thread" enabled="true"/>
      <hashTree>
$loginFlow
      </hashTree>
"@
}

function New-ThreadGroupXml {
    param(
        [string]$ScenarioName,
        [int]$Threads,
        [string]$RequestXml,
        [bool]$IncludeLoginFlow,
        [int]$LoopsPerThread
    )

    $ramp = [Math]::Max(1, [Math]::Ceiling($Threads / 10))
    $loginFlow = if ($IncludeLoginFlow) { New-OnceOnlyLoginXml } else { "" }
    $escapedScenarioName = Escape-Xml $ScenarioName
@"
    <ThreadGroup guiclass="ThreadGroupGui" testclass="ThreadGroup" testname="$escapedScenarioName threads=$Threads loops=$LoopsPerThread" enabled="true">
      <stringProp name="ThreadGroup.on_sample_error">continue</stringProp>
      <elementProp name="ThreadGroup.main_controller" elementType="LoopController" guiclass="LoopControlPanel" testclass="LoopController" testname="Loop Controller" enabled="true">
        <boolProp name="LoopController.continue_forever">false</boolProp>
        <stringProp name="LoopController.loops">$LoopsPerThread</stringProp>
      </elementProp>
      <stringProp name="ThreadGroup.num_threads">$Threads</stringProp>
      <stringProp name="ThreadGroup.ramp_time">$ramp</stringProp>
      <boolProp name="ThreadGroup.same_user_on_next_iteration">true</boolProp>
      <boolProp name="ThreadGroup.scheduler">false</boolProp>
      <stringProp name="ThreadGroup.duration"></stringProp>
      <stringProp name="ThreadGroup.delay"></stringProp>
    </ThreadGroup>
    <hashTree>
      <CSVDataSet guiclass="TestBeanGUI" testclass="CSVDataSet" testname="test-data.csv" enabled="true">
        <stringProp name="delimiter">,</stringProp>
        <stringProp name="fileEncoding">UTF-8</stringProp>
        <stringProp name="filename">`${__P(data.file,$DataFileForJMeter)}</stringProp>
        <boolProp name="ignoreFirstLine">true</boolProp>
        <boolProp name="quotedData">false</boolProp>
        <boolProp name="recycle">true</boolProp>
        <stringProp name="shareMode">shareMode.all</stringProp>
        <boolProp name="stopThread">false</boolProp>
        <stringProp name="variableNames">username,password,taskId,dateId,startDate,endDate,verificationCode</stringProp>
      </CSVDataSet>
      <hashTree/>
      <HeaderManager guiclass="HeaderPanel" testclass="HeaderManager" testname="HTTP headers" enabled="true">
        <collectionProp name="HeaderManager.headers">
$(New-HeaderXml -Name "Content-Type" -Value "application/json;charset=UTF-8")
$(New-HeaderXml -Name "Accept" -Value "application/json, text/plain, */*")
$(New-HeaderXml -Name "token" -Value '${token}')
        </collectionProp>
      </HeaderManager>
      <hashTree/>
$loginFlow
$RequestXml
    </hashTree>
"@
}

function New-TestPlanXml {
    param(
        [string]$PlanName,
        [string]$ScenarioName,
        [int]$Threads,
        [string]$RequestXml,
        [bool]$IncludeLoginFlow,
        [int]$LoopsPerThread
    )

    $escapedPlanName = Escape-Xml $PlanName
    $threadGroup = New-ThreadGroupXml -ScenarioName $ScenarioName -Threads $Threads -RequestXml $RequestXml -IncludeLoginFlow $IncludeLoginFlow -LoopsPerThread $LoopsPerThread
@"
<?xml version="1.0" encoding="UTF-8"?>
<jmeterTestPlan version="1.2" properties="5.0" jmeter="5.6.3">
  <hashTree>
    <TestPlan guiclass="TestPlanGui" testclass="TestPlan" testname="$escapedPlanName" enabled="true">
      <stringProp name="TestPlan.comments">Generated scripts for intelligent scheduling system performance testing.</stringProp>
      <boolProp name="TestPlan.functional_mode">false</boolProp>
      <boolProp name="TestPlan.serialize_threadgroups">false</boolProp>
      <elementProp name="TestPlan.user_defined_variables" elementType="Arguments" guiclass="ArgumentsPanel" testclass="Arguments" testname="User Defined Variables" enabled="true">
        <collectionProp name="Arguments.arguments">
$(New-UserVariableXml -Name "gatewayProtocol" -Value "http")
$(New-UserVariableXml -Name "gatewayHost" -Value "127.0.0.1")
$(New-UserVariableXml -Name "gatewayPort" -Value "6001")
        </collectionProp>
      </elementProp>
      <stringProp name="TestPlan.user_define_classpath"></stringProp>
    </TestPlan>
    <hashTree>
$threadGroup
    </hashTree>
  </hashTree>
</jmeterTestPlan>
"@
}

$scenarios = @(
    @{
        id = "01"
        name = "login"
        display = "Login API"
        includeLoginFlow = $false
        requests = {
            New-LoginFlowXml
        }
    },
    @{
        id = "02"
        name = "query-user"
        display = "Query User API"
        includeLoginFlow = $true
        requests = {
            $body = '{}'
            $sampler = New-HttpSamplerXml -Name "TARGET query user list" -Method "POST" -Path "/system/user/1/10" -Body $body
@"
$sampler
      <hashTree/>
"@
        }
    },
    @{
        id = "03"
        name = "scheduling-task"
        display = "Scheduling Task API"
        includeLoginFlow = $true
        requests = {
            $list = New-HttpSamplerXml -Name "TARGET scheduling task list" -Method "GET" -Path "/scheduling/schedulingTask/list?page=1&limit=10&year=2023&month=4"
            $info = New-HttpSamplerXml -Name "TARGET scheduling task info" -Method "GET" -Path "/scheduling/schedulingTask/info/`${taskId}"
@"
$list
      <hashTree/>
$info
      <hashTree/>
"@
        }
    },
    @{
        id = "04"
        name = "scheduling-result"
        display = "Scheduling Result API"
        includeLoginFlow = $true
        requests = {
            $body1 = '{"dateId":"${dateId}","positionIdArr":[],"userIdList":[],"isSearchUnAssignedShifts":false}'
            $body2 = '{"startDate":"${startDate}","endDate":"${endDate}","taskId":"${taskId}"}'
            $body3 = '{"taskId":"${taskId}","page":"1","limit":"10"}'
            $shift = New-HttpSamplerXml -Name "TARGET result shift by date" -Method "POST" -Path "/scheduling/schedulingshift/listSchedulingShiftVoByDateId" -Body $body1
            $week = New-HttpSamplerXml -Name "TARGET result week view" -Method "POST" -Path "/scheduling/schedulingshift/getWeekViewData" -Body $body2
            $multi = New-HttpSamplerXml -Name "TARGET result multi algorithm" -Method "POST" -Path "/scheduling/calculate/listMultiAlgorithmResult" -Body $body3
@"
$shift
      <hashTree/>
$week
      <hashTree/>
$multi
      <hashTree/>
"@
        }
    },
    @{
        id = "05"
        name = "scheduling-calculate"
        display = "Scheduling Calculate API"
        includeLoginFlow = $true
        requests = {
            $groups = New-HttpSamplerXml -Name "GET algorithm groups" -Method "GET" -Path "/scheduling/calculate/getAllAlgorithmGroup?taskId=`${taskId}"
            $solve = New-HttpSamplerXml -Name "TARGET calculate solve" -Method "POST" -Path "/scheduling/calculate/solve" -Body '[${taskId}]'
@"
$groups
      <hashTree/>
$solve
      <hashTree/>
"@
        }
    }
)

$created = New-Object System.Collections.Generic.List[string]
foreach ($scenario in $scenarios) {
    foreach ($threads in $ThreadLevels) {
        $requestXml = & $scenario.requests
        $planName = "{0}-{1}-{2}threads" -f $scenario.id, $scenario.name, $threads
        $xml = New-TestPlanXml `
            -PlanName $planName `
            -ScenarioName $scenario.display `
            -Threads $threads `
            -RequestXml $requestXml `
            -IncludeLoginFlow ([bool]$scenario.includeLoginFlow) `
            -LoopsPerThread $LoopsPerThread

        $fileName = "{0}-{1}-{2}threads.jmx" -f $scenario.id, $scenario.name, $threads
        $path = Join-Path $ScriptsDir $fileName
        $xml | Set-Content -LiteralPath $path -Encoding UTF8
        $created.Add($path)
    }
}

Write-Host "Created test data: $DataFile"
Write-Host "Loops per thread: $LoopsPerThread"
foreach ($path in $created) {
    Write-Host "Created JMX: $path"
}
