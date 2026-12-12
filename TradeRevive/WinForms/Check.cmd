@echo off
setlocal
cd /d "%~dp0"
if not exist "Tool Xiang.Runtime.dll" (
  echo Copy Tool Xiang.Runtime.dll from the original V7.20 Tool Xiang folder here first.
  goto end
)
if exist "Tool Xiang.exe" goto wrong
if exist "TOOLTOAN.exe" goto wrong
if exist "options.txt" goto wrong
if exist "result.txt" goto wrong
FormCheck.exe >result.txt 2>&1
if errorlevel 1 goto fail
FormCheck.exe --read >>result.txt 2>&1
if errorlevel 1 goto fail
echo PASS - open result.txt and check for PASS save 7 and PASS reload 7.
goto end
:wrong
echo Please extract to a new empty folder separate from the game.
goto end
:fail
echo Check failed. Review result.txt locally. Share only the error type, no account information.
:end
pause
