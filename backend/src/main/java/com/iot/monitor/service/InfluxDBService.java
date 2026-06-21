package com.iot.monitor.service;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.QueryApi;
import com.influxdb.client.WriteApiBlocking;
import com.influxdb.client.domain.WritePrecision;
import com.influxdb.query.FluxRecord;
import com.influxdb.query.FluxTable;
import com.iot.monitor.config.InfluxDBConfig;
import com.iot.monitor.model.DeviceStatus;
import com.iot.monitor.model.RoomZone;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class InfluxDBService {

    private final InfluxDBClient influxDBClient;
    private final InfluxDBConfig influxDBConfig;

    @Value("${influxdb.bucket}")
    private String bucket;

    @Value("${influxdb.org}")
    private String influxOrg;

    private final boolean influxEnabled;

    private final Map<String, Deque<DeviceStatus>> memoryHistory = new ConcurrentHashMap<>();
    private static final int MAX_HISTORY_PER_DEVICE = 360;

    public InfluxDBService(InfluxDBClient influxDBClient, InfluxDBConfig influxDBConfig) {
        this.influxDBClient = influxDBClient;
        this.influxDBConfig = influxDBConfig;
        this.influxEnabled = checkInfluxConnection();
    }

    private boolean checkInfluxConnection() {
        try {
            influxDBClient.ping();
            log.info("InfluxDB连接成功");
            return true;
        } catch (Exception e) {
            log.warn("InfluxDB连接失败，将使用内存模式: {}", e.getMessage());
            return false;
        }
    }

    public void writeStatus(DeviceStatus status) {
        addToMemoryHistory(status);

        if (!influxEnabled) {
            return;
        }

        try {
            WriteApiBlocking writeApi = influxDBClient.getWriteApiBlocking();
            writeApi.writeMeasurement(WritePrecision.MS, status);
        } catch (Exception e) {
            log.error("写入InfluxDB失败: deviceId={}", status.getDeviceId(), e);
        }
    }

    public void writeMemoryStatus(DeviceStatus status) {
        addToMemoryHistory(status);
    }

    private void addToMemoryHistory(DeviceStatus status) {
        String deviceId = status.getDeviceId();
        Deque<DeviceStatus> history = memoryHistory.computeIfAbsent(deviceId,
                k -> new LinkedList<>());

        synchronized (history) {
            history.addLast(status);
            while (history.size() > MAX_HISTORY_PER_DEVICE) {
                history.removeFirst();
            }
        }
    }

    public List<DeviceStatus> queryDeviceStatus(String deviceId, int minutes) {
        if (influxEnabled) {
            String flux = String.format(
                    "from(bucket: \"%s\") " +
                            "|> range(start: -%dm) " +
                            "|> filter(fn: (r) => r._measurement == \"device_status\" and r.deviceId == \"%s\") " +
                            "|> pivot(rowKey:[\"_time\"], columnKey: [\"_field\"], valueColumn: \"_value\") " +
                            "|> sort(columns: [\"_time\"], desc: true)",
                    bucket, minutes, deviceId);

            return executeQuery(flux);
        } else {
            return queryDeviceFromMemory(deviceId, minutes);
        }
    }

    public List<DeviceStatus> queryDeviceByTimeRange(String deviceId, Instant startTime, Instant endTime) {
        if (influxEnabled) {
            String flux = String.format(
                    "from(bucket: \"%s\") " +
                            "|> range(start: %d, stop: %d) " +
                            "|> filter(fn: (r) => r._measurement == \"device_status\" and r.deviceId == \"%s\") " +
                            "|> pivot(rowKey:[\"_time\"], columnKey: [\"_field\"], valueColumn: \"_value\") " +
                            "|> sort(columns: [\"_time\"], desc: true)",
                    bucket, startTime.getEpochSecond(), endTime.getEpochSecond(), deviceId);

            return executeQuery(flux);
        } else {
            return queryDeviceByTimeRangeFromMemory(deviceId, startTime, endTime);
        }
    }

    private List<DeviceStatus> queryDeviceFromMemory(String deviceId, int minutes) {
        Deque<DeviceStatus> history = memoryHistory.get(deviceId);
        if (history == null || history.isEmpty()) {
            return Collections.emptyList();
        }

        Instant threshold = Instant.now().minus(minutes, ChronoUnit.MINUTES);
        List<DeviceStatus> result = new ArrayList<>();

        synchronized (history) {
            Iterator<DeviceStatus> it = history.descendingIterator();
            while (it.hasNext()) {
                DeviceStatus status = it.next();
                if (status.getTimestamp() != null && status.getTimestamp().isAfter(threshold)) {
                    result.add(status);
                }
            }
        }

        return result;
    }

    private List<DeviceStatus> queryDeviceByTimeRangeFromMemory(String deviceId, Instant startTime, Instant endTime) {
        Deque<DeviceStatus> history = memoryHistory.get(deviceId);
        if (history == null || history.isEmpty()) {
            return Collections.emptyList();
        }

        List<DeviceStatus> result = new ArrayList<>();

        synchronized (history) {
            for (DeviceStatus status : history) {
                if (status.getTimestamp() != null
                        && status.getTimestamp().isAfter(startTime)
                        && status.getTimestamp().isBefore(endTime)) {
                    result.add(status);
                }
            }
        }

        Collections.reverse(result);
        return result;
    }

    public List<DeviceStatus> queryZoneStatus(RoomZone zone, int minutes) {
        if (!influxEnabled) {
            return Collections.emptyList();
        }

        String flux = String.format(
                "from(bucket: \"%s\") " +
                        "|> range(start: -%dm) " +
                        "|> filter(fn: (r) => r._measurement == \"device_status\" and r.zone == \"%s\") " +
                        "|> pivot(rowKey:[\"_time\"], columnKey: [\"_field\"], valueColumn: \"_value\") " +
                        "|> sort(columns: [\"_time\"], desc: true)",
                bucket, minutes, zone.name());

        return executeQuery(flux);
    }

    public Map<String, Object> queryZoneStats(RoomZone zone, int minutes) {
        if (!influxEnabled) {
            return createStatsMap(0.0, 0.0, 0);
        }

        String flux = String.format(
                "from(bucket: \"%s\") " +
                        "|> range(start: -%dm) " +
                        "|> filter(fn: (r) => r._measurement == \"device_status\" and r.zone == \"%s\") " +
                        "|> mean()",
                bucket, minutes, zone.name());

        try {
            QueryApi queryApi = influxDBClient.getQueryApi();
            List<FluxTable> tables = queryApi.query(flux, influxOrg);

            double avgCpuTemp = 0.0;
            double avgMemoryUsage = 0.0;
            int count = 0;

            for (FluxTable table : tables) {
                for (FluxRecord record : table.getRecords()) {
                    String field = record.getValueByKey("_field").toString();
                    Double value = ((Number) record.getValue()).doubleValue();
                    if ("cpuTemp".equals(field)) {
                        avgCpuTemp = value;
                    } else if ("memoryUsage".equals(field)) {
                        avgMemoryUsage = value;
                    }
                    count++;
                }
            }

            return createStatsMap(
                    Math.round(avgCpuTemp * 100.0) / 100.0,
                    Math.round(avgMemoryUsage * 100.0) / 100.0,
                    count
            );
        } catch (Exception e) {
            log.error("查询区域统计失败: zone={}", zone, e);
            return createStatsMap(0.0, 0.0, 0);
        }
    }

    private Map<String, Object> createStatsMap(double avgCpuTemp, double avgMemoryUsage, int dataPoints) {
        Map<String, Object> result = new HashMap<>();
        result.put("avgCpuTemp", avgCpuTemp);
        result.put("avgMemoryUsage", avgMemoryUsage);
        result.put("dataPoints", dataPoints);
        return result;
    }

    private List<DeviceStatus> executeQuery(String flux) {
        try {
            QueryApi queryApi = influxDBClient.getQueryApi();
            List<FluxTable> tables = queryApi.query(flux, influxOrg);
            List<DeviceStatus> results = new ArrayList<>();

            for (FluxTable table : tables) {
                for (FluxRecord record : table.getRecords()) {
                    try {
                        DeviceStatus status = DeviceStatus.builder()
                                .deviceId(record.getValueByKey("deviceId").toString())
                                .zone(RoomZone.valueOf(record.getValueByKey("zone").toString()))
                                .cpuTemp(((Number) record.getValueByKey("cpuTemp")).doubleValue())
                                .memoryUsage(((Number) record.getValueByKey("memoryUsage")).doubleValue())
                                .timestamp(record.getTime())
                                .build();
                        results.add(status);
                    } catch (Exception e) {
                        log.warn("解析记录失败: {}", record);
                    }
                }
            }

            return results;
        } catch (Exception e) {
            log.error("执行InfluxDB查询失败", e);
            return Collections.emptyList();
        }
    }

    public List<Map<String, Object>> queryHeatmapData(int minutes) {
        if (!influxEnabled) {
            return generateEmptyHeatmapData();
        }

        List<Map<String, Object>> result = new ArrayList<>();

        for (RoomZone zone : RoomZone.values()) {
            String flux = String.format(
                    "from(bucket: \"%s\") " +
                            "|> range(start: -%dm) " +
                            "|> filter(fn: (r) => r._measurement == \"device_status\" and r.zone == \"%s\") " +
                            "|> aggregateWindow(every: 1m, fn: mean, createEmpty: false) " +
                            "|> pivot(rowKey:[\"_time\"], columnKey: [\"_field\"], valueColumn: \"_value\") " +
                            "|> keep(columns: [\"_time\", \"cpuTemp\", \"memoryUsage\"])",
                    bucket, minutes, zone.name());

            try {
                QueryApi queryApi = influxDBClient.getQueryApi();
                List<FluxTable> tables = queryApi.query(flux, influxOrg);

                for (FluxTable table : tables) {
                    for (FluxRecord record : table.getRecords()) {
                        Map<String, Object> point = new HashMap<>();
                        point.put("zone", zone.name());
                        point.put("timestamp", record.getTime().toString());

                        Object cpuTemp = record.getValueByKey("cpuTemp");
                        Object memoryUsage = record.getValueByKey("memoryUsage");

                        if (cpuTemp != null) {
                            point.put("cpuTemp", ((Number) cpuTemp).doubleValue());
                        }
                        if (memoryUsage != null) {
                            point.put("memoryUsage", ((Number) memoryUsage).doubleValue());
                        }

                        double loadScore = calculateLoadScore(
                                cpuTemp != null ? ((Number) cpuTemp).doubleValue() : 0,
                                memoryUsage != null ? ((Number) memoryUsage).doubleValue() : 0
                        );
                        point.put("loadScore", Math.round(loadScore * 100.0) / 100.0);

                        result.add(point);
                    }
                }
            } catch (Exception e) {
                log.error("查询热力图数据失败: zone={}", zone, e);
            }
        }

        return result;
    }

    private List<Map<String, Object>> generateEmptyHeatmapData() {
        List<Map<String, Object>> result = new ArrayList<>();
        Instant now = Instant.now();

        for (RoomZone zone : RoomZone.values()) {
            for (int i = 60; i >= 0; i--) {
                Map<String, Object> point = new HashMap<>();
                point.put("zone", zone.name());
                point.put("timestamp", now.minus(i, ChronoUnit.MINUTES).toString());
                point.put("cpuTemp", 0);
                point.put("memoryUsage", 0);
                point.put("loadScore", 0);
                result.add(point);
            }
        }

        return result;
    }

    private double calculateLoadScore(double cpuTemp, double memoryUsage) {
        double tempScore = Math.min(cpuTemp / 100.0, 1.0);
        double memoryScore = memoryUsage / 100.0;
        return (tempScore * 0.6 + memoryScore * 0.4) * 100;
    }

    public boolean isInfluxEnabled() {
        return influxEnabled;
    }
}
