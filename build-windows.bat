@echo off
setlocal
cd /d "%~dp0"
if not exist "%JAVA_HOME%\bin\jpackage.exe" (
  echo Set JAVA_HOME to a full Windows JDK 25 with jlink and jpackage.
  exit /b 1
)
if not exist "%JAVA_HOME%\bin\jlink.exe" exit /b 1
findstr /r /b "JAVA_VERSION=.25" "%JAVA_HOME%\release" >nul || (
  echo A full JDK 25 is required for the production runtime.
  exit /b 1
)
set "BUILD=target\windows-%RANDOM%-%RANDOM%"
mkdir "%BUILD%\input" || exit /b 1
call mvnw.cmd -B verify org.apache.maven.plugins:maven-dependency-plugin:3.7.0:copy-dependencies -DincludeScope=runtime "-DoutputDirectory=%BUILD%\input" || exit /b 1
copy /y target\project-manager-1.0.0.jar "%BUILD%\input\" || exit /b 1
"%JAVA_HOME%\bin\jlink.exe" --add-modules java.se,jdk.unsupported,jdk.crypto.ec,jdk.charsets,jdk.localedata,jdk.zipfs,jdk.accessibility,jdk.xml.dom --strip-debug --no-header-files --no-man-pages --output "%BUILD%\runtime" || exit /b 1
"%JAVA_HOME%\bin\jpackage.exe" --type app-image --name ProjectManager --app-version 1.0.0 --icon "src\main\resources\icons\project.ico" --input "%BUILD%\input" --dest "%BUILD%" --main-jar project-manager-1.0.0.jar --main-class com.constructionmanager.Main --runtime-image "%BUILD%\runtime" --java-options "--enable-native-access=ALL-UNNAMED" || exit /b 1
echo Portable application in %BUILD%\ProjectManager
if /I not "%~1"=="installer" exit /b 0
"%JAVA_HOME%\bin\jpackage.exe" --type exe --name ProjectManager --app-version 1.0.0 --app-image "%BUILD%\ProjectManager" --dest "%BUILD%" --win-menu --win-shortcut --win-shortcut-prompt --win-dir-chooser --win-upgrade-uuid 36d3fde6-203a-4449-859c-6f325b247b04 || exit /b 1
echo Installer in %BUILD%
