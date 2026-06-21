package com.iot.monitor.dto;

import com.iot.monitor.model.RoomZone;
import com.iot.monitor.strategy.StrategyMetricType;
import com.iot.monitor.strategy.StrategyOperator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Positive;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateStrategyRequestDTO {

    @NotBlank(message = "策略名称不能为空")
    private String name;

    private String description;

    @NotNull(message = "机房不能为空")
    private RoomZone zone;

    @NotNull(message = "指标类型不能为空")
    private StrategyMetricType metricType;

    @NotNull(message = "比较运算符不能为空")
    private StrategyOperator operator;

    @NotNull(message = "阈值不能为空")
    private Double threshold;

    @Positive(message = "持续时间必须为正")
    private int durationSeconds;

    @NotBlank(message = "执行命令不能为空")
    private String actionCommand;

    private boolean actionAllDevices;

    private int cooldownSeconds;

    private boolean enabled;
}
