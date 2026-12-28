@echo off
setlocal enabledelayedexpansion

REM ============================================================================
REM File Name   : Build_Publish.bat
REM Version     : 1.0
REM Credit      : Made And Checked By DELTA SYNTH & Gemini AI
REM               Original vLabeler by sdercolin
REM Purpose     : Deep-clean all old compiled DLL/EXE/cache files across the
REM               workspace, compile vLabeler with icon embedded, and export
REM               all executable + runtime DLLs + app libraries into Publish\
REM ============================================================================

set "ROOT_DIR=%~dp0"
if "%ROOT_DIR:~-1%"=="\" set "ROOT_DIR=%ROOT_DIR:~0,-1%"
cd /d "%ROOT_DIR%"

set "NO_PAUSE=0"
set "FULL_CLEAN=0"
for %%A in (%*) do (
    if /i "%%~A"=="--no-pause" set "NO_PAUSE=1"
    if /i "%%~A"=="--full-clean" set "FULL_CLEAN=1"
)

REM Prepare timestamped log file (never delete existing logs)
set "LOG_DIR=%ROOT_DIR%\logs"
if not exist "%LOG_DIR%" mkdir "%LOG_DIR%" >nul 2>&1
for /f "usebackq delims=" %%T in (`powershell -NoProfile -Command "Get-Date -Format 'dd-MM-yyyy_HH-mm-ss'"`) do set "TIMESTAMP=%%T"
set "LOG_FILE=%LOG_DIR%\build_publish_%TIMESTAMP%.log"

echo ============================================================================ > "%LOG_FILE%"
echo [INFO] vLabeler Publish Compiler started at %TIMESTAMP% >> "%LOG_FILE%"
echo ============================================================================ >> "%LOG_FILE%"

echo.
echo ============================================================================
echo   vLabeler Thai UI - Clean, Compile and Export to Publish\
echo   Log: %LOG_FILE%
echo ============================================================================
echo.

REM Read current app.version from gradle.properties
set "APP_VERSION=2.0.0"
for /f "usebackq tokens=1,* delims==" %%A in ("%ROOT_DIR%\gradle.properties") do (
    if /i "%%A"=="app.version" set "APP_VERSION=%%B"
)
echo [INFO] Target Application Version: %APP_VERSION%
echo [INFO] Target Application Version: %APP_VERSION% >> "%LOG_FILE%"

REM ----------------------------------------------------------------------------
REM STEP 1: Resolve JDK 17 (required by Gradle 7.3.3 & jpackage)
REM ----------------------------------------------------------------------------
echo [STEP 1/4] Resolving JDK 17 environment...
echo [STEP 1/4] Resolving JDK 17 environment... >> "%LOG_FILE%"
call "%ROOT_DIR%\tools\resolve_jdk17.bat" >> "%LOG_FILE%" 2>&1
if errorlevel 1 (
    echo [ERROR] JDK 17 could not be located or provisioned. See %LOG_FILE%
    goto :fail
)
echo [OK] JDK 17 active: %JAVA_HOME%

REM ----------------------------------------------------------------------------
REM STEP 2: Full Pre-Build Deep Clean (Delete ALL old DLLs, EXEs, and junk)
REM ----------------------------------------------------------------------------
echo [STEP 2/4] Deep-cleaning old Publish artifacts, DLLs, EXEs, and build caches...
echo [STEP 2/4] Deep-cleaning old Publish artifacts, DLLs, EXEs, and build caches... >> "%LOG_FILE%"

REM Stop running vLabeler.exe if active so locked DLL/EXE files can be removed
tasklist /fi "imagename eq vLabeler.exe" 2>nul | findstr /i "vLabeler.exe" >nul
if not errorlevel 1 (
    echo [WARN] Running vLabeler.exe detected. Closing before cleanup...
    echo [WARN] Running vLabeler.exe detected. Closing before cleanup... >> "%LOG_FILE%"
    taskkill /f /im vLabeler.exe >> "%LOG_FILE%" 2>&1
    ping -n 3 127.0.0.1 >nul
)

REM Wipe Publish directory completely so zero obsolete DLL/EXE files remain
set "PUBLISH_DIR=%ROOT_DIR%\Publish"
if exist "%PUBLISH_DIR%" (
    echo [CLEAN] Removing existing Publish directory and all previous DLL/EXE files... >> "%LOG_FILE%"
    rmdir /s /q "%PUBLISH_DIR%" >> "%LOG_FILE%" 2>&1
    if exist "%PUBLISH_DIR%" (
        echo [ERROR] Could not fully delete old Publish directory. Close any apps using files in Publish\.
        echo [ERROR] Could not fully delete old Publish directory. >> "%LOG_FILE%"
        goto :fail
    )
)
mkdir "%PUBLISH_DIR%" >nul 2>&1

REM Clean all packaged binaries, jars, processed resources, and build junk
for %%D in (
    "%ROOT_DIR%\build\compose"
    "%ROOT_DIR%\build\libs"
    "%ROOT_DIR%\build\distributions"
    "%ROOT_DIR%\build\tmp"
    "%ROOT_DIR%\build\processedResources"
) do (
    if exist "%%~D" (
        echo [CLEAN] Removing "%%~D" >> "%LOG_FILE%"
        rmdir /s /q "%%~D" >> "%LOG_FILE%" 2>&1
    )
)

