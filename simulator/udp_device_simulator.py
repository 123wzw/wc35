import asyncio
import os
import random
import socket
import struct
import time
from typing import Dict, List
from dotenv import load_dotenv

load_dotenv()

MAGIC = 0x494F
VERSION = 0x01

ZONE_A = 0
ZONE_B = 1


class UdpSimulatedDevice:
    def __init__(self, device_id: str, zone_code: int, server_host: str, server_port: int):
        self.device_id = device_id
        self.zone_code = zone_code
        self.server_host = server_host
        self.server_port = server_port
        self.cpu_temp = 35.0 + random.random() * 20.0
        self.memory_usage = 20.0 + random.random() * 40.0
        self.last_report_time = 0
        self.report_interval = 10000
        self.udp_socket = None
        self.device_id_bytes = device_id.encode("utf-8")

    def create_socket(self):
        self.udp_socket = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.udp_socket.setblocking(False)

    def _simulate_status_change(self):
        temp_change = (random.random() - 0.5) * 3.0
        self.cpu_temp = max(30.0, min(95.0, self.cpu_temp + temp_change))

        memory_change = (random.random() - 0.5) * 5.0
        self.memory_usage = max(10.0, min(95.0, self.memory_usage + memory_change))

    def build_packet(self, timestamp_ms: int) -> bytes:
        device_id_len = len(self.device_id_bytes)

        header = struct.pack(
            "!HBBB",
            MAGIC,
            VERSION,
            device_id_len,
            self.zone_code
        )

        metrics = struct.pack(
            "!ffQ",
            self.cpu_temp,
            self.memory_usage,
            timestamp_ms
        )

        return header + self.device_id_bytes + metrics

    async def send_heartbeat(self):
        if self.udp_socket is None:
            self.create_socket()

        try:
            self._simulate_status_change()
            timestamp_ms = int(time.time() * 1000)
            packet = self.build_packet(timestamp_ms)

            loop = asyncio.get_event_loop()
            await loop.sock_sendto(
                self.udp_socket,
                packet,
                (self.server_host, self.server_port)
            )
            return True
        except Exception as e:
            if random.random() < 0.001:
                print(f"[{self.device_id}] UDP发送失败: {e}")
            return False

    async def report_loop(self):
        while True:
            try:
                now = time.time() * 1000
                if now - self.last_report_time >= self.report_interval:
                    await self.send_heartbeat()
                    self.last_report_time = now
                await asyncio.sleep(1 + random.random())
            except Exception as e:
                print(f"[{self.device_id}] 上报循环错误: {e}")
                await asyncio.sleep(5)


class UdpDeviceSimulator:
    def __init__(self, device_count: int = 10000, server_host: str = "127.0.0.1", server_port: int = 9090):
        self.device_count = device_count
        self.server_host = server_host
        self.server_port = server_port
        self.devices: List[UdpSimulatedDevice] = []
        self.start_time = None
        self.send_count = 0

    async def start(self):
        self.start_time = time.time()
        print(f"开始启动 {self.device_count} 个UDP模拟设备...")
        print(f"目标服务器: {self.server_host}:{self.server_port}")
        print(f"上报间隔: 10秒")

        for i in range(self.device_count):
            device_id = f"DEV-{i + 1:05d}"
            zone_code = ZONE_A if i % 2 == 0 else ZONE_B
            device = UdpSimulatedDevice(device_id, zone_code, self.server_host, self.server_port)
            device.create_socket()
            self.devices.append(device)

            if (i + 1) % 1000 == 0:
                print(f"已初始化 {i + 1}/{self.device_count} 个设备...")

        print(f"\n所有设备初始化完成，开始发送心跳...")
        print(f"内存占用: 每个设备约 150 bytes, 总计约 {self.device_count * 150 / 1024 / 1024:.1f} MB")

        report_tasks = []
        batch_size = 500
        for i in range(0, len(self.devices), batch_size):
            batch = self.devices[i:i + batch_size]
            for device in batch:
                device.last_report_time = time.time() * 1000 - random.randint(0, 9000)
                task = asyncio.create_task(device.report_loop())
                report_tasks.append(task)
            print(f"已启动 {min(i + batch_size, len(self.devices))}/{len(self.devices)} 个设备上报任务...")
            await asyncio.sleep(0.1)

        print(f"\nUDP设备模拟器已成功启动!")
        print(f"  设备数量: {self.device_count}")
        print(f"  目标: {self.server_host}:{self.server_port}")
        print(f"  协议: UDP (二进制)")
        print(f"  预计TPS: {self.device_count // 10} 包/秒")

        await self._monitor_loop()

    async def _monitor_loop(self):
        while True:
            try:
                await asyncio.sleep(30)
                total = len(self.devices)
                avg_cpu = sum(d.cpu_temp for d in self.devices) / total
                avg_memory = sum(d.memory_usage for d in self.devices) / total
                elapsed = int(time.time() - self.start_time)

                print(f"\n=== UDP模拟器状态 ({elapsed}s) ===")
                print(f"设备总数: {total}")
                print(f"平均CPU温度: {avg_cpu:.1f}°C")
                print(f"平均内存占用: {avg_memory:.1f}%")
                print(f"预计已发送: {total * elapsed // 10} 包")

            except Exception as e:
                print(f"监控错误: {e}")

    async def stop(self):
        print("\n正在停止UDP模拟器...")
        for device in self.devices:
            if device.udp_socket:
                try:
                    device.udp_socket.close()
                except Exception:
                    pass
        print("UDP模拟器已停止")


async def main():
    device_count = int(os.getenv("DEVICE_COUNT", "10000"))
    server_host = os.getenv("UDP_SERVER_HOST", "127.0.0.1")
    server_port = int(os.getenv("UDP_SERVER_PORT", "9090"))

    simulator = UdpDeviceSimulator(
        device_count=device_count,
        server_host=server_host,
        server_port=server_port
    )

    try:
        await simulator.start()
    except KeyboardInterrupt:
        print("\n收到停止信号...")
    finally:
        await simulator.stop()


if __name__ == "__main__":
    asyncio.run(main())
