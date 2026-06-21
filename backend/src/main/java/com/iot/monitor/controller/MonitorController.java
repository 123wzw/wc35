package com.iot.monitor.controller;

import com.iot.monitor.dto.HeatmapDataDTO;
import com.iot.monitor.model.RoomZone;
import com.iot.monitor.service.DeviceService;
import com.iot.monitor.service.InfluxDBService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/monitor")
public class MonitorController {

    private final DeviceService deviceService;
    private final InfluxDBService influxDBService;

    public MonitorController(DeviceService deviceService, InfluxDBService influxDBService) {
        this.deviceService = deviceService;
        this.influxDBService = influxDBService;
    }

    @GetMapping("/heatmap")
    public ResponseEntity<List<HeatmapDataDTO>> getHeatmapData() {
        List<HeatmapDataDTO> heatmapData = deviceService.getHeatmapData();
        return ResponseEntity.ok(heatmapData);
    }

    @GetMapping("/heatmap/history")
    public ResponseEntity<List<Map<String, Object>>> getHeatmapHistory(
            @RequestParam(defaultValue = "60") int minutes) {

        List<Map<String, Object>> history = influxDBService.queryHeatmapData(minutes);
        return ResponseEntity.ok(history);
    }

    @GetMapping("/zone/{zone}/stats")
    public ResponseEntity<Map<String, Object>> getZoneStats(
            @PathVariable RoomZone zone,
            @RequestParam(defaultValue = "60") int minutes) {

        Map<String, Object> stats = influxDBService.queryZoneStats(zone, minutes);
        return ResponseEntity.ok(stats);
    }

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> getOverview() {
        Map<String, Object> deviceStats = new HashMap<>();
        deviceStats.put("total", deviceService.getTotalDeviceCount());
        deviceStats.put("online", deviceService.getOnlineDeviceCount());
        deviceStats.put("offline", deviceService.getTotalDeviceCount() - deviceService.getOnlineDeviceCount());

        Map<String, Object> result = new HashMap<>();
        result.put("realtimeHeatmap", deviceService.getHeatmapData());
        result.put("deviceStats", deviceStats);

        return ResponseEntity.ok(result);
    }
}
