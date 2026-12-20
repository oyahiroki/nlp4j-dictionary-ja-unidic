@echo off
setlocal
cd /d "%~dp0.." || exit /b 1
call scripts\example.bat -Dexec.mainClass=nlp4j.dictionary.ja.unidic.UserDictionaryExample "-Dexec.args=%*"
exit /b %errorlevel%
