package com.iot.monitor.controller;

import com.iot.monitor.dto.DeviceReportDTO;
import com.iot.monitor.model.Device;
import com.iot.monitor.model.DeviceStatus;
import com.iot.monitor.model.RoomZone;
import com.iot.monitor.service.DeviceService;
import com.iot.monitor.service.InfluxDBService;
import javax.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/devices")
public class DeviceController {

    private final DeviceService deviceService;
    private final InfluxDBService influxDBService;

    public DeviceController(DeviceService deviceService, InfluxDBService influxDBService) {
        this.deviceService = deviceService;
        this.influxDBService = influxDBService;
    }

    @GetMapping
    public ResponseEntity<List<Device>> getAllDevices(
            @RequestParam(required = false) RoomZone zone,
            @RequestParam(required = false) Boolean online) {

        List<Device> devices = deviceService.getAllDevices();

        if (zone != null) {
            devices = devices.stream()
                    .filter(d -> d.getZone() == zone)
                    .collect(Collectors.toList());
        }

        if (online != null) {
            devices = devices.stream()
                    .filter(d -> d.isOnline() == online)
                    .collect(Collectors.toList());
        }

        return ResponseEntity.ok(devices);
    }

    @GetMapping("/{deviceId}")
    public ResponseEntity<Device> getDevice(@PathVariable String deviceId) {
        Device device = deviceService.getDevice(deviceId);
        if (device == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(device);
    }

    @GetMapping("/{deviceId}/history")
    public ResponseEntity<List<DeviceStatus>> getDeviceHistory(
            @PathVariable String deviceId,
            @RequestParam(defaultValue = "60") int minutes) {

        List<DeviceStatus> history = influxDBService.queryDeviceStatus(deviceId, minutes);
        return ResponseEntity.ok(history);
    }

    @GetMapping("/{deviceId}/history/range")
    public ResponseEntity<Map<String, Object>> getDeviceHistoryByTimeRange(
            @PathVariable String deviceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) String startTime,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) String endTime,
            @RequestParam(defaultValue = "100") int limit) {

        Instant start = Instant.parse(startTime);
        Instant end = Instant.parse(endTime);

        List<DeviceStatus> history = influxDBService.queryDeviceByTimeRange(deviceId, start, end);

        if (history.size() > limit) {
            int step = history.size() / limit;
            List<DeviceStatus> sampled = new java.util.ArrayList<>();
            for (int i = 0; i < history.size(); i += step) {
                sampled.add(history.get(i));
            }
            history = sampled;
        }

        Map<String, Object> result = new HashMap<>();
        result.put("deviceId", deviceId);
        result.put("startTime", startTime);
        result.put("endTime", endTime);
        result.put("totalPoints", history.size());
        result.put("data", history);

        if (!history.isEmpty()) {
            DeviceStatus first = history.get(0);
            DeviceStatus last = history.get(history.size() - 1);
            result.put("avgCpuTemp", Math.round(history.stream()
                    .mapToDouble(DeviceStatus::getCpuTemp)
                    .average().orElse(0) * 100.0) / 100.0);
            result.put("avgMemoryUsage", Math.round(history.stream()
                    .mapToDouble(DeviceStatus::getMemoryUsage)
                    .average().orElse(0) * 100.0) / 100.0);
            result.put("maxCpuTemp", Math.round(history.stream()
                    .mapToDouble(DeviceStatus::getCpuTemp)
                    .max().orElse(0) * 100.0) / 100.0);
            result.put("maxMemoryUsage", Math.round(history.stream()
                    .mapToDouble(DeviceStatus::getMemoryUsage)
                    .max().orElse(0) * 100.0) / 100.0);
        }

        return ResponseEntity.ok(result);
    }

    @PostMapping("/report")
    public ResponseEntity<Map<String, Object>> reportDeviceStatus(
            @Valid @RequestBody DeviceReportDTO reportDTO) {

        deviceService.reportDeviceStatus(reportDTO.getDeviceId(), reportDTO.getCpuTemp(), reportDTO.getMemoryUsage());

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "状态上报成功");
        response.put("timestamp", System.currentTimeMillis());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/grouped")
    public ResponseEntity<Map<RoomZone, List<Device>>> getDevicesGrouped() {
        return ResponseEntity.ok(deviceService.getDevicesGroupByZone());
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getDeviceStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalDevices", deviceService.getTotalDeviceCount());
        stats.put("onlineDevices", deviceService.getOnlineDeviceCount());
        stats.put("offlineDevices", deviceService.getTotalDeviceCount() - deviceService.getOnlineDeviceCount());
        stats.put("influxDBEnabled", influxDBService.isInfluxEnabled());

        for (RoomZone zone : RoomZone.values()) {
            List<Device> zoneDevices = deviceService.getDevicesByZone(zone);
            long onlineCount = zoneDevices.stream().filter(Device::isOnline).count();

            Map<String, Object> zoneStats = new HashMap<>();
            zoneStats.put("total", zoneDevices.size());
            zoneStats.put("online", onlineCount);
            zoneStats.put("offline", zoneDevices.size() - onlineCount);

            stats.put(zone.name(), zoneStats);
        }

        return ResponseEntity.ok(stats);
    }
}
