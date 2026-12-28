@echo off
setlocal enabledelayedexpansion

REM ============================================================================
REM File Name   : Run to launch vLabeler.bat
REM Version     : 1.1
REM Credit      : Made And Checked By DELTA SYNTH & Gemini AI
REM               Original vLabeler by sdercolin
REM Purpose     : Launch vLabeler from Publish or local app directory with logs
REM ============================================================================

set "APP_DIR=%~dp0"
set "LOG_DIR=%APP_DIR%logs"
if not exist "%LOG_DIR%" mkdir "%LOG_DIR%" >nul 2>&1
set "LOG_FILE=%LOG_DIR%\launcher.log"

echo [%date% %time%] [INFO] Starting vLabeler launcher... >> "%LOG_FILE%"

REM 1. Prefer compiled native executable in Publish directory
if exist "%APP_DIR%Publish\vLabeler.exe" (
    echo [%date% %time%] [INFO] Launching "%APP_DIR%Publish\vLabeler.exe" >> "%LOG_FILE%"
    start "" /high "%APP_DIR%Publish\vLabeler.exe" %*
    if errorlevel 1 (
        echo [%date% %time%] [ERR] Failed to start Publish\vLabeler.exe (exit=%errorlevel%). >> "%LOG_FILE%"
        exit /b %errorlevel%
    )
    exit /b 0
)

REM 2. Fallback to native executable in current directory
if exist "%APP_DIR%vLabeler.exe" (
    echo [%date% %time%] [INFO] Launching "%APP_DIR%vLabeler.exe" >> "%LOG_FILE%"
    start "" /high "%APP_DIR%vLabeler.exe" %*
    if errorlevel 1 (
        echo [%date% %time%] [ERR] Failed to start vLabeler.exe (exit=%errorlevel%). >> "%LOG_FILE%"
        exit /b %errorlevel%
    )
    exit /b 0
)

REM 3. Fallback to JVM JAR inside app\ (dynamic version discovery)
set "JAVA_CMD=javaw"
if exist "%APP_DIR%runtime\bin\javaw.exe" (
    set "JAVA_CMD=%APP_DIR%runtime\bin\javaw.exe"
) else if exist "%APP_DIR%Publish\runtime\bin\javaw.exe" (
    set "JAVA_CMD=%APP_DIR%Publish\runtime\bin\javaw.exe"
)

set "JAR_PATH="
for %%F in ("%APP_DIR%app\vlabeler-jvm-*.jar" "%APP_DIR%Publish\app\vlabeler-jvm-*.jar") do (
    if exist "%%~fF" (
        set "JAR_PATH=%%~fF"
        goto :launch_jar
    )
)

echo [%date% %time%] [ERR] vLabeler executable or JAR not found. Please run Build_Publish.bat first. >> "%LOG_FILE%"
echo [ERROR] vLabeler executable not found. Please run Build_Publish.bat first.
pause
exit /b 1

:launch_jar
echo [%date% %time%] [INFO] Launching JAR "%JAR_PATH%" with "%JAVA_CMD%" >> "%LOG_FILE%"
start "" /high "%JAVA_CMD%" -Xms512M -Xmx2G -XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:+UseStringDeduplication -Dfile.encoding=UTF-8 -jar "%JAR_PATH%" %*
if errorlevel 1 (
    echo [%date% %time%] [ERR] Failed to launch JAR (exit=%errorlevel%). >> "%LOG_FILE%"
    exit /b %errorlevel%
)
exit /b 0
