package com.iot.monitor.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeviceReportDTO {

    @NotBlank(message = "设备ID不能为空")
    private String deviceId;

    @NotNull(message = "CPU温度不能为空")
    private Double cpuTemp;

    @NotNull(message = "内存占用不能为空")
    private Double memoryUsage;
}
