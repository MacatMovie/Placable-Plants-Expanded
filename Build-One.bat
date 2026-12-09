@echo off
setlocal EnableExtensions EnableDelayedExpansion
rem Explorer / cmd /c: keep the console window open after the build finishes.
echo %CMDCMDLINE% | findstr /I /C:" /c " >nul
if not errorlevel 1 if not defined PP_RELAUNCHED (
 set "PP_RELAUNCHED=1"
 cmd /k ""%~f0" %*"
 exit /b
)
cd /d "%~dp0"
echo.
echo ============================================================
echo Placable Plants Expanded - BUILD SELECTED
echo ============================================================
echo   1 Forge    1.20.1   v1.2.0   [Gradle 8.1.1,  Java 17]
echo   2 NeoForge 1.21.1   v1.2.0   [Gradle 8.14.3, Java 21]
echo   3 NeoForge 26.1.x   v1.2.0 [Gradle 9.5.1,  Java 25]
echo   4 NeoForge 26.2.x   v1.2.0 [Gradle 9.5.1,  Java 25]
echo   5 NeoForge 26.3.x   v1.2.0 [Gradle 9.6.1,  Java 25]
echo   6 Fabric   1.20.1   v1.2.0   [Gradle 8.14.3, Java 21]
echo   7 Fabric   1.21.1   v1.2.0   [Gradle 8.14.3, Java 21]
echo   8 Fabric   26.1.x   v1.2.0   [Gradle 9.5.1, Java 25]
echo   9 Fabric   26.2.x   v1.2.0   [Gradle 9.5.1, Java 25]
echo   10 Fabric   26.3.x   v1.2.0   [Gradle 9.6.1, Java 25]
echo   11 NeoForge 26.4.x   v1.2.0 [Gradle 9.8.2,  Java 25]
echo   12 Fabric   26.4.x   v1.2.0 [Gradle 9.8.2,  Java 25]
echo.
echo Select one or several builds, e.g. 1,2,5 or 1 2 5.
echo A = ALL twelve targets.
echo Global Gradle folder: C:\Gradle (no Gradle downloads).
echo.
if "%~1"=="" (
 set /p "selection=Build target(s): "
) else (
 set "selection=%~1"
)
if not defined selection (
 echo No builds selected.
 pause
 exit /b 1
)
set "selection=!selection:,= !"
if /I "!selection!"=="A" set "selection=1 2 3 4 5 6 7 8 9 10 11 12"
if not exist "dist" mkdir "dist"
if not exist "logs" mkdir "logs"
set "failed=0"
for %%N in (!selection!) do (
 set "target="
 set "gradleVersion="
 set "javaVersion="
 if "%%N"=="1" (set "target=forge-1.20.1" & set "gradleVersion=8.1.1" & set "javaVersion=17")
 if "%%N"=="2" (set "target=neoforge-1.21.1" & set "gradleVersion=8.14.3" & set "javaVersion=21")
 if "%%N"=="3" (set "target=neoforge-26.1.x" & set "gradleVersion=9.5.1" & set "javaVersion=25")
 if "%%N"=="4" (set "target=neoforge-26.2.x" & set "gradleVersion=9.5.1" & set "javaVersion=25")
 if "%%N"=="5" (set "target=neoforge-26.3.x" & set "gradleVersion=9.6.1" & set "javaVersion=25")
 if "%%N"=="6" (set "target=fabric-1.20.1" & set "gradleVersion=8.14.3" & set "javaVersion=21")
 if "%%N"=="7" (set "target=fabric-1.21.1" & set "gradleVersion=8.14.3" & set "javaVersion=21")
 if "%%N"=="8" (set "target=fabric-26.1.x" & set "gradleVersion=9.5.1" & set "javaVersion=25")
 if "%%N"=="9" (set "target=fabric-26.2.x" & set "gradleVersion=9.5.1" & set "javaVersion=25")
 if "%%N"=="10" (set "target=fabric-26.3.x" & set "gradleVersion=9.6.1" & set "javaVersion=25")
 if "%%N"=="11" (set "target=neoforge-26.4.x" & set "gradleVersion=9.8.2" & set "javaVersion=25")
 if "%%N"=="12" (set "target=fabric-26.4.x" & set "gradleVersion=9.8.2" & set "javaVersion=25")
 if not defined target (
  echo Unknown build option: %%N
  set "failed=1"
 ) else (
  echo.
  echo ============================================================
  echo BUILDING: !target!
  echo ============================================================
  powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\Build-Target.ps1" -Target "!target!" -GradleVersion "!gradleVersion!" -JavaVersion !javaVersion!
  if errorlevel 1 (echo FAILED: !target! & set "failed=1") else (echo SUCCESS: !target!)
 )
)
echo.
echo ============================================================
if "!failed!"=="0" (
 echo ALL SELECTED BUILDS FINISHED SUCCESSFULLY.
 echo Built JARs: %~dp0dist
) else (
 echo SELECTED BUILDS FINISHED WITH ERRORS.
 echo See individual target build logs in: %~dp0logs
)
echo ============================================================
echo.
pause
if "!failed!"=="0" (exit /b 0) else (exit /b 1)
