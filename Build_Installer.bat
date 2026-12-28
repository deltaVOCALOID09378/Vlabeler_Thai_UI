@echo off
setlocal enabledelayedexpansion

REM ============================================================================
REM File Name   : Build_Installer.bat
REM Version     : 1.0
REM Credit      : Made And Checked By DELTA SYNTH & Gemini AI
REM               Original vLabeler by sdercolin
REM Purpose     : Auto-increment version (+0.2 per build, rollover >= 0.9 to
REM               next major .0.0, starting at 2.0.0), sync gradle.properties
REM               and app title/version display, deep-clean & compile via
REM               Build_Publish.bat, and package an international-standard
REM               Windows Installer inside Installer\vLabeler_v<VERSION>\
REM ============================================================================

set "ROOT_DIR=%~dp0"
if "%ROOT_DIR:~-1%"=="\" set "ROOT_DIR=%ROOT_DIR:~0,-1%"
cd /d "%ROOT_DIR%"

set "NO_PAUSE=0"
set "SKIP_PUBLISH=0"
for %%A in (%*) do (
    if /i "%%~A"=="--no-pause" set "NO_PAUSE=1"
    if /i "%%~A"=="--skip-publish" set "SKIP_PUBLISH=1"
)

REM Prepare timestamped log file (never delete existing logs)
set "LOG_DIR=%ROOT_DIR%\logs"
if not exist "%LOG_DIR%" mkdir "%LOG_DIR%" >nul 2>&1
for /f "usebackq delims=" %%T in (`powershell -NoProfile -Command "Get-Date -Format 'dd-MM-yyyy_HH-mm-ss'"`) do set "TIMESTAMP=%%T"
set "LOG_FILE=%LOG_DIR%\build_installer_%TIMESTAMP%.log"

echo ============================================================================ > "%LOG_FILE%"
echo [INFO] vLabeler Installer Builder started at %TIMESTAMP% >> "%LOG_FILE%"
echo ============================================================================ >> "%LOG_FILE%"

echo.
echo ============================================================================
echo   vLabeler Thai UI - Standard Windows Installer Builder
echo   Auto-Versioning: Start 2.0.0, +0.2 per build, rollover at ^>= 0.9 to +1.0
echo   Log: %LOG_FILE%
echo ============================================================================
echo.

REM ----------------------------------------------------------------------------
REM STEP 1: Calculate & Sync Next Version in gradle.properties
REM ----------------------------------------------------------------------------
echo [STEP 1/4] Resolving and syncing version number...
echo [STEP 1/4] Resolving and syncing version number... >> "%LOG_FILE%"

set "APP_VERSION="
for /f "usebackq delims=" %%V in (`powershell -NoProfile -ExecutionPolicy Bypass -File "%ROOT_DIR%\tools\bump_installer_version.ps1" -RootDir "%ROOT_DIR%"`) do set "APP_VERSION=%%V"
if "%APP_VERSION%"=="" (
    echo [ERROR] Failed to resolve next version number. See %LOG_FILE%
    echo [ERROR] Failed to resolve next version number. >> "%LOG_FILE%"
    goto :fail
)

echo [OK] Active Build Version: v%APP_VERSION% ^(synced to gradle.properties, window title, and About dialog^)
echo [OK] Active Build Version: v%APP_VERSION% >> "%LOG_FILE%"

REM ----------------------------------------------------------------------------
REM STEP 2: Deep Clean & Compile Fresh Publish Artifacts (EXE + DLL + Icon)
REM ----------------------------------------------------------------------------
if "%SKIP_PUBLISH%"=="1" (
    echo [STEP 2/4] Skipping Build_Publish.bat ^(--skip-publish^). Using current Publish\...
    echo [STEP 2/4] Skipping Build_Publish.bat ^(--skip-publish^). >> "%LOG_FILE%"
) else (
    echo [STEP 2/4] Running Build_Publish.bat to clean old files and compile v%APP_VERSION%...
    echo [STEP 2/4] Running Build_Publish.bat --no-pause >> "%LOG_FILE%"

    call "%ROOT_DIR%\Build_Publish.bat" --no-pause
    if errorlevel 1 (
        echo [ERROR] Build_Publish.bat failed. Installer build aborted.
        echo [ERROR] Build_Publish.bat failed. >> "%LOG_FILE%"
        goto :fail
    )
)

REM ----------------------------------------------------------------------------
REM STEP 3: Create Versioned Installer Output Folder & Build Standard Installer
REM ----------------------------------------------------------------------------
set "INSTALLER_DIR=%ROOT_DIR%\Installer\vLabeler_v%APP_VERSION%"
if exist "%INSTALLER_DIR%" (
    echo [CLEAN] Removing existing folder "%INSTALLER_DIR%" >> "%LOG_FILE%"
    rmdir /s /q "%INSTALLER_DIR%" >> "%LOG_FILE%" 2>&1
)
mkdir "%INSTALLER_DIR%" >nul 2>&1

set "SETUP_EXE=%INSTALLER_DIR%\vLabeler_Setup_v%APP_VERSION%.exe"

echo [STEP 3/4] Building standard Windows Installer in "%INSTALLER_DIR%"...
echo [STEP 3/4] Building standard Windows Installer in "%INSTALLER_DIR%"... >> "%LOG_FILE%"

