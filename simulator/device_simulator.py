import asyncio
import json
import random
import time
import uuid
from datetime import datetime
from typing import Dict, List
import os
from dotenv import load_dotenv

load_dotenv()

import websockets

class SimulatedDevice:
    def __init__(self, device_id: str, zone: str, server_url: str):
        self.device_id = device_id
        self.zone = zone
        self.server_url = server_url
        self.websocket = None
        self.connected = False
        self.cpu_temp = 35 + random.random() * 20
        self.memory_usage = 20 + random.random() * 40
        self.last_report_time = 0
        self.report_interval = 10000
        self.command_callbacks = {}

    async def connect(self):
        ws_url = f"{self.server_url}/ws/device?deviceId={self.device_id}&zone={self.zone}"
        try:
            self.websocket = await websockets.connect(ws_url)
            self.connected = True
            print(f"[{self.device_id}] 已连接到 {self.zone}")
            asyncio.create_task(self._listen())
            asyncio.create_task(self._report_loop())
            return True
        except Exception as e:
            print(f"[{self.device_id}] 连接失败: {e}")
            self.connected = False
            return False

    async def _listen(self):
        try:
            async for message in self.websocket:
                await self._handle_message(message)
        except websockets.exceptions.ConnectionClosed:
            print(f"[{self.device_id}] 连接已关闭")
        except Exception as e:
            print(f"[{self.device_id}] 监听错误: {e}")
        finally:
            self.connected = False

    async def _handle_message(self, message: str):
        try:
            msg = json.loads(message)
            msg_type = msg.get("type")

            if msg_type == "command":
                await self._handle_command(msg)
        except Exception as e:
            print(f"[{self.device_id}] 处理消息失败: {e}")

    async def _handle_command(self, msg: Dict):
        command_id = msg.get("commandId")
        command_type = msg.get("commandType")

        print(f"[{self.device_id}] 收到命令: {command_type}")

        start_time = time.time()

        result = await self._execute_command(command_type)

        execution_time = int((time.time() - start_time) * 1000)

        response = {
            "type": "command_response",
            "commandId": command_id,
            "data": {
                "success": result["success"],
                "result": result["message"],
                "executionTimeMs": execution_time
            },
            "timestamp": datetime.utcnow().isoformat()
        }

        await self._send_message(response)

    async def _execute_command(self, command_type: str) -> Dict:
        if command_type == "SELF_CHECK":
            return await self._self_check()
        elif command_type == "REBOOT":
            return await self._reboot()
        else:
            return {
                "success": False,
                "message": f"未知命令: {command_type}"
            }

    async def _self_check(self) -> Dict:
        checks = []

        cpu_ok = self.cpu_temp < 85
        checks.append(f"CPU温度: {self.cpu_temp:.1f}°C - {'正常' if cpu_ok else '过高'}")

        memory_ok = self.memory_usage < 90
        checks.append(f"内存占用: {self.memory_usage:.1f}% - {'正常' if memory_ok else '过高'}")

        network_ok = random.random() > 0.05
        checks.append(f"网络连接: {'正常' if network_ok else '异常'}")

        storage_ok = random.random() > 0.02
        checks.append(f"存储状态: {'正常' if storage_ok else '异常'}")

        all_ok = all([cpu_ok, memory_ok, network_ok, storage_ok])

        await asyncio.sleep(0.5 + random.random() * 1.5)

        return {
            "success": all_ok,
            "message": "\n".join(checks)
        }

    async def _reboot(self) -> Dict:
        print(f"[{self.device_id}] 正在模拟重启...")
        await asyncio.sleep(2)
        self.cpu_temp = 35 + random.random() * 15
        self.memory_usage = 15 + random.random() * 20
        return {
            "success": True,
            "message": "设备重启完成，系统已恢复正常"
        }

    async def _report_loop(self):
        while self.connected:
            try:
                now = time.time() * 1000
                if now - self.last_report_time >= self.report_interval:
                    await self._report_status()
                    self.last_report_time = now
                await asyncio.sleep(1)
            except Exception as e:
                print(f"[{self.device_id}] 上报错误: {e}")
                await asyncio.sleep(5)

    async def _report_status(self):
        self._simulate_status_change()

        message = {
            "type": "report",
            "data": {
                "cpuTemp": round(self.cpu_temp, 2),
                "memoryUsage": round(self.memory_usage, 2)
            },
            "timestamp": datetime.utcnow().isoformat()
        }

        await self._send_message(message)

    def _simulate_status_change(self):
        temp_change = (random.random() - 0.5) * 3
        self.cpu_temp = max(30, min(95, self.cpu_temp + temp_change))

        memory_change = (random.random() - 0.5) * 5
        self.memory_usage = max(10, min(95, self.memory_usage + memory_change))

    async def _send_message(self, message: Dict):
        if self.connected and self.websocket:
            try:
                await self.websocket.send(json.dumps(message))
            except Exception as e:
                print(f"[{self.device_id}] 发送消息失败: {e}")
                self.connected = False

    async def disconnect(self):
        if self.websocket:
            await self.websocket.close()
            self.connected = False
            print(f"[{self.device_id}] 已断开连接")

