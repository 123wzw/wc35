# 跨多机房物联网设备监控面板

## 项目架构

```
wc35/
├── backend/          # Spring Boot 后端服务
├── frontend/         # Flutter Web 前端应用
└── simulator/        # IoT 设备模拟器 (Python)
```

### 技术栈

**后端:**
- Spring Boot 3.2.0
- WebSocket (长连接通信)
- InfluxDB 2.x (时序数据库)
- Lombok

**前端:**
- Flutter 3.x (Web)
- Provider (状态管理)
- fl_chart (图表)

**设备模拟器:**
- Python 3.9+
- asyncio
- websockets

## 功能特性

1. **多机房设备管理**: 支持 A 区、B 区两个机房的设备分组管理
2. **实时监控**: 每 10 秒接收设备上报的 CPU 温度和内存占用
3. **热力图展示**: 各机房实时平均负载热力图，颜色编码显示负载状态
4. **设备状态面板**: 设备在线/离线状态展示，支持搜索和过滤
5. **自检命令**: 通过 WebSocket 长连接下发自检命令，实时获取执行结果
6. **时序数据存储**: 使用 InfluxDB 存储设备状态历史数据
7. **设备模拟器**: 可模拟数千个 IoT 设备同时运行

## 快速启动

### 1. 环境要求

- JDK 8+
- Maven 3.8+
- Flutter 3.10+
- Python 3.9+
- InfluxDB 2.x (可选，支持内存模式运行)

### 2. 启动后端服务

```bash
cd backend
mvn clean package -DskipTests
java -jar target/iot-monitor-1.0.0.jar
```

后端服务将在 `http://localhost:8080` 启动

**配置说明 (application.yml):**
```yaml
influxdb:
  url: http://localhost:8086
  token: your-influxdb-token
  org: iot-org
  bucket: iot-data

simulation:
  device-count: 2000      # 模拟设备数量
  report-interval: 10000  # 上报间隔(毫秒)
```

> **注意**: 如果 InfluxDB 未启动，系统会自动降级到内存模式运行，不影响核心功能。

### 3. 启动设备模拟器

```bash
cd simulator
pip install -r requirements.txt
python device_simulator.py
```

模拟器将启动 2000 个模拟设备，每 10 秒上报一次状态。

**配置说明 (.env):**
```
DEVICE_COUNT=2000
SERVER_URL=ws://localhost:8080
```

### 4. 启动前端应用

```bash
cd frontend
flutter pub get
flutter run -d chrome
```

前端应用将在浏览器中打开，默认地址 `http://localhost:5000`

## API 接口说明

### 设备管理

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/devices` | 获取所有设备列表 |
| GET | `/api/devices/{deviceId}` | 获取单个设备信息 |
| GET | `/api/devices/stats` | 获取设备统计信息 |
| GET | `/api/devices/grouped` | 按机房分组获取设备 |
| GET | `/api/devices/{deviceId}/history` | 获取设备历史数据 |
| POST | `/api/devices/report` | 设备状态上报接口 |

**查询参数:**
- `zone`: 机房过滤 (ZONE_A / ZONE_B)
- `online`: 在线状态过滤 (true / false)

### 监控数据

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/monitor/heatmap` | 获取实时热力图数据 |
| GET | `/api/monitor/heatmap/history` | 获取历史热力图数据 |
| GET | `/api/monitor/zone/{zone}/stats` | 获取指定机房统计 |
| GET | `/api/monitor/overview` | 获取系统概览数据 |

### 命令接口

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/commands/self-check` | 发送自检命令 |
| GET | `/api/commands/{deviceId}/self-check` | 发送自检命令 (GET方式) |
| POST | `/api/commands/send` | 发送自定义命令 |
| GET | `/api/commands/history` | 获取命令历史 |

**请求体示例:**
```json
{
  "deviceId": "DEV-00001",
  "commandType": "SELF_CHECK"
}
```

**响应示例:**
```json
{
  "deviceId": "DEV-00001",
  "commandType": "SELF_CHECK",
  "success": true,
  "result": "CPU温度: 45.2°C - 正常\n内存占用: 62.5% - 正常\n...",
  "executionTimeMs": 1234,
  "timestamp": "2024-01-01T12:00:00Z"
}
```

### WebSocket 接口

**连接地址:** `ws://localhost:8080/ws/device?deviceId={deviceId}&zone={zone}`

**消息格式:**

1. 设备上报状态:
```json
{
  "type": "report",
  "data": {
    "cpuTemp": 45.2,
    "memoryUsage": 62.5
  },
  "timestamp": "2024-01-01T12:00:00Z"
}
```

