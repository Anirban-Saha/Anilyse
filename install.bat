@echo off
setlocal enabledelayedexpansion

echo.
echo   ANILYSE INSTALLER
echo   -----------------
echo.

REM Check Java
java -version >nul 2>&1
if errorlevel 1 (
    echo   ERROR: Java not found.
    echo   Install Java 21+ from https://adoptium.net
    exit /b 1
)
echo   OK: Java found

REM Check Maven
mvn -version >nul 2>&1
if errorlevel 1 (
    echo   ERROR: Maven not found.
    echo   Install from https://maven.apache.org/download.cgi
    echo   or: winget install Apache.Maven
    exit /b 1
)
echo   OK: Maven found

REM Build
echo.
echo   Building...
call mvn package -q
if errorlevel 1 (
    echo   ERROR: Build failed. Run: mvn package
    exit /b 1
)
echo   OK: Built target\anilyse-1.0.0.jar

REM Install
set INSTALL_DIR=%USERPROFILE%\.anilyse
if not exist "%INSTALL_DIR%" mkdir "%INSTALL_DIR%"
copy /Y target\anilyse-1.0.0.jar "%INSTALL_DIR%\anilyse.jar" >nul

REM Create wrapper .bat
set WRAPPER=%USERPROFILE%\AppData\Local\Microsoft\WindowsApps\anilyse.bat
echo @echo off > "%WRAPPER%"
echo java -jar "%INSTALL_DIR%\anilyse.jar" %%* >> "%WRAPPER%"

echo   OK: Installed to %WRAPPER%
echo.
echo   Done! Try: anilyse --help
echo.
