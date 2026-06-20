@echo off
setlocal enabledelayedexpansion

rem JMeter invokes this wrapper like:
rem   redis-cli-wrapper.cmd -h host -p port [-a password] SET key value EX seconds
rem Prefer a local redis-cli if available. If it is not installed, run redis-cli
rem inside the first available Redis Docker container used by the test machine.

set "HOST=127.0.0.1"
set "PORT=6379"
set "PASS="

:parse_options
if "%~1"=="" goto run_command
if /I "%~1"=="-h" (
  set "HOST=%~2"
  shift
  shift
  goto parse_options
)
if /I "%~1"=="-p" (
  set "PORT=%~2"
  shift
  shift
  goto parse_options
)
if /I "%~1"=="-a" (
  set "PASS=%~2"
  shift
  shift
  goto parse_options
)
goto run_command

:run_command
where redis-cli.exe >nul 2>nul
if %ERRORLEVEL%==0 (
  if "%PASS%"=="" (
    redis-cli.exe -h "%HOST%" -p "%PORT%" %*
  ) else (
    redis-cli.exe -h "%HOST%" -p "%PORT%" -a "%PASS%" %*
  )
  exit /b %ERRORLEVEL%
)

set "CONTAINER="
for %%C in (sss-real-it-redis sss-performance-redis career-redis sss-redis redis) do (
  if "!CONTAINER!"=="" (
    for /f "usebackq tokens=*" %%R in (`docker inspect -f "{{.State.Running}}" %%C 2^>nul`) do (
      if /I "%%R"=="true" set "CONTAINER=%%C"
    )
  )
)

if "%CONTAINER%"=="" (
  echo No redis-cli.exe found and no known Redis Docker container is running.
  exit /b 1
)

if "%PASS%"=="" (
  docker exec "%CONTAINER%" redis-cli %*
) else (
  docker exec "%CONTAINER%" redis-cli -a "%PASS%" %*
)
exit /b %ERRORLEVEL%

