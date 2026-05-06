@echo off
REM ============================================================================
REM  PrivacyGuard — Setup Script (Windows)
REM  Downloads OpenCV 4.9.0 Java bindings and builds the project.
REM ============================================================================
setlocal EnableDelayedExpansion

set SCRIPT_DIR=%~dp0
set PROJECT_DIR=%SCRIPT_DIR%..
set LIB_DIR=%PROJECT_DIR%\lib
set NATIVE_DIR=%LIB_DIR%\native
set OPENCV_VERSION=4.9.0
set OPENCV_VER_FLAT=490

echo === PrivacyGuard Setup (Windows) ===
echo OpenCV version : %OPENCV_VERSION%
echo Project dir    : %PROJECT_DIR%
echo.

REM ── Create directories ─────────────────────────────────────────────────────
if not exist "%LIB_DIR%"    mkdir "%LIB_DIR%"
if not exist "%NATIVE_DIR%" mkdir "%NATIVE_DIR%"

REM ── Check for Java ────────────────────────────────────────────────────────
java -version >nul 2>&1
if errorlevel 1 (
    echo ERROR: Java not found. Install JDK 17+ and add it to PATH.
    exit /b 1
)

REM ── Check for Maven ───────────────────────────────────────────────────────
mvn -version >nul 2>&1
if errorlevel 1 (
    echo ERROR: Maven not found. Install Maven 3.8+ and add it to PATH.
    exit /b 1
)

REM ── Manual instructions ───────────────────────────────────────────────────
echo.
echo Automatic download of OpenCV for Windows requires the binaries to be
echo placed manually. Please follow these steps:
echo.
echo 1. Download OpenCV %OPENCV_VERSION% for Windows:
echo    https://sourceforge.net/projects/opencvlibrary/files/%OPENCV_VERSION%/
echo    (Download opencv-%OPENCV_VER_FLAT%-windows.exe)
echo.
echo 2. Run the self-extracting archive to, e.g., C:\opencv
echo.
echo 3. Copy these two files:
echo    FROM: C:\opencv\build\java\x64\opencv_java%OPENCV_VER_FLAT%.dll
echo      TO: %NATIVE_DIR%\opencv_java%OPENCV_VER_FLAT%.dll
echo.
echo    FROM: C:\opencv\build\bin\opencv-%OPENCV_VER_FLAT%.jar
echo      TO: %LIB_DIR%\opencv.jar
echo.
echo 4. Copy Haar cascade:
echo    FROM: C:\opencv\build\etc\haarcascades\haarcascade_frontalface_default.xml
echo      TO: %PROJECT_DIR%\src\main\resources\haarcascades\haarcascade_frontalface_default.xml
echo.
echo Press any key once you have placed the files, or Ctrl+C to abort…
pause >nul

REM ── Verify files exist ────────────────────────────────────────────────────
if not exist "%LIB_DIR%\opencv.jar" (
    echo ERROR: %LIB_DIR%\opencv.jar not found. Please follow the instructions above.
    exit /b 1
)
if not exist "%NATIVE_DIR%\opencv_java%OPENCV_VER_FLAT%.dll" (
    echo ERROR: Native DLL not found in %NATIVE_DIR%\
    exit /b 1
)

echo.
echo Building with Maven…
cd /d "%PROJECT_DIR%"
call mvn clean package -q

echo.
echo ===================================================================
echo   Build complete!
echo.
echo   Run with:
echo   java -Djava.library.path="%NATIVE_DIR%" ^
echo        -jar target\PrivacyGuard.jar
echo ===================================================================
endlocal
