# IoT监控系统一键启动脚本
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  IoT设备监控系统 - 启动脚本" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# 检查Java环境
Write-Host "[1/4] 检查Java环境..." -ForegroundColor Yellow
try {
    $javaVersion = java -version 2>&1
    Write-Host "  ✓ Java环境正常: $javaVersion" -ForegroundColor Green
} catch {
    Write-Host "  ✗ 未找到Java，请安装JDK 17+" -ForegroundColor Red
    exit 1
}

# 检查Maven环境
Write-Host ""
Write-Host "[2/4] 检查Maven环境..." -ForegroundColor Yellow
try {
    $mavenVersion = mvn -version 2>&1 | Select-Object -First 1
    Write-Host "  ✓ Maven环境正常: $mavenVersion" -ForegroundColor Green
} catch {
    Write-Host "  ✗ 未找到Maven，请安装Maven 3.8+" -ForegroundColor Red
    exit 1
}

# 启动后端服务
Write-Host ""
Write-Host "[3/4] 编译并启动后端服务..." -ForegroundColor Yellow
$backendPath = Join-Path $PSScriptRoot "backend"
Set-Location $backendPath

Write-Host "  正在编译后端项目..." -ForegroundColor Gray
mvn clean package -DskipTests -q
if ($LASTEXITCODE -eq 0) {
    Write-Host "  ✓ 后端编译成功" -ForegroundColor Green
} else {
    Write-Host "  ✗ 后端编译失败" -ForegroundColor Red
    exit 1
}

Write-Host "  正在启动后端服务 (端口: 8080)..." -ForegroundColor Gray
$backendProcess = Start-Process java -ArgumentList "-jar", "target\iot-monitor-1.0.0.jar" -PassThru -NoNewWindow
Write-Host "  ✓ 后端服务已启动，PID: $($backendProcess.Id)" -ForegroundColor Green

# 等待后端启动完成
Write-Host "  等待后端服务就绪..." -ForegroundColor Gray
$backendReady = $false
$maxAttempts = 30
$attempt = 0
while (-not $backendReady -and $attempt -lt $maxAttempts) {
    try {
        $response = Invoke-WebRequest -Uri "http://localhost:8080/api/devices/stats" -UseBasicParsing -TimeoutSec 2
        if ($response.StatusCode -eq 200) {
            $backendReady = $true
        }
    } catch {
        Start-Sleep -Seconds 2
        $attempt++
    }
}

if ($backendReady) {
    Write-Host "  ✓ 后端服务已就绪" -ForegroundColor Green
} else {
    Write-Host "  ⚠ 后端服务启动超时，请手动检查" -ForegroundColor Yellow
}

# 启动设备模拟器
Write-Host ""
Write-Host "[4/4] 启动设备模拟器..." -ForegroundColor Yellow
$simulatorPath = Join-Path $PSScriptRoot "simulator"
Set-Location $simulatorPath

Write-Host "  检查Python依赖..." -ForegroundColor Gray
pip install -r requirements.txt -q | Out-Null

Write-Host "  正在启动设备模拟器..." -ForegroundColor Gray
$simulatorProcess = Start-Process python -ArgumentList "device_simulator.py" -PassThru -NoNewWindow
Write-Host "  ✓ 设备模拟器已启动，PID: $($simulatorProcess.Id)" -ForegroundColor Green

Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  系统启动完成！" -ForegroundColor Green
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "  后端API:     http://localhost:8080" -ForegroundColor White
Write-Host "  WebSocket:   ws://localhost:8080/ws/device" -ForegroundColor White
Write-Host ""
Write-Host "  启动前端请执行:" -ForegroundColor Yellow
Write-Host "    cd frontend" -ForegroundColor Gray
Write-Host "    flutter pub get" -ForegroundColor Gray
Write-Host "    flutter run -d chrome" -ForegroundColor Gray
Write-Host ""
Write-Host "  按 Ctrl+C 停止所有服务" -ForegroundColor Yellow
Write-Host ""

# 等待用户中断
try {
    while ($true) {
        Start-Sleep -Seconds 1
    }
} finally {
    Write-Host ""
    Write-Host "正在停止所有服务..." -ForegroundColor Yellow
    
    if (-not $backendProcess.HasExited) {
        Stop-Process -Id $backendProcess.Id -Force
        Write-Host "  ✓ 后端服务已停止" -ForegroundColor Green
    }
    
    if (-not $simulatorProcess.HasExited) {
        Stop-Process -Id $simulatorProcess.Id -Force
        Write-Host "  ✓ 设备模拟器已停止" -ForegroundColor Green
    }
    
    Write-Host ""
    Write-Host "所有服务已停止" -ForegroundColor Green
}
