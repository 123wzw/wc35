package com.iot.monitor.service;

import com.iot.monitor.dto.CreateStrategyRequestDTO;
import com.iot.monitor.strategy.StrategyStatus;
import com.iot.monitor.strategy.TriggerStrategy;
import com.iot.monitor.strategy.StrategyTriggerLog;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class StrategyService {

    private final Map<String, TriggerStrategy> strategies = new ConcurrentHashMap<>();
    private final List<StrategyTriggerLog> triggerLogs = Collections.synchronizedList(new ArrayList<>());

    public StrategyService() {
    }

    @PostConstruct
    public void init() {
        initializeDefaultStrategies();
        log.info("策略服务初始化完成，共 {} 条策略", strategies.size());
    }

    public TriggerStrategy createStrategy(CreateStrategyRequestDTO request) {
        String id = "STRAT_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8);

        TriggerStrategy strategy = TriggerStrategy.builder()
                .id(id)
                .name(request.getName())
                .description(request.getDescription())
                .zone(request.getZone())
                .metricType(request.getMetricType())
                .operator(request.getOperator())
                .threshold(request.getThreshold())
                .durationSeconds(request.getDurationSeconds())
                .actionCommand(request.getActionCommand())
                .actionAllDevices(request.isActionAllDevices())
                .status(request.isEnabled() ? StrategyStatus.ENABLED : StrategyStatus.DISABLED)
                .cooldownSeconds(request.getCooldownSeconds() > 0 ? request.getCooldownSeconds() : 300)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .lastTriggeredAt(null)
                .triggerCount(0)
                .build();

        strategies.put(id, strategy);
        log.info("创建策略: id={}, name={}, zone={}, metric={}, threshold={}",
                id, request.getName(), request.getZone(), request.getMetricType(), request.getThreshold());

        return strategy;
    }

    public TriggerStrategy updateStrategy(String id, CreateStrategyRequestDTO request) {
        TriggerStrategy strategy = strategies.get(id);
        if (strategy == null) {
            return null;
        }

        strategy.setName(request.getName());
        strategy.setDescription(request.getDescription());
        strategy.setZone(request.getZone());
        strategy.setMetricType(request.getMetricType());
        strategy.setOperator(request.getOperator());
        strategy.setThreshold(request.getThreshold());
        strategy.setDurationSeconds(request.getDurationSeconds());
        strategy.setActionCommand(request.getActionCommand());
        strategy.setActionAllDevices(request.isActionAllDevices());
        strategy.setCooldownSeconds(request.getCooldownSeconds() > 0 ? request.getCooldownSeconds() : 300);
        strategy.setStatus(request.isEnabled() ? StrategyStatus.ENABLED : StrategyStatus.DISABLED);
        strategy.setUpdatedAt(Instant.now());

        log.info("更新策略: id={}, name={}", id, request.getName());
        return strategy;
    }

    public boolean deleteStrategy(String id) {
        TriggerStrategy removed = strategies.remove(id);
        if (removed != null) {
            log.info("删除策略: id={}, name={}", id, removed.getName());
            return true;
        }
        return false;
    }

    public TriggerStrategy getStrategy(String id) {
        return strategies.get(id);
    }

    public List<TriggerStrategy> getAllStrategies() {
        return new ArrayList<>(strategies.values());
    }

    public List<TriggerStrategy> getEnabledStrategies() {
        return strategies.values().stream()
                .filter(s -> s.getStatus() == StrategyStatus.ENABLED)
                .collect(Collectors.toList());
    }

    public TriggerStrategy toggleStrategy(String id, boolean enabled) {
        TriggerStrategy strategy = strategies.get(id);
        if (strategy == null) {
            return null;
        }

        strategy.setStatus(enabled ? StrategyStatus.ENABLED : StrategyStatus.DISABLED);
        strategy.setUpdatedAt(Instant.now());
        log.info("切换策略状态: id={}, enabled={}", id, enabled);
        return strategy;
    }

    public void recordTrigger(StrategyTriggerLog triggerLog) {
        triggerLogs.add(triggerLog);

        TriggerStrategy strategy = strategies.get(triggerLog.getStrategyId());
        if (strategy != null) {
            strategy.setTriggerCount(strategy.getTriggerCount() + 1);
            strategy.setLastTriggeredAt(triggerLog.getTriggeredAt());
            strategy.setStatus(StrategyStatus.COOLDOWN);
        }

        if (triggerLogs.size() > 1000) {
            triggerLogs.subList(0, triggerLogs.size() - 1000).clear();
        }
    }

    public void updateStrategyStatus(String id, StrategyStatus status) {
        TriggerStrategy strategy = strategies.get(id);
        if (strategy != null) {
            strategy.setStatus(status);
        }
    }

    public List<StrategyTriggerLog> getTriggerLogs(String strategyId, int limit) {
        List<StrategyTriggerLog> logs = new ArrayList<>();
        synchronized (triggerLogs) {
            for (int i = triggerLogs.size() - 1; i >= 0 && logs.size() < limit; i--) {
                StrategyTriggerLog log = triggerLogs.get(i);
                if (strategyId == null || strategyId.equals(log.getStrategyId())) {
                    logs.add(log);
                }
            }
        }
        return logs;
    }

    public void initializeDefaultStrategies() {
        CreateStrategyRequestDTO strategy1 = CreateStrategyRequestDTO.builder()
                .name("B机房内存过载清理")
                .description("当B机房所有设备平均内存 > 90% 持续60秒时，自动触发清理缓存命令")
                .zone(com.iot.monitor.model.RoomZone.ZONE_B)
                .metricType(com.iot.monitor.strategy.StrategyMetricType.AVG_MEMORY_USAGE)
                .operator(com.iot.monitor.strategy.StrategyOperator.GREATER_THAN)
                .threshold(90.0)
                .durationSeconds(60)
                .actionCommand("CLEAR_CACHE")
                .actionAllDevices(true)
                .cooldownSeconds(300)
                .enabled(true)
                .build();
        createStrategy(strategy1);

        CreateStrategyRequestDTO strategy2 = CreateStrategyRequestDTO.builder()
                .name("A机房CPU高温告警")
                .description("当A机房平均CPU温度 > 85°C 持续30秒时，自动触发自检命令")
                .zone(com.iot.monitor.model.RoomZone.ZONE_A)
                .metricType(com.iot.monitor.strategy.StrategyMetricType.AVG_CPU_TEMP)
                .operator(com.iot.monitor.strategy.StrategyOperator.GREATER_THAN)
                .threshold(85.0)
                .durationSeconds(30)
                .actionCommand("SELF_CHECK")
                .actionAllDevices(false)
                .cooldownSeconds(180)
                .enabled(true)
                .build();
        createStrategy(strategy2);
    }
}
