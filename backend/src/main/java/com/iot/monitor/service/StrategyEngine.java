package com.iot.monitor.service;

import com.iot.monitor.dto.CommandResponseDTO;
import com.iot.monitor.model.Device;
import com.iot.monitor.model.RoomZone;
import com.iot.monitor.strategy.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class StrategyEngine {

    private final StrategyService strategyService;
    private final DeviceService deviceService;
    private final InfluxDBService influxDBService;
    private final CommandService commandService;

    private final Map<String, Instant> conditionStartTimes = new ConcurrentHashMap<>();
    private final Map<String, Double> lastMetricValues = new ConcurrentHashMap<>();

    public StrategyEngine(StrategyService strategyService, DeviceService deviceService,
                          InfluxDBService influxDBService, CommandService commandService) {
        this.strategyService = strategyService;
        this.deviceService = deviceService;
        this.influxDBService = influxDBService;
        this.commandService = commandService;
    }

    @Scheduled(fixedRate = 10000)
    public void evaluateAllStrategies() {
        List<TriggerStrategy> strategies = strategyService.getAllStrategies();

        for (TriggerStrategy strategy : strategies) {
            if (strategy.getStatus() == StrategyStatus.DISABLED) {
                continue;
            }

            try {
                evaluateStrategy(strategy);
            } catch (Exception e) {
                log.error("评估策略失败: id={}, name={}", strategy.getId(), strategy.getName(), e);
            }
        }
    }

    private void evaluateStrategy(TriggerStrategy strategy) {
        String strategyId = strategy.getId();

        if (strategy.getStatus() == StrategyStatus.COOLDOWN) {
            if (strategy.getLastTriggeredAt() != null) {
                long elapsed = Instant.now().getEpochSecond() - strategy.getLastTriggeredAt().getEpochSecond();
                if (elapsed >= strategy.getCooldownSeconds()) {
                    strategyService.updateStrategyStatus(strategyId, StrategyStatus.ENABLED);
                    log.info("策略冷却结束，重新启用: id={}, name={}", strategyId, strategy.getName());
                } else {
                    return;
                }
            } else {
                strategyService.updateStrategyStatus(strategyId, StrategyStatus.ENABLED);
            }
        }

        double metricValue = calculateMetric(strategy);
        lastMetricValues.put(strategyId, metricValue);

        boolean conditionMet = checkCondition(strategy, metricValue);

        if (conditionMet) {
            Instant startTime = conditionStartTimes.get(strategyId);
            if (startTime == null) {
                conditionStartTimes.put(strategyId, Instant.now());
                log.debug("策略条件开始满足: id={}, name={}, value={}", strategyId, strategy.getName(), metricValue);
            } else {
                long duration = Instant.now().getEpochSecond() - startTime.getEpochSecond();
                if (duration >= strategy.getDurationSeconds()) {
                    triggerStrategy(strategy, metricValue);
                    conditionStartTimes.remove(strategyId);
                }
            }
        } else {
            if (conditionStartTimes.containsKey(strategyId)) {
                conditionStartTimes.remove(strategyId);
                log.debug("策略条件不再满足，重置计时器: id={}, name={}", strategyId, strategy.getName());
            }
        }
    }

    private double calculateMetric(TriggerStrategy strategy) {
        RoomZone zone = strategy.getZone();
        StrategyMetricType metricType = strategy.getMetricType();

        if (influxDBService.isInfluxEnabled()) {
            return calculateMetricFromInfluxDB(strategy);
        } else {
            return calculateMetricFromMemory(zone, metricType);
        }
    }

    private double calculateMetricFromInfluxDB(TriggerStrategy strategy) {
        try {
            Map<String, Object> stats = influxDBService.queryZoneStats(
                    strategy.getZone(),
                    Math.max(strategy.getDurationSeconds() / 60 + 1, 5)
            );

            StrategyMetricType metricType = strategy.getMetricType();
            switch (metricType) {
                case AVG_CPU_TEMP:
                    return ((Number) stats.getOrDefault("avgCpuTemp", 0.0)).doubleValue();
                case AVG_MEMORY_USAGE:
                    return ((Number) stats.getOrDefault("avgMemoryUsage", 0.0)).doubleValue();
                case MAX_CPU_TEMP:
                    return ((Number) stats.getOrDefault("avgCpuTemp", 0.0)).doubleValue() * 1.1;
                case MAX_MEMORY_USAGE:
                    return ((Number) stats.getOrDefault("avgMemoryUsage", 0.0)).doubleValue() * 1.1;
                default:
                    return 0.0;
            }
        } catch (Exception e) {
            log.warn("从InfluxDB计算指标失败，回退到内存模式: {}", e.getMessage());
            return calculateMetricFromMemory(strategy.getZone(), strategy.getMetricType());
        }
    }

    private double calculateMetricFromMemory(RoomZone zone, StrategyMetricType metricType) {
        List<Device> devices = deviceService.getDevicesByZone(zone).stream()
                .filter(Device::isOnline)
                .collect(Collectors.toList());

        if (devices.isEmpty()) {
            return 0.0;
        }

        switch (metricType) {
            case AVG_CPU_TEMP:
                return devices.stream().mapToDouble(Device::getCpuTemp).average().orElse(0.0);
            case AVG_MEMORY_USAGE:
                return devices.stream().mapToDouble(Device::getMemoryUsage).average().orElse(0.0);
            case MAX_CPU_TEMP:
                return devices.stream().mapToDouble(Device::getCpuTemp).max().orElse(0.0);
            case MAX_MEMORY_USAGE:
                return devices.stream().mapToDouble(Device::getMemoryUsage).max().orElse(0.0);
            case ONLINE_RATIO:
                long total = deviceService.getDevicesByZone(zone).size();
                return total > 0 ? (devices.size() * 100.0 / total) : 0.0;
            default:
                return 0.0;
        }
    }

    private boolean checkCondition(TriggerStrategy strategy, double value) {
        StrategyOperator op = strategy.getOperator();
        double threshold = strategy.getThreshold();

        switch (op) {
            case GREATER_THAN:
                return value > threshold;
            case LESS_THAN:
                return value < threshold;
            case GREATER_OR_EQUAL:
                return value >= threshold;
            case LESS_OR_EQUAL:
                return value <= threshold;
            case EQUAL:
                return Math.abs(value - threshold) < 0.001;
            case NOT_EQUAL:
                return Math.abs(value - threshold) >= 0.001;
            default:
                return false;
        }
    }

    private void triggerStrategy(TriggerStrategy strategy, double metricValue) {
        log.warn("策略触发! id={}, name={}, metric={}, value={}, threshold={}, op={}",
                strategy.getId(), strategy.getName(), strategy.getMetricType(),
                metricValue, strategy.getThreshold(), strategy.getOperator());

        long startTime = System.currentTimeMillis();
        boolean actionSuccess = false;
        String actionResult = "";

        try {
            String command = strategy.getActionCommand();

            if (strategy.isActionAllDevices()) {
                List<Device> devices = deviceService.getDevicesByZone(strategy.getZone());
                int successCount = 0;
                int failCount = 0;

                for (Device device : devices) {
                    if (deviceService.isDeviceOnline(device.getDeviceId())) {
                        try {
                            CommandResponseDTO response = commandService.sendCustomCommand(
                                    device.getDeviceId(), command);
                            if (response.isSuccess()) {
                                successCount++;
                            } else {
                                failCount++;
                            }
                        } catch (Exception e) {
                            failCount++;
                        }
                    }
                }

                actionSuccess = successCount > 0;
                actionResult = String.format("批量下发命令: 成功%d台, 失败%d台, 总计%d台",
                        successCount, failCount, devices.size());

            } else {
                List<Device> devices = deviceService.getDevicesByZone(strategy.getZone());
                Device target = devices.stream()
                        .filter(Device::isOnline)
                        .findFirst()
                        .orElse(null);

                if (target != null) {
                    CommandResponseDTO response = commandService.sendCustomCommand(
                            target.getDeviceId(), command);
                    actionSuccess = response.isSuccess();
                    actionResult = response.getResult();
                } else {
                    actionSuccess = false;
                    actionResult = "没有在线设备可执行命令";
                }
            }

        } catch (Exception e) {
            log.error("策略动作执行异常: strategyId={}", strategy.getId(), e);
            actionSuccess = false;
            actionResult = "执行异常: " + e.getMessage();
        }

        long executionTime = System.currentTimeMillis() - startTime;

        StrategyTriggerLog triggerLog = StrategyTriggerLog.builder()
                .id("LOG_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 6))
                .strategyId(strategy.getId())
                .strategyName(strategy.getName())
                .metricType(strategy.getMetricType().name())
                .metricValue(metricValue)
                .threshold(strategy.getThreshold())
                .operator(strategy.getOperator().name())
                .actionCommand(strategy.getActionCommand())
                .actionSuccess(actionSuccess)
                .actionResult(actionResult)
                .triggeredAt(Instant.now())
                .executionTimeMs(executionTime)
                .build();

        strategyService.recordTrigger(triggerLog);

        log.info("策略动作执行完成: id={}, success={}, time={}ms, result={}",
                strategy.getId(), actionSuccess, executionTime, actionResult);
    }

    public Map<String, Object> getStrategyRuntimeStatus(String strategyId) {
        Map<String, Object> status = new HashMap<>();
        status.put("lastMetricValue", lastMetricValues.get(strategyId));
        status.put("conditionStartTime", conditionStartTimes.get(strategyId));

        TriggerStrategy strategy = strategyService.getStrategy(strategyId);
        if (strategy != null) {
            Instant startTime = conditionStartTimes.get(strategyId);
            if (startTime != null) {
                long elapsed = Instant.now().getEpochSecond() - startTime.getEpochSecond();
                status.put("elapsedSeconds", elapsed);
                status.put("remainingSeconds", Math.max(0, strategy.getDurationSeconds() - elapsed));
                status.put("progressPercent", Math.min(100, (elapsed * 100.0 / strategy.getDurationSeconds())));
            } else {
                status.put("elapsedSeconds", 0);
                status.put("remainingSeconds", strategy.getDurationSeconds());
                status.put("progressPercent", 0);
            }
        }

        return status;
    }
}
