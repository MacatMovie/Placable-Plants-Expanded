@echo off
setlocal
cd /d "%~dp0"
call "%~dp0Build-One.bat" A
exit /b %ERRORLEVEL%
