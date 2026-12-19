@echo off
setlocal
cd /d "%~dp0"
if exist "C:\Program Files\Android\Android Studio\jbr\bin\java.exe" if not defined JAVA_HOME set "JAVA_HOME=C:\Program Files\Android\Android Studio\jbr"
set "JAVA=java"
if defined JAVA_HOME set "JAVA=%JAVA_HOME%\bin\java.exe"
if not exist "lwjgl3\build\libs\AxesOfEvil.jar" (
  echo Building Axes of Evil, first time only...
  call gradlew.bat lwjgl3:dist || goto fail
)
"%JAVA%" -jar "lwjgl3\build\libs\AxesOfEvil.jar" %*
if errorlevel 1 goto fail
exit /b 0
:fail
echo.
echo Something went wrong. Scroll up for the error.
pause
