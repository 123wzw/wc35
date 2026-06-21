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
public class DeviceHeartbeat {

    public static final short MAGIC = (short) 0x494F;
    public static final byte VERSION = 0x01;

    public static final int HEADER_SIZE = 2 + 1 + 1 + 1 + 4 + 4 + 8;

    private String deviceId;
    private RoomZone zone;
    private double cpuTemp;
    private double memoryUsage;
    private Instant timestamp;

    public static int calculatePacketSize(String deviceId) {
        return HEADER_SIZE + deviceId.length();
    }
}
