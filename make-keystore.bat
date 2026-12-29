@echo off
chcp 65001 >nul
setlocal EnableExtensions

cd /d "%~dp0"
set "PROJ=%CD%"
set "KS=%PROJ%\release.keystore"
set "PROPS=%PROJ%\keystore.properties"
set "TOOLS=C:\hachihi-build"

if exist "%KS%" (
    echo [LUU Y] Da ton tai file release.keystore. Khong ghi de de tranh mat khoa!
    pause
    exit /b 0
)

if exist "%TOOLS%\jdk\bin\keytool.exe" set "KEYTOOL=%TOOLS%\jdk\bin\keytool.exe"
if not defined KEYTOOL if exist "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" set "KEYTOOL=C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe"
if not defined KEYTOOL set "KEYTOOL=keytool"

echo ========================================================
echo   Tao khoa phat hanh (release.keystore) - HACHIHI Cast
echo ========================================================
echo Hay luu tru can than file release.keystore va mat khau!
echo.
set "ALIAS=hachihi_release"
set /p "ALIAS=Ten alias [mac dinh: hachihi_release]: "
set /p "PASS=Nhap mat khau keystore (toi thieu 6 ky tu): "
if "%PASS%"=="" (
    echo [LOI] Mat khau khong duoc de trong.
    pause
    exit /b 1
)

"%KEYTOOL%" -genkeypair -v -keystore "%KS%" -alias "%ALIAS%" -keyalg RSA -keysize 2048 -validity 10000 -storepass "%PASS%" -keypass "%PASS%" -dname "CN=HACHIHI Cast,O=HACHIHI,C=VN"
if errorlevel 1 (
    echo [LOI] Khong tao duoc keystore. Kiem tra JDK/keytool.
    pause
    exit /b 1
)

(
    echo storeFile=release.keystore
    echo storePassword=%PASS%
    echo keyAlias=%ALIAS%
    echo keyPassword=%PASS%
)>"%PROPS%"

echo.
echo [THANH CONG] Da tao:
echo   - %KS%
echo   - %PROPS%
echo KHONG gui/commit 2 file nay len GitHub!
pause
exit /b 0
