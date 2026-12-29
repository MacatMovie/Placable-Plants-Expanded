@echo off
setlocal EnableExtensions DisableDelayedExpansion
rem Let Windows PowerShell use its native default modules when called from PowerShell 7.
set "PSModulePath="
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\Select-Build.ps1" %*
exit /b %ERRORLEVEL%
