package com.iot.monitor.strategy;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StrategyTriggerLog {

    private String id;

    private String strategyId;

    private String strategyName;

    private String metricType;

    private double metricValue;

    private double threshold;

    private String operator;

    private String actionCommand;

    private boolean actionSuccess;

    private String actionResult;

    private Instant triggeredAt;

    private long executionTimeMs;
}