REM Remove stray temporary junk files at root (never touch logs\ or history\)
for %%P in ("*.tmp" "*.bak" "*.old") do (
    if exist "%ROOT_DIR%\%%~P" (
        del /f /q "%ROOT_DIR%\%%~P" >> "%LOG_FILE%" 2>&1
    )
)

REM Optional full Gradle clean when --full-clean is passed
if "%FULL_CLEAN%"=="1" (
    call "%ROOT_DIR%\gradlew.bat" clean --no-daemon >> "%LOG_FILE%" 2>&1
    if errorlevel 1 (
        echo [ERROR] Gradle clean failed. See %LOG_FILE%
        goto :fail
    )
)
echo [OK] Pre-build deep clean completed. Workspace and Publish\ are spotless.

REM ----------------------------------------------------------------------------
REM STEP 3: Compile Kotlin/JVM and Package Native Windows Distributable (.exe + .dll + icon)
REM ----------------------------------------------------------------------------
echo [STEP 3/4] Compiling vLabeler v%APP_VERSION% native executable, runtime DLLs, and icon...
echo [STEP 3/4] Compiling vLabeler v%APP_VERSION% native executable, runtime DLLs, and icon... >> "%LOG_FILE%"

call "%ROOT_DIR%\gradlew.bat" compileKotlinJvm createDistributable --no-daemon >> "%LOG_FILE%" 2>&1
if errorlevel 1 (
    echo [ERROR] Build or createDistributable failed. See %LOG_FILE%
    goto :fail
)

set "DIST_SRC=%ROOT_DIR%\build\compose\binaries\main\app\vLabeler"
if not exist "%DIST_SRC%\vLabeler.exe" (
    echo [ERROR] Compiled vLabeler.exe not found at "%DIST_SRC%\vLabeler.exe".
    echo [ERROR] Compiled vLabeler.exe not found at "%DIST_SRC%\vLabeler.exe". >> "%LOG_FILE%"
    goto :fail
)
echo [OK] Native executable and runtime DLLs compiled successfully.

REM ----------------------------------------------------------------------------
REM STEP 4: Export Freshly Compiled Files into Publish\
REM ----------------------------------------------------------------------------
echo [STEP 4/4] Exporting compiled EXE, DLLs, icon, and app libraries to Publish\...
echo [STEP 4/4] Exporting compiled EXE, DLLs, icon, and app libraries to Publish\... >> "%LOG_FILE%"

robocopy "%DIST_SRC%" "%PUBLISH_DIR%" /E /R:2 /W:1 /NFL /NDL /NP >> "%LOG_FILE%" 2>&1
set "RC=%errorlevel%"
if %RC% geq 8 (
    echo [ERROR] Robocopy export to Publish\ failed with code %RC%. See %LOG_FILE%
    goto :fail
)

REM Include standalone icon.ico inside Publish\ as well
if exist "%ROOT_DIR%\src\jvmMain\resources\icon.ico" (
    copy /y "%ROOT_DIR%\src\jvmMain\resources\icon.ico" "%PUBLISH_DIR%\icon.ico" >> "%LOG_FILE%" 2>&1
)

REM Always create portable logs\ folder alongside vLabeler.exe for session Markdown logs
if not exist "%PUBLISH_DIR%\logs" mkdir "%PUBLISH_DIR%\logs" >nul 2>&1
(
    echo vLabeler Session Logs Directory
    echo Every launch automatically creates log-dd-MM-yy_HH-mm-ss.md here with full operational history and errors.
) > "%PUBLISH_DIR%\logs\README.txt"

REM Count exported DLL files and verify vLabeler.exe
set "DLL_COUNT=0"
for /f "usebackq delims=" %%C in (`powershell -NoProfile -Command "(Get-ChildItem -Path '%PUBLISH_DIR%' -Recurse -Filter '*.dll').Count"`) do set "DLL_COUNT=%%C"

(
    echo Application : vLabeler Thai UI
    echo Version     : %APP_VERSION%
    echo Built At    : %TIMESTAMP%
    echo Executable  : vLabeler.exe ^(with embedded icon.ico^)
    echo Runtime DLLs: %DLL_COUNT% files
) > "%PUBLISH_DIR%\VERSION.txt"

echo [INFO] Export verified: Publish\vLabeler.exe + %DLL_COUNT% DLL files. >> "%LOG_FILE%"
echo.
echo ============================================================================
echo   [SUCCESS] vLabeler v%APP_VERSION% published cleanly to:
echo   %PUBLISH_DIR%\vLabeler.exe
echo   Exported runtime DLL count: %DLL_COUNT%
echo ============================================================================
echo.

if "%NO_PAUSE%"=="0" pause
exit /b 0

:fail
echo.
echo ============================================================================
echo   [FAILED] Build_Publish encountered an error. Check log:
echo   %LOG_FILE%
echo ============================================================================
echo.
if "%NO_PAUSE%"=="0" pause
exit /b 1
