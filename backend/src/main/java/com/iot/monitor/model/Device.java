package com.iot.monitor.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Device {
    private String deviceId;
    private RoomZone zone;
    private boolean online;
    private Instant lastHeartbeat;
    private Instant registeredAt;
    private double cpuTemp;
    private double memoryUsage;
}