REM Locate NSIS makensis.exe (avoid parentheses inside FOR due to Program Files (x86))
set "MAKENSIS="
if exist "%ProgramFiles(x86)%\NSIS\makensis.exe" set "MAKENSIS=%ProgramFiles(x86)%\NSIS\makensis.exe"
if "%MAKENSIS%"=="" if exist "%ProgramFiles%\NSIS\makensis.exe" set "MAKENSIS=%ProgramFiles%\NSIS\makensis.exe"
if "%MAKENSIS%"=="" (
    for /f "usebackq delims=" %%W in (`where makensis.exe 2^>nul`) do set "MAKENSIS=%%W"
)

if defined MAKENSIS goto :build_nsis
goto :build_msi

:build_nsis
echo [INFO] Using NSIS compiler: !MAKENSIS! >> "%LOG_FILE%"
"!MAKENSIS!" /V3 /DAPP_VERSION="%APP_VERSION%" /DSOURCE_DIR="%ROOT_DIR%\Publish" /DOUTPUT_FILE="%SETUP_EXE%" /DICON_FILE="%ROOT_DIR%\src\jvmMain\resources\icon.ico" /DLICENSE_FILE="%ROOT_DIR%\LICENSE" "%ROOT_DIR%\tools\vLabeler_Installer.nsi" >> "%LOG_FILE%" 2>&1
if errorlevel 1 (
    echo [ERROR] NSIS installer compilation failed. See %LOG_FILE%
    goto :fail
)
set "ARTIFACT_PATH=%SETUP_EXE%"
goto :installer_built

:build_msi
echo [WARN] NSIS not found. Falling back to Compose Desktop MSI packager...
echo [WARN] NSIS not found. Falling back to Compose Desktop MSI packager... >> "%LOG_FILE%"
call "%ROOT_DIR%\tools\resolve_jdk17.bat" >> "%LOG_FILE%" 2>&1
call "%ROOT_DIR%\gradlew.bat" packageMsi --no-daemon >> "%LOG_FILE%" 2>&1
if errorlevel 1 (
    echo [ERROR] Fallback MSI packaging failed. Please install NSIS or WiX Toolset. See %LOG_FILE%
    goto :fail
)
for %%F in ("%ROOT_DIR%\build\compose\binaries\main\msi\*.msi") do (
    copy /y "%%~fF" "%INSTALLER_DIR%\vLabeler_Setup_v%APP_VERSION%.msi" >> "%LOG_FILE%" 2>&1
    set "ARTIFACT_PATH=%INSTALLER_DIR%\vLabeler_Setup_v%APP_VERSION%.msi"
)

:installer_built

if not exist "%ARTIFACT_PATH%" (
    echo [ERROR] Installer artifact was not produced at "%ARTIFACT_PATH%".
    echo [ERROR] Installer artifact was not produced at "%ARTIFACT_PATH%". >> "%LOG_FILE%"
    goto :fail
)

REM ----------------------------------------------------------------------------
REM STEP 4: Generate Checksum, Release Info & Commit Version State
REM ----------------------------------------------------------------------------
echo [STEP 4/4] Generating SHA-256 checksum and committing version state...
echo [STEP 4/4] Generating SHA-256 checksum and committing version state... >> "%LOG_FILE%"

for /f "usebackq delims=" %%H in (`powershell -NoProfile -Command "(Get-FileHash -Path '%ARTIFACT_PATH%' -Algorithm SHA256).Hash"`) do set "INSTALLER_SHA256=%%H"
for %%F in ("%ARTIFACT_PATH%") do set "ARTIFACT_NAME=%%~nxF"

(
    echo %INSTALLER_SHA256%  %ARTIFACT_NAME%
) > "%INSTALLER_DIR%\SHA256SUMS.txt"

(
    echo Application   : vLabeler Thai UI
    echo Version       : v%APP_VERSION%
    echo Window Title  : vLabeler v%APP_VERSION%
    echo Installer File: %ARTIFACT_NAME%
    echo SHA-256       : %INSTALLER_SHA256%
    echo Built At      : %TIMESTAMP%
    echo Standard      : Windows Standard Setup ^(MUI2 / Add-Remove Programs / Uninstaller^)
) > "%INSTALLER_DIR%\RELEASE_INFO.txt"

REM Commit built version only after full installer verification succeeds
powershell -NoProfile -ExecutionPolicy Bypass -File "%ROOT_DIR%\tools\bump_installer_version.ps1" -RootDir "%ROOT_DIR%" -CommitState -BuiltVersion "%APP_VERSION%" >> "%LOG_FILE%" 2>&1
if errorlevel 1 (
    echo [WARN] Failed to update installer_version.state. >> "%LOG_FILE%"
)

echo [INFO] Installer ready: %ARTIFACT_PATH% (SHA-256: %INSTALLER_SHA256%) >> "%LOG_FILE%"
echo.
echo ============================================================================
echo   [SUCCESS] Standard Windows Installer created successfully!
echo   Version   : v%APP_VERSION%
echo   Folder    : %INSTALLER_DIR%
echo   Installer : %ARTIFACT_NAME%
echo   SHA-256   : %INSTALLER_SHA256%
echo ============================================================================
echo.

if "%NO_PAUSE%"=="0" pause
exit /b 0

:fail
echo.
echo ============================================================================
echo   [FAILED] Build_Installer encountered an error. Check log:
echo   %LOG_FILE%
echo ============================================================================
echo.
if "%NO_PAUSE%"=="0" pause
exit /b 1
