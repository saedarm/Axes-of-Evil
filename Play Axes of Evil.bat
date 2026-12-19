@echo off
setlocal
cd /d "%~dp0"
if exist "C:\Program Files\Android\Android Studio\jbr\bin\java.exe" if not defined JAVA_HOME set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr"
set "JAVA=java"
if defined JAVA_HOME set "JAVA=%JAVA_HOME%\bin\java.exe"
echo Checking for changes...
call gradlew.bat -q lwjgl3:dist
if errorlevel 1 (
  if not exist "lwjgl3\build\libs\AxesOfEvil.jar" goto fail
  echo The build failed, so this is the last version that worked.
  pause
)
"%JAVA%" -jar "lwjgl3\build\libs\AxesOfEvil.jar" %*
if errorlevel 1 goto fail
exit /b 0
:fail
echo.
echo Something went wrong. Scroll up for the error.
pause
