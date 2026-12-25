@echo off
setlocal
cd /d "%~dp0"
if not exist gradlew.bat (
  echo Gradle wrapper missing.
  exit /b 1
)
echo Requires JDK 17+ and Android SDK platform/build-tools 36.
call gradlew.bat :app:assembleDebug --no-daemon
if errorlevel 1 (
  echo Build failed. Check Android SDK, JAVA_HOME and internet dependency access.
  pause
  exit /b 1
)
echo APK: app\build\outputs\apk\debug\app-debug.apk
pause
