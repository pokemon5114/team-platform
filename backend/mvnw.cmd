@echo off
setlocal
set "MAVEN_VERSION=3.9.9"
set "BASE_DIR=%~dp0"
set "MAVEN_HOME=%BASE_DIR%.mvn\apache-maven-%MAVEN_VERSION%"

if exist "%MAVEN_HOME%\bin\mvn.cmd" goto run

echo [mvnw] Downloading Apache Maven %MAVEN_VERSION% ...
if not exist "%BASE_DIR%.mvn" mkdir "%BASE_DIR%.mvn"
curl -fsSL -o "%TEMP%\apache-maven-bin.zip" "https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/%MAVEN_VERSION%/apache-maven-%MAVEN_VERSION%-bin.zip"
if errorlevel 1 (echo [mvnw] Download failed. Check network or install Maven manually. & exit /b 1)
tar -xf "%TEMP%\apache-maven-bin.zip" -C "%BASE_DIR%.mvn"
if errorlevel 1 (echo [mvnw] Extract failed. & exit /b 1)
del "%TEMP%\apache-maven-bin.zip"

:run
call "%MAVEN_HOME%\bin\mvn.cmd" %*
endlocal
