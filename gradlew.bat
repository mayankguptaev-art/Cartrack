@echo off
setlocal
set DIST=%USERPROFILE%\.gradle\cartrack\gradle-8.9
set GRADLE=%DIST%\gradle-8.9\bin\gradle.bat
if not exist "%GRADLE%" (
  if not exist "%DIST%" mkdir "%DIST%"
  echo Downloading Gradle 8.9. Internet connection is required for the first run.
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ProgressPreference='SilentlyContinue'; Invoke-WebRequest 'https://services.gradle.org/distributions/gradle-8.9-bin.zip' -OutFile '%DIST%\gradle.zip'; Expand-Archive -Force '%DIST%\gradle.zip' '%DIST%'"
  if errorlevel 1 exit /b 1
)
call "%GRADLE%" %*
endlocal
