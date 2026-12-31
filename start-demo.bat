@echo off
chcp 65001 >nul
title 高校双向组队平台 - 一键演示启动
cd /d "%~dp0"

echo ==========================================================
echo   高校双向组队与项目过程管理平台
echo   后端: http://localhost:8080   前端: http://localhost:5173
echo ==========================================================

REM ---------- 1. 检查 MySQL ----------
echo [1/4] 检查 MySQL 服务...
sc query MySQL80 | find "RUNNING" >nul && (echo      MySQL80 已在运行) || (
  echo      正在启动 MySQL80...
  net start MySQL80 >nul 2>&1
  timeout /t 5 >nul
)

REM ---------- 2. 启动后端 ----------
echo [2/4] 启动后端 (端口 8080)...
start "team-platform-backend" cmd /k ""%~dp0backend\start-server.bat""

REM ---------- 3. 等待后端就绪 ----------
echo [3/4] 等待后端就绪...
set /a tries=0
:wait
timeout /t 3 >nul
set /a tries+=1
curl -s -o nul http://localhost:8080/api/v1/health && goto frontend_start
if %tries% lss 40 goto wait
echo      后端启动超时,请查看 backend\server.log

:frontend_start
REM ---------- 4. 启动前端 ----------
echo [4/4] 启动前端开发服务器 (端口 5173)...
cd /d "%~dp0frontend"
start "team-platform-frontend" cmd /k "npm run dev"

echo.
echo ==========================================================
echo   启动完成!
echo   演示地址: http://localhost:5173   (推荐,支持热更新)
echo   一体化地址: http://localhost:8080
echo   演示账号: student001/student123  teacher01/teacher123  admin/admin123
echo   关闭对应命令行窗口即可停止服务
echo ==========================================================
pause
