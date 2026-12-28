@echo off
REM ============================================================================
REM File Name   : tools\resolve_jdk17.bat
REM Version     : 1.0
REM Credit      : Made And Checked By DELTA SYNTH & Gemini AI
REM Purpose     : Locate JDK 17 (required by Gradle 7.3.3) or download portable
REM               Eclipse Temurin JDK 17 into tools\jdk-17 automatically.
REM ============================================================================

set "RESOLVE_ROOT=%~dp0.."
set "FOUND_JDK17="

REM 1. Check explicit JDK17_HOME
if defined JDK17_HOME (
    if exist "%JDK17_HOME%\bin\javac.exe" (
        set "FOUND_JDK17=%JDK17_HOME%"
        goto :jdk17_ready
    )
)

REM 2. Check current JAVA_HOME if it is JDK 17
if defined JAVA_HOME (
    if exist "%JAVA_HOME%\release" (
        findstr /c:"JAVA_VERSION=\"17." "%JAVA_HOME%\release" >nul 2>&1
        if not errorlevel 1 (
            if exist "%JAVA_HOME%\bin\javac.exe" (
                set "FOUND_JDK17=%JAVA_HOME%"
                goto :jdk17_ready
            )
        )
    )
)

REM 3. Check local portable tools\jdk-17
for /d %%D in ("%RESOLVE_ROOT%\tools\jdk-17" "%RESOLVE_ROOT%\tools\jdk-17\*") do (
    if exist "%%~fD\bin\javac.exe" (
        set "FOUND_JDK17=%%~fD"
        goto :jdk17_ready
    )
)

REM 4. Check standard Windows JDK installation directories
for %%B in (
    "C:\Program Files\Eclipse Adoptium"
    "C:\Program Files\Java"
    "C:\Program Files\Microsoft"
    "C:\Program Files\Amazon Corretto"
    "C:\Program Files\Zulu"
    "C:\Program Files\BellSoft"
    "%USERPROFILE%\.jdks"
) do (
    if exist "%%~B" (
        for /d %%D in ("%%~B\*17*") do (
            if exist "%%~fD\bin\javac.exe" (
                set "FOUND_JDK17=%%~fD"
                goto :jdk17_ready
            )
        )
    )
)

REM 5. Auto-provision portable Eclipse Temurin JDK 17 into tools\jdk-17
echo [INFO] JDK 17 not found on system. Downloading portable Eclipse Temurin JDK 17...
set "JDK_TARGET=%RESOLVE_ROOT%\tools\jdk-17"
set "JDK_ZIP=%RESOLVE_ROOT%\tools\temurin17_tmp.zip"
if not exist "%JDK_TARGET%" mkdir "%JDK_TARGET%" >nul 2>&1

curl.exe -L -sS -o "%JDK_ZIP%" "https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse?project=jdk"
if errorlevel 1 (
    echo [ERROR] Failed to download portable JDK 17. Please install JDK 17 or set JDK17_HOME.
    exit /b 1
)

powershell -NoProfile -ExecutionPolicy Bypass -Command "Expand-Archive -Path '%JDK_ZIP%' -DestinationPath '%JDK_TARGET%' -Force"
if errorlevel 1 (
    echo [ERROR] Failed to extract portable JDK 17 archive.
    if exist "%JDK_ZIP%" del /f /q "%JDK_ZIP%" >nul 2>&1
    exit /b 1
)
if exist "%JDK_ZIP%" del /f /q "%JDK_ZIP%" >nul 2>&1

for /d %%D in ("%JDK_TARGET%\*") do (
    if exist "%%~fD\bin\javac.exe" (
        set "FOUND_JDK17=%%~fD"
        goto :jdk17_ready
    )
)

echo [ERROR] Portable JDK 17 extraction completed but javac.exe was not found.
exit /b 1

:jdk17_ready
set "JAVA_HOME=%FOUND_JDK17%"
set "PATH=%JAVA_HOME%\bin;%PATH%"
echo [INFO] Using JDK 17 at: %JAVA_HOME%
exit /b 0
