package com.iot.monitor.dto;

import com.iot.monitor.model.RoomZone;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HeatmapDataDTO {
    private RoomZone zone;
    private double avgCpuTemp;
    private double avgMemoryUsage;
    private int deviceCount;
    private int onlineCount;
    private double loadScore;
}
