@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

REM 使用本机 JDK 17(免安装版)。如已安装 Temurin 17,可用 set JAVA_HOME=... 覆盖
if not defined JAVA_HOME set "JAVA_HOME=C:\Users\Y\jdk17\jdk-17.0.21.1+2"
set "PATH=%JAVA_HOME%\bin;%PATH%"

echo [启动] 后端服务 http://localhost:8080  (MySQL 默认 root/123456)
java -jar team-platform.jar --logging.file.name="%~dp0server.log"
endlocal
