@echo off
setlocal
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0Find-HACHIHI-Cast.ps1"
if errorlevel 1 (
  echo.
  echo If the script is blocked, open the URL shown on the phone manually.
  pause
)
