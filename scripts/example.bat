@echo off
setlocal
cd /d "%~dp0.." || exit /b 1
set "MAVEN_OPTS=%MAVEN_OPTS% -Xmx8g -Dopennlp.max.matrix.cells=240452888"
call mvn -q test-compile exec:java %*
exit /b %errorlevel%
