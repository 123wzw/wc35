package com.iot.monitor.service;

import com.iot.monitor.dto.HeatmapDataDTO;
import com.iot.monitor.model.Device;
import com.iot.monitor.model.DeviceHeartbeat;
import com.iot.monitor.model.DeviceStatus;
import com.iot.monitor.model.RoomZone;
import com.iot.monitor.reactor.HeartbeatStreamProcessor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class DeviceService {

    private final Map<String, Device> deviceRegistry = new ConcurrentHashMap<>();
    private final InfluxDBService influxDBService;
    private final HeartbeatStreamProcessor heartbeatStreamProcessor;

    public DeviceService(InfluxDBService influxDBService, HeartbeatStreamProcessor heartbeatStreamProcessor) {
        this.influxDBService = influxDBService;
        this.heartbeatStreamProcessor = heartbeatStreamProcessor;
    }

    public Device registerDevice(String deviceId, RoomZone zone) {
        Device device = deviceRegistry.computeIfAbsent(deviceId, id -> Device.builder()
                .deviceId(id)
                .zone(zone)
                .online(true)
                .registeredAt(Instant.now())
                .lastHeartbeat(Instant.now())
                .cpuTemp(0.0)
                .memoryUsage(0.0)
                .build());

        device.setOnline(true);
        device.setLastHeartbeat(Instant.now());
        return device;
    }

    public void updateHeartbeat(String deviceId) {
        Device device = deviceRegistry.get(deviceId);
        if (device != null) {
            device.setLastHeartbeat(Instant.now());
            device.setOnline(true);
        }
    }

    public void updateDeviceStatus(String deviceId, double cpuTemp, double memoryUsage) {
        Device device = deviceRegistry.get(deviceId);
        if (device != null) {
            device.setCpuTemp(cpuTemp);
            device.setMemoryUsage(memoryUsage);
            device.setLastHeartbeat(Instant.now());
            device.setOnline(true);

            DeviceStatus status = DeviceStatus.builder()
                    .deviceId(deviceId)
                    .zone(device.getZone())
                    .cpuTemp(cpuTemp)
                    .memoryUsage(memoryUsage)
                    .timestamp(Instant.now())
                    .build();

            influxDBService.writeStatus(status);
        }
    }

    public void reportDeviceStatus(String deviceId, double cpuTemp, double memoryUsage) {
        Device device = deviceRegistry.get(deviceId);
        if (device != null) {
            updateDeviceStatus(deviceId, cpuTemp, memoryUsage);
        } else {
            log.warn("收到未注册设备的上报: deviceId={}", deviceId);
        }
    }

    public void markDeviceOffline(String deviceId) {
        Device device = deviceRegistry.get(deviceId);
        if (device != null) {
            device.setOnline(false);
        }
    }

    public Device getDevice(String deviceId) {
        return deviceRegistry.get(deviceId);
    }

    public List<Device> getAllDevices() {
        return new ArrayList<>(deviceRegistry.values());
    }

    public List<Device> getDevicesByZone(RoomZone zone) {
        return deviceRegistry.values().stream()
                .filter(d -> d.getZone() == zone)
                .collect(Collectors.toList());
    }

    public Map<RoomZone, List<Device>> getDevicesGroupByZone() {
        return deviceRegistry.values().stream()
                .collect(Collectors.groupingBy(Device::getZone));
    }

    public List<HeatmapDataDTO> getHeatmapData() {
        List<HeatmapDataDTO> result = new ArrayList<>();

        for (RoomZone zone : RoomZone.values()) {
            List<Device> devices = getDevicesByZone(zone);
            if (devices.isEmpty()) {
                result.add(HeatmapDataDTO.builder()
                        .zone(zone)
                        .avgCpuTemp(0)
                        .avgMemoryUsage(0)
                        .deviceCount(0)
                        .onlineCount(0)
                        .loadScore(0)
                        .build());
                continue;
            }

            double avgCpuTemp = devices.stream()
                    .filter(Device::isOnline)
                    .mapToDouble(Device::getCpuTemp)
                    .average()
                    .orElse(0);

            double avgMemoryUsage = devices.stream()
                    .filter(Device::isOnline)
                    .mapToDouble(Device::getMemoryUsage)
                    .average()
                    .orElse(0);

            long onlineCount = devices.stream()
                    .filter(Device::isOnline)
                    .count();

            double loadScore = calculateLoadScore(avgCpuTemp, avgMemoryUsage);

            result.add(HeatmapDataDTO.builder()
                    .zone(zone)
                    .avgCpuTemp(Math.round(avgCpuTemp * 100.0) / 100.0)
                    .avgMemoryUsage(Math.round(avgMemoryUsage * 100.0) / 100.0)
                    .deviceCount(devices.size())
                    .onlineCount((int) onlineCount)
                    .loadScore(Math.round(loadScore * 100.0) / 100.0)
                    .build());
        }

        return result;
    }

    private double calculateLoadScore(double avgCpuTemp, double avgMemoryUsage) {
        double tempScore = Math.min(avgCpuTemp / 100.0, 1.0);
        double memoryScore = avgMemoryUsage / 100.0;
        return (tempScore * 0.6 + memoryScore * 0.4) * 100;
    }

    public void checkDeviceHealth() {
        Instant threshold = Instant.now().minusSeconds(60);
        deviceRegistry.values().forEach(device -> {
            if (device.getLastHeartbeat() != null && device.getLastHeartbeat().isBefore(threshold)) {
                device.setOnline(false);
            }
        });
    }

    public int getTotalDeviceCount() {
        return deviceRegistry.size();
    }

    public int getOnlineDeviceCount() {
        return (int) deviceRegistry.values().stream()
                .filter(Device::isOnline)
                .count();
    }

    public void initializeMockDevices(int count) {
        for (int i = 0; i < count; i++) {
            String deviceId = String.format("DEV-%05d", i + 1);
            RoomZone zone = (i % 2 == 0) ? RoomZone.ZONE_A : RoomZone.ZONE_B;
            double cpuTemp = 35 + Math.random() * 50;
            double memoryUsage = 20 + Math.random() * 60;

            Device device = Device.builder()
                    .deviceId(deviceId)
                    .zone(zone)
                    .online(false)
                    .registeredAt(Instant.now())
                    .lastHeartbeat(null)
                    .cpuTemp(cpuTemp)
                    .memoryUsage(memoryUsage)
                    .build();

            deviceRegistry.put(deviceId, device);
        }
        log.info("已初始化 {} 个模拟设备", count);
    }

    public boolean isDeviceExists(String deviceId) {
        return deviceRegistry.containsKey(deviceId);
    }

    public boolean isDeviceOnline(String deviceId) {
        Device device = deviceRegistry.get(deviceId);
        if (device == null) {
            return false;
        }
        if (device.isOnline()) {
            return true;
        }
        com.iot.monitor.model.Device cachedDevice = heartbeatStreamProcessor.getDeviceCache().get(deviceId);
        if (cachedDevice != null && cachedDevice.isOnline()) {
            device.setOnline(true);
            device.setCpuTemp(cachedDevice.getCpuTemp());
            device.setMemoryUsage(cachedDevice.getMemoryUsage());
            device.setLastHeartbeat(cachedDevice.getLastHeartbeat());
            return true;
        }
        return false;
    }

    public void processUdpHeartbeat(DeviceHeartbeat heartbeat) {
        String deviceId = heartbeat.getDeviceId();
        Device device = deviceRegistry.get(deviceId);
        if (device == null) {
            device = Device.builder()
                    .deviceId(deviceId)
                    .zone(heartbeat.getZone())
                    .online(true)
                    .registeredAt(Instant.now())
                    .lastHeartbeat(heartbeat.getTimestamp())
                    .cpuTemp(heartbeat.getCpuTemp())
                    .memoryUsage(heartbeat.getMemoryUsage())
                    .build();
            deviceRegistry.put(deviceId, device);
            log.info("通过UDP心跳注册新设备: deviceId={}, zone={}", deviceId, heartbeat.getZone());
        } else {
            device.setOnline(true);
            device.setLastHeartbeat(heartbeat.getTimestamp());
            device.setCpuTemp(heartbeat.getCpuTemp());
            device.setMemoryUsage(heartbeat.getMemoryUsage());
            if (device.getZone() == null) {
                device.setZone(heartbeat.getZone());
            }
        }
    }
}
