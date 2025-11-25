@echo off
setlocal enabledelayedexpansion

echo ==========================================
echo   Compiling GMSControl APK
echo ==========================================
echo.

REM Set environment variables
set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr"
set "ANDROID_HOME=C:\Users\10699\AppData\Local\Android\Sdk"
set "PATH=%JAVA_HOME%\bin;%ANDROID_HOME%\platform-tools;%ANDROID_HOME%\build-tools\35.0.0;%PATH%"

echo JAVA_HOME: %JAVA_HOME%
echo ANDROID_HOME: %ANDROID_HOME%
echo.

REM Find build-tools
for /f "delims=" %%i in ('dir /b /ad /o-n "%ANDROID_HOME%\build-tools" 2^>nul') do (
    set "BUILD_TOOLS_VERSION=%%i"
    goto :found_build_tools
)

:found_build_tools
if "%BUILD_TOOLS_VERSION%"=="" (
    echo [ERROR] build-tools not found
    pause
    exit /b 1
)

set "BUILD_TOOLS=%ANDROID_HOME%\build-tools\%BUILD_TOOLS_VERSION%"
set "PLATFORM=%ANDROID_HOME%\platforms\android-34"

if not exist "%PLATFORM%\android.jar" (
    echo [ERROR] Android 34 platform not found
    echo Checking for Android 35...
    set "PLATFORM=%ANDROID_HOME%\platforms\android-35"
    if not exist "!PLATFORM!\android.jar" (
        echo [ERROR] No Android platform found
        pause
        exit /b 1
    )
    echo [INFO] Using Android 35 platform
)

echo [INFO] Android SDK: %ANDROID_HOME%
echo [INFO] Build Tools: %BUILD_TOOLS_VERSION%
echo [INFO] Platform: %PLATFORM%
echo.

REM Create build directory
set "BUILD_DIR=build_temp"
if exist "%BUILD_DIR%" rmdir /s /q "%BUILD_DIR%"
mkdir "%BUILD_DIR%"
mkdir "%BUILD_DIR%\gen"
mkdir "%BUILD_DIR%\obj"
mkdir "%BUILD_DIR%\compiled"

echo [STEP 1/6] Generating R.java...
"%BUILD_TOOLS%\aapt" package -f -m ^
    -J "%BUILD_DIR%\gen" ^
    -M AndroidManifest.xml ^
    -S res ^
    -I "%PLATFORM%\android.jar"

if %errorlevel% neq 0 (
    echo [ERROR] Failed to generate R.java
    pause
    exit /b 1
)
echo [OK] R.java generated

echo.
echo [STEP 2/6] Compiling Java sources...
dir /s /b src\*.java > "%BUILD_DIR%\sources.txt"
dir /s /b "%BUILD_DIR%\gen\*.java" >> "%BUILD_DIR%\sources.txt"

"%JAVA_HOME%\bin\javac" ^
    -encoding UTF-8 ^
    -source 1.8 ^
    -target 1.8 ^
    -d "%BUILD_DIR%\obj" ^
    -classpath "%PLATFORM%\android.jar" ^
    -sourcepath src ^
    @"%BUILD_DIR%\sources.txt"

if %errorlevel% neq 0 (
    echo [ERROR] Java compilation failed
    pause
    exit /b 1
)
echo [OK] Java compiled

echo.
echo [STEP 3/6] Converting to DEX...
dir /s /b "%BUILD_DIR%\obj\*.class" > "%BUILD_DIR%\classes.txt"

REM Use PowerShell to read file list and call d8
powershell -Command "$files = Get-Content '%BUILD_DIR%\classes.txt'; & '%BUILD_TOOLS%\d8' --lib '%PLATFORM%\android.jar' --output '%BUILD_DIR%\compiled' $files"

if %errorlevel% neq 0 (
    echo [ERROR] DEX conversion failed
    pause
    exit /b 1
)
echo [OK] DEX created

echo.
echo [STEP 4/6] Packaging resources...
"%BUILD_TOOLS%\aapt" package -f ^
    -M AndroidManifest.xml ^
    -S res ^
    -I "%PLATFORM%\android.jar" ^
    -F "%BUILD_DIR%\resources.apk"

if %errorlevel% neq 0 (
    echo [ERROR] Resource packaging failed
    pause
    exit /b 1
)
echo [OK] Resources packaged

echo.
echo [STEP 5/6] Adding DEX to APK...
cd "%BUILD_DIR%\compiled"
"%BUILD_TOOLS%\aapt" add "..\resources.apk" classes.dex
cd ..\..

if %errorlevel% neq 0 (
    echo [ERROR] Failed to add DEX
    pause
    exit /b 1
)
echo [OK] DEX added

echo.
echo [STEP 6/6] Creating final APK...
copy "%BUILD_DIR%\resources.apk" "GMSControl_unsigned.apk" >nul

if %errorlevel% neq 0 (
    echo [ERROR] Failed to create APK
    pause
    exit /b 1
)

echo.
echo ==========================================
echo   SUCCESS!
echo ==========================================
echo.
echo APK created: GMSControl_unsigned.apk
echo Size: 
dir /b GMSControl_unsigned.apk | find "GMSControl"
for %%A in (GMSControl_unsigned.apk) do echo %%~zA bytes
echo.
echo Next steps:
echo 1. Sign the APK
echo 2. Install on device
echo 3. Grant root permission
echo.
pause