2. 心跳消息:
```json
{
  "type": "heartbeat",
  "data": {
    "cpuTemp": 45.2,
    "memoryUsage": 62.5
  },
  "timestamp": "2024-01-01T12:00:00Z"
}
```

3. 服务端下发命令:
```json
{
  "type": "command",
  "commandId": "cmd_123456_DEV-00001",
  "commandType": "SELF_CHECK",
  "timestamp": "2024-01-01T12:00:00Z"
}
```

4. 设备响应命令:
```json
{
  "type": "command_response",
  "commandId": "cmd_123456_DEV-00001",
  "data": {
    "success": true,
    "result": "检查结果...",
    "executionTimeMs": 1234
  }
}
```

## 热力图负载指数说明

| 负载范围 | 颜色 | 状态 |
|---------|------|------|
| 0-30% | 绿色 | 低负载 |
| 30-50% | 浅绿色 | 正常 |
| 50-70% | 黄色 | 中负载 |
| 70-85% | 橙色 | 高负载 |
| 85-100% | 红色 | 过载 |

负载指数计算公式:
```
负载指数 = (CPU温度指数 * 0.6 + 内存占用指数 * 0.4) * 100
CPU温度指数 = min(CPU温度 / 100, 1.0)
内存占用指数 = 内存占用 / 100
```

## 项目结构详解

### 后端模块 (backend/)

```
backend/src/main/java/com/iot/monitor/
├── config/              # 配置类
│   ├── CorsConfig.java           # CORS 跨域配置
│   ├── InfluxDBConfig.java       # InfluxDB 配置
│   ├── WebSocketConfig.java      # WebSocket 配置
│   └── ApplicationInitializer.java  # 应用初始化
├── controller/          # REST 控制器
│   ├── DeviceController.java     # 设备管理接口
│   ├── MonitorController.java    # 监控数据接口
│   └── CommandController.java    # 命令接口
├── service/             # 业务逻辑层
│   ├── DeviceService.java        # 设备管理服务
│   ├── InfluxDBService.java      # 时序数据服务
│   └── CommandService.java       # 命令服务
├── websocket/           # WebSocket 处理
│   └── DeviceWebSocketHandler.java  # 设备长连接处理器
├── model/               # 数据模型
│   ├── Device.java               # 设备模型
│   ├── DeviceStatus.java         # 设备状态 (InfluxDB)
│   └── RoomZone.java             # 机房枚举
├── dto/                 # 数据传输对象
│   ├── DeviceReportDTO.java      # 设备上报 DTO
│   ├── CommandRequestDTO.java    # 命令请求 DTO
│   ├── CommandResponseDTO.java   # 命令响应 DTO
│   └── HeatmapDataDTO.java       # 热力图数据 DTO
└── IotMonitorApplication.java    # 主应用类
```

### 前端模块 (frontend/)

```
frontend/lib/
├── main.dart                   # 应用入口
├── pages/
│   └── monitor_page.dart        # 主监控页面
├── services/
│   ├── api_service.dart         # API 服务
│   └── device_provider.dart     # 状态管理
├── models/
│   └── device.dart              # 数据模型
└── widgets/
    ├── heatmap_widget.dart      # 热力图组件
    ├── device_card.dart         # 设备卡片
    ├── device_list_panel.dart   # 设备列表面板
    └── command_result_dialog.dart # 命令结果对话框
```

## 常见问题

### 1. InfluxDB 连接失败怎么办？

系统会自动检测 InfluxDB 连接，如果连接失败会降级到内存模式运行。此时设备状态只会保存在内存中，重启后会丢失。

### 2. 如何修改模拟设备数量？

修改 `backend/src/main/resources/application.yml` 中的 `simulation.device-count` 参数，同时修改 `simulator/.env` 中的 `DEVICE_COUNT` 参数。

### 3. 前端无法连接后端？

检查:
1. 后端服务是否正常启动
2. `frontend/lib/services/api_service.dart` 中的 `baseUrl` 是否正确
3. CORS 配置是否允许跨域请求

### 4. 设备模拟器连接失败？

检查:
1. 后端 WebSocket 端点是否正常
2. `simulator/.env` 中的 `SERVER_URL` 是否正确
3. 防火墙是否阻止了 WebSocket 连接

## 性能优化建议

1. **InfluxDB 优化**:
   - 使用 SSD 存储提高写入性能
   - 配置合理的数据保留策略
   - 根据查询模式创建合适的索引

2. **后端优化**:
   - 调整 Tomcat 线程池配置
   - 启用 GZIP 压缩
   - 配置连接池参数

3. **前端优化**:
   - 调整自动刷新间隔（默认 5 秒）
   - 设备列表分页显示
   - 使用虚拟滚动优化大量设备渲染

## License

MIT License
