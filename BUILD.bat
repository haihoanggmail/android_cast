@echo off
chcp 65001 >nul
setlocal EnableExtensions EnableDelayedExpansion

cd /d "%~dp0"
set "PROJ=%CD%"
set "TOOLS=C:\hachihi-build"
set "MODE=%~1"

echo ========================================================
echo   HACHIHI Cast - Build APK / AAB
echo ========================================================
echo.

if not exist "%PROJ%\gradlew.bat" (
    echo [LOI] Khong tim thay gradlew.bat trong thu muc du an.
    goto :end_fail
)

if /i "%MODE%"=="debug" goto :pick_done
if /i "%MODE%"=="release" goto :pick_done
if /i "%MODE%"=="aab" goto :pick_done

echo Chon loai file muon build:
echo   [1] APK Debug  (HachihiCast.apk - cai thu ngay, khong can khoa release)
echo   [2] APK Release (release\app-release.apk - can keystore.properties)
echo   [3] AAB + APK Release (dang Google Play - can keystore.properties)
echo   [4] Tu dong tai JDK 21 + Android SDK + Build (dung build.ps1)
echo.
set "CHOICE=1"
set /p "CHOICE=Nhap lua chon [1-4, mac dinh 1]: "
if "%CHOICE%"=="2" set "MODE=release"
if "%CHOICE%"=="3" set "MODE=aab"
if "%CHOICE%"=="4" goto :run_ps1
if not defined MODE set "MODE=debug"

:pick_done
if /i "%MODE%"=="release" (
    if not exist "%PROJ%\keystore.properties" (
        echo.
        echo [LOI] Chua co file keystore.properties de ky ban Release.
        echo Hay chay make-keystore.bat truoc de tao khoa phat hanh.
        goto :end_fail
    )
    goto :run_ps1
)
if /i "%MODE%"=="aab" (
    if not exist "%PROJ%\keystore.properties" (
        echo.
        echo [LOI] Chua co file keystore.properties de ky ban Release.
        echo Hay chay make-keystore.bat truoc de tao khoa phat hanh.
        goto :end_fail
    )
    goto :run_ps1
)

rem --- Tu dong tim JDK 17+ / JDK 21 ---
if exist "%TOOLS%\jdk\bin\javac.exe" set "JAVA_HOME=%TOOLS%\jdk"
if not defined JAVA_HOME (
    if exist "C:\Program Files\Android\Android Studio\jbr\bin\javac.exe" (
        set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr"
    )
)
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"

where javac >nul 2>nul
if errorlevel 1 (
    echo [THONG BAO] Chua tim thay JDK. Chuyen sang build.ps1 de tu dong tai JDK 21 + SDK...
    goto :run_ps1
)

rem --- Tu dong tim Android SDK ---
if exist "%TOOLS%\android-sdk\platforms\android-36" set "ANDROID_HOME=%TOOLS%\android-sdk"
if not defined ANDROID_HOME if defined ANDROID_SDK_ROOT set "ANDROID_HOME=%ANDROID_SDK_ROOT%"
if not defined ANDROID_HOME if exist "%LOCALAPPDATA%\Android\Sdk" set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"

if not defined ANDROID_HOME (
    echo [THONG BAO] Chua tim thay Android SDK. Chuyen sang build.ps1 de tu dong tai SDK...
    goto :run_ps1
)
set "ANDROID_SDK_ROOT=%ANDROID_HOME%"

if not exist "%PROJ%\local.properties" (
    set "SDK_ESC=%ANDROID_HOME:\=/%"
    echo sdk.dir=!SDK_ESC!>"%PROJ%\local.properties"
)

if not exist "%PROJ%\debug.keystore" (
    echo [THONG BAO] Chua co debug.keystore, dang tao khoa debug moi...
    keytool -genkeypair -keystore "%PROJ%\debug.keystore" -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >nul
    if errorlevel 1 goto :build_error
)

:build_debug_apk
echo.
echo ^>^> Dang dich APK Debug...
call "%PROJ%\gradlew.bat" :app:assembleDebug --stacktrace --no-daemon
if errorlevel 1 goto :build_error

set "FOUND_APK="
for %%F in ("%PROJ%\app\build\outputs\apk\debug\*.apk") do set "FOUND_APK=%%~fF"
if not defined FOUND_APK (
    echo [LOI] Build xong nhung khong tim thay file .apk trong app\build\outputs\apk\debug\
    goto :end_fail
)
copy /y "%FOUND_APK%" "%PROJ%\HachihiCast.apk" >nul
echo.
echo [THANH CONG] Da tao file APK:
echo   %PROJ%\HachihiCast.apk
start "" explorer.exe /select,"%PROJ%\HachihiCast.apk"
goto :end_ok

:run_ps1
if /i "%MODE%"=="release" (
    powershell -NoProfile -ExecutionPolicy Bypass -File "%PROJ%\build.ps1" -Release -ApkOnly
) else if /i "%MODE%"=="aab" (
    powershell -NoProfile -ExecutionPolicy Bypass -File "%PROJ%\build.ps1" -Release
) else (
    powershell -NoProfile -ExecutionPolicy Bypass -File "%PROJ%\build.ps1"
)
if errorlevel 1 goto :end_fail
goto :end_ok

:build_error
echo.
echo [THAT BAI] Qua trinh dich bi loi. Xem thong bao loi phia tren.
echo Goi y:
echo   - Kiem tra ket noi Internet (lan dau can tai thu vien Gradle).
echo   - Hoac chay lai BUILD.bat va chon [4] de tu dong cai JDK 21 + Android SDK.
goto :end_fail

:end_fail
echo.
pause
exit /b 1

:end_ok
echo.
pause
exit /b 0
