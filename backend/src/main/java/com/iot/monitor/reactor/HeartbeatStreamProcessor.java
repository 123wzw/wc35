package com.iot.monitor.reactor;

import com.influxdb.client.domain.WritePrecision;
import com.influxdb.client.write.Point;
import com.iot.monitor.config.InfluxDBConfig;
import com.iot.monitor.model.DeviceHeartbeat;
import com.iot.monitor.model.DeviceStatus;
import com.iot.monitor.model.RoomZone;
import com.iot.monitor.service.InfluxDBService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;
import reactor.core.scheduler.Schedulers;
import reactor.util.concurrent.Queues;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Component
public class HeartbeatStreamProcessor {

    private final Sinks.Many<DeviceHeartbeat> heartbeatSink;
    private final InfluxDBConfig influxDBConfig;
    private final InfluxDBService influxDBService;

    @Value("${influxdb.bucket}")
    private String bucket;

    @Value("${spring.application.name:iot-monitor}")
    private String appName;

    @Value("${reactor.batch.size:500}")
    private int batchSize;

    @Value("${reactor.batch.interval:100}")
    private int batchIntervalMs;

    private final AtomicBoolean influxEnabled = new AtomicBoolean(false);
    private final Map<String, com.iot.monitor.model.Device> deviceMemoryCache = new ConcurrentHashMap<>();

    public HeartbeatStreamProcessor(InfluxDBConfig influxDBConfig, InfluxDBService influxDBService) {
        this.influxDBConfig = influxDBConfig;
        this.influxDBService = influxDBService;
        this.heartbeatSink = Sinks.many().multicast().onBackpressureBuffer(Queues.SMALL_BUFFER_SIZE, false);
    }

    @PostConstruct
    public void init() {
        checkInfluxConnection();

        heartbeatSink.asFlux()
                .publishOn(Schedulers.parallel())
                .groupBy(h -> h.getZone())
                .flatMap(zoneFlux -> zoneFlux
                        .bufferTimeout(batchSize, Duration.ofMillis(batchIntervalMs))
                        .filter(batch -> !batch.isEmpty())
                        .flatMap(this::processBatch)
                        .onErrorContinue((e, obj) -> log.error("处理心跳数据批处理出错", e))
                )
                .subscribe(
                        count -> log.debug("批次处理完成，写入 {} 条记录", count),
                        error -> log.error("心跳数据流处理异常", error)
                );

        heartbeatSink.asFlux()
                .onBackpressureDrop(h -> log.debug("背压丢弃心跳: {}", h.getDeviceId()))
                .publishOn(Schedulers.single())
                .subscribe(this::updateDeviceStatusCache);

        log.info("Reactor心跳流处理器已启动, 批大小={}, 批间隔={}ms", batchSize, batchIntervalMs);
    }

    @PreDestroy
    public void shutdown() {
        heartbeatSink.emitComplete(Sinks.EmitFailureHandler.FAIL_FAST);
        log.info("Reactor心跳流处理器已关闭");
    }

    public void publish(DeviceHeartbeat heartbeat) {
        if (heartbeat == null || heartbeat.getDeviceId() == null) {
            return;
        }
        Sinks.EmitResult result = heartbeatSink.tryEmitNext(heartbeat);
        if (result.isFailure()) {
            log.debug("发布心跳失败: {} - {}", result, heartbeat.getDeviceId());
        }
    }

    private void checkInfluxConnection() {
        try {
            influxDBConfig.influxDBClient().ping();
            influxEnabled.set(true);
            log.info("InfluxDB连接成功，已启用时序数据写入");
        } catch (Exception e) {
            log.warn("InfluxDB连接失败，将仅使用内存模式: {}", e.getMessage());
            influxEnabled.set(false);
        }
    }

    private reactor.core.publisher.Mono<Long> processBatch(List<DeviceHeartbeat> batch) {
        return reactor.core.publisher.Mono.fromCallable(() -> {
            for (DeviceHeartbeat h : batch) {
                DeviceStatus status = DeviceStatus.builder()
                        .deviceId(h.getDeviceId())
                        .zone(h.getZone())
                        .cpuTemp(h.getCpuTemp())
                        .memoryUsage(h.getMemoryUsage())
                        .timestamp(h.getTimestamp())
                        .build();
                influxDBService.writeMemoryStatus(status);
            }

            if (influxEnabled.get()) {
                try {
                    List<Point> points = new ArrayList<>(batch.size());
                    for (DeviceHeartbeat h : batch) {
                        Point point = Point.measurement("device_status")
                                .addTag("deviceId", h.getDeviceId())
                                .addTag("zone", h.getZone().name())
                                .addField("cpuTemp", h.getCpuTemp())
                                .addField("memoryUsage", h.getMemoryUsage())
                                .time(h.getTimestamp().toEpochMilli(), WritePrecision.MS);
                        points.add(point);
                    }
                    influxDBConfig.influxDBClient().getWriteApiBlocking().writePoints(points);
                } catch (Exception e) {
                    log.warn("InfluxDB写入失败: {}", e.getMessage());
                }
            }
            return (long) batch.size();
        }).subscribeOn(Schedulers.boundedElastic());
    }

    private void updateDeviceStatusCache(DeviceHeartbeat heartbeat) {
        String deviceId = heartbeat.getDeviceId();
        com.iot.monitor.model.Device device = deviceMemoryCache.get(deviceId);
        if (device == null) {
            device = com.iot.monitor.model.Device.builder()
                    .deviceId(deviceId)
                    .zone(heartbeat.getZone())
                    .online(true)
                    .lastHeartbeat(heartbeat.getTimestamp())
                    .cpuTemp(heartbeat.getCpuTemp())
                    .memoryUsage(heartbeat.getMemoryUsage())
                    .build();
            deviceMemoryCache.put(deviceId, device);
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

    public Map<String, com.iot.monitor.model.Device> getDeviceCache() {
        return deviceMemoryCache;
    }

    public boolean isInfluxEnabled() {
        return influxEnabled.get();
    }
}