class DeviceSimulator:
    def __init__(self, device_count: int = 2000, server_url: str = "ws://localhost:8080"):
        self.device_count = device_count
        self.server_url = server_url
        self.devices: List[SimulatedDevice] = []
        self.start_time = None

    async def start(self):
        self.start_time = time.time()
        print(f"开始启动 {self.device_count} 个模拟设备...")

        for i in range(self.device_count):
            device_id = f"DEV-{i+1:05d}"
            zone = "ZONE_A" if i % 2 == 0 else "ZONE_B"
            device = SimulatedDevice(device_id, zone, self.server_url)
            self.devices.append(device)

        connect_tasks = []
        for i, device in enumerate(self.devices):
            connect_tasks.append(device.connect())
            if (i + 1) % 100 == 0:
                await asyncio.gather(*connect_tasks)
                connect_tasks = []
                print(f"已启动 {i+1}/{self.device_count} 个设备...")
                await asyncio.sleep(0.5)

        if connect_tasks:
            await asyncio.gather(*connect_tasks)

        connected_count = sum(1 for d in self.devices if d.connected)
        print(f"\n所有设备启动完成! 成功连接: {connected_count}/{self.device_count}")

        await self._monitor_loop()

    async def _monitor_loop(self):
        while True:
            try:
                await asyncio.sleep(30)
                connected = sum(1 for d in self.devices if d.connected)
                total = len(self.devices)
                avg_cpu = sum(d.cpu_temp for d in self.devices) / total
                avg_memory = sum(d.memory_usage for d in self.devices) / total
                elapsed = int(time.time() - self.start_time)

                print(f"\n=== 运行状态 ({elapsed}s) ===")
                print(f"在线设备: {connected}/{total}")
                print(f"平均CPU温度: {avg_cpu:.1f}°C")
                print(f"平均内存占用: {avg_memory:.1f}%")

                await self._reconnect_disconnected()
            except Exception as e:
                print(f"监控错误: {e}")

    async def _reconnect_disconnected(self):
        reconnect_count = 0
        for device in self.devices:
            if not device.connected:
                reconnect_count += 1
                asyncio.create_task(device.connect())

        if reconnect_count > 0:
            print(f"正在尝试重连 {reconnect_count} 个断开的设备...")

    async def stop(self):
        print("\n正在停止所有设备...")
        disconnect_tasks = [device.disconnect() for device in self.devices if device.connected]
        await asyncio.gather(*disconnect_tasks)
        print("所有设备已停止")

async def main():
    device_count = int(os.getenv("DEVICE_COUNT", "2000"))
    server_url = os.getenv("SERVER_URL", "ws://localhost:8080")

    simulator = DeviceSimulator(device_count=device_count, server_url=server_url)

    try:
        await simulator.start()
    except KeyboardInterrupt:
        print("\n收到停止信号...")
    finally:
        await simulator.stop()

if __name__ == "__main__":
    asyncio.run(main())
