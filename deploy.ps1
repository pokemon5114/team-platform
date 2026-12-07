# 一键构建并部署:前端构建 -> 复制静态资源 -> 停旧服务 -> 打包后端 -> 启动
# 用法: powershell -ExecutionPolicy Bypass -File .\deploy.ps1
$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$frontend = Join-Path $root 'frontend'
$backend = Join-Path $root 'backend'
$staticDir = Join-Path $backend 'src\main\resources\static'
$jarName = 'team-platform.jar'
$targetJar = Join-Path $backend 'target\team-platform-0.1.0.jar'

function Invoke-Step {
    param([string]$Title, [scriptblock]$Action)
    Write-Host "==> $Title" -ForegroundColor Cyan
    & $Action
    if ($LASTEXITCODE -ne 0) {
        throw "$Title 失败 (exit code $LASTEXITCODE)"
    }
}

# 1. 前端构建
Push-Location $frontend
try {
    Invoke-Step '构建前端' { npm.cmd run build }
}
finally {
    Pop-Location
}

# 2. 复制前端产物到后端静态目录
Write-Host '==> 复制前端静态资源' -ForegroundColor Cyan
if (Test-Path $staticDir) {
    Get-ChildItem $staticDir -Force | Remove-Item -Recurse -Force
}
else {
    New-Item -ItemType Directory -Path $staticDir -Force | Out-Null
}
Copy-Item (Join-Path $frontend 'dist\*') $staticDir -Recurse -Force

# 3. 停止占用 team-platform.jar 的旧进程
Write-Host '==> 停止旧服务' -ForegroundColor Cyan
$old = Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
    Where-Object { $_.CommandLine -like "*$jarName*" }
foreach ($proc in $old) {
    Stop-Process -Id $proc.ProcessId -Force
    Write-Host "  已停止进程 $($proc.ProcessId)"
}
if ($old) {
    Start-Sleep -Seconds 2
}

# 4. 后端打包
Push-Location $backend
try {
    Invoke-Step '打包后端(跳过测试)' { .\mvnw.cmd -q -DskipTests package }
}
finally {
    Pop-Location
}

if (-not (Test-Path $targetJar)) {
    throw "未找到打包产物: $targetJar"
}

# 5. 更新可执行 jar 并启动
Copy-Item $targetJar (Join-Path $backend $jarName) -Force
Write-Host '==> 启动服务' -ForegroundColor Cyan
Start-Process -FilePath 'java' -ArgumentList '-jar', $jarName -WorkingDirectory $backend `
    -RedirectStandardOutput (Join-Path $backend 'team-platform.log') `
    -RedirectStandardError (Join-Path $backend 'team-platform.err.log') `
    -WindowStyle Hidden

# 6. 等待 8080 端口就绪
$ready = $false
for ($i = 0; $i -lt 60; $i++) {
    Start-Sleep -Seconds 2
    if (Test-NetConnection -ComputerName '127.0.0.1' -Port 8080 -InformationLevel Quiet -WarningAction SilentlyContinue) {
        $ready = $true
        break
    }
}
if (-not $ready) {
    throw '服务在 120 秒内未监听 8080,请查看 backend\team-platform.log'
}

Write-Host '部署完成: http://localhost:8080' -ForegroundColor Green

