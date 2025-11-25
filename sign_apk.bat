@echo off
setlocal enabledelayedexpansion

echo ==========================================
echo   Signing APK with Debug Key
echo ==========================================
echo.

set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr"
set "BUILD_TOOLS=C:\Users\10699\AppData\Local\Android\Sdk\build-tools\36.1.0"
set "PATH=%JAVA_HOME%\bin;%BUILD_TOOLS%;%PATH%"

REM Check if unsigned APK exists
if not exist "GMSControl_unsigned.apk" (
    echo [ERROR] GMSControl_unsigned.apk not found
    echo Please compile first: compile_english.bat
    pause
    exit /b 1
)

echo [INFO] Using debug keystore for signing
echo.

REM Use apksigner from build-tools
echo [STEP 1/2] Signing APK...
"%BUILD_TOOLS%\apksigner" sign ^
    --ks "%USERPROFILE%\.android\debug.keystore" ^
    --ks-key-alias androiddebugkey ^
    --ks-pass pass:android ^
    --key-pass pass:android ^
    --out GMSControl_signed.apk ^
    GMSControl_unsigned.apk

if %errorlevel% neq 0 (
    echo [ERROR] Signing failed
    echo.
    echo The debug keystore might not exist.
    echo Creating debug keystore...
    
    "%JAVA_HOME%\bin\keytool" -genkey -v ^
        -keystore "%USERPROFILE%\.android\debug.keystore" ^
        -storepass android ^
        -alias androiddebugkey ^
        -keypass android ^
        -keyalg RSA ^
        -keysize 2048 ^
        -validity 10000 ^
        -dname "CN=Android Debug,O=Android,C=US"
    
    if !errorlevel! neq 0 (
        echo [ERROR] Failed to create keystore
        pause
        exit /b 1
    )
    
    echo [INFO] Keystore created, retrying signature...
    "%BUILD_TOOLS%\apksigner" sign ^
        --ks "%USERPROFILE%\.android\debug.keystore" ^
        --ks-key-alias androiddebugkey ^
        --ks-pass pass:android ^
        --key-pass pass:android ^
        --out GMSControl_signed.apk ^
        GMSControl_unsigned.apk
    
    if !errorlevel! neq 0 (
        echo [ERROR] Signing still failed
        pause
        exit /b 1
    )
)
echo [OK] APK signed

echo.
echo [STEP 2/2] Verifying signature...
"%BUILD_TOOLS%\apksigner" verify GMSControl_signed.apk

if %errorlevel% neq 0 (
    echo [ERROR] Signature verification failed
    pause
    exit /b 1
)
echo [OK] Signature verified

echo.
echo ==========================================
echo   SUCCESS!
echo ==========================================
echo.
echo Signed APK: GMSControl_signed.apk
for %%A in (GMSControl_signed.apk) do echo Size: %%~zA bytes
echo.
echo Ready to install!
echo.
echo Installation methods:
echo 1. Copy to device and install manually
echo 2. Use ADB: adb install GMSControl_signed.apk
echo 3. Upload to file sharing service
echo.
pause
