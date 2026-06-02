@echo off
setlocal

rem JMeter passes "-h host -p port -a password SET key value EX seconds".
rem The Redis instance used by the real performance run is a Docker container
rem named sss-performance-redis. Run redis-cli inside that container and keep
rem the actual Redis command from SET onward.

:find_command
if "%~1"=="" goto fallback
if /I "%~1"=="SET" goto run_set
shift
goto find_command

:run_set
set "COMMAND=%~1"
shift
set "KEY=%~1"
shift
set "VALUE=%~1"
shift
set "EX_FLAG=%~1"
shift
set "TTL=%~1"
docker exec sss-performance-redis redis-cli -a 12345678 %COMMAND% "%KEY%" "%VALUE%" %EX_FLAG% %TTL%
exit /b %ERRORLEVEL%

:fallback
docker exec sss-performance-redis redis-cli -a 12345678 %*
