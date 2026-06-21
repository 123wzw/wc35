package com.iot.monitor.strategy;

import com.iot.monitor.model.RoomZone;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerStrategy {

    private String id;

    private String name;

    private String description;

    private RoomZone zone;

    private StrategyMetricType metricType;

    private StrategyOperator operator;

    private double threshold;

    private int durationSeconds;

    private String actionCommand;

    private boolean actionAllDevices;

    private StrategyStatus status;

    private int cooldownSeconds;

    private Instant createdAt;

    private Instant updatedAt;

    private Instant lastTriggeredAt;

    private int triggerCount;
}
