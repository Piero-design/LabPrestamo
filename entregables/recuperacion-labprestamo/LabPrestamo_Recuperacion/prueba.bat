@echo off
setlocal
set "SCRIPT=%~dp0control.py"
set "CSV=%~dp0caso.csv"
if not "%~1"=="" set "CSV=%~1"
pushd "%~dp0"
python "%SCRIPT%" "%CSV%"
set "RESULT=%ERRORLEVEL%"
popd
endlocal & exit /b %RESULT%
