package com.iot.monitor.model;

import com.influxdb.annotations.Column;
import com.influxdb.annotations.Measurement;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Measurement(name = "device_status")
public class DeviceStatus {

    @Column(tag = true)
    private String deviceId;

    @Column(tag = true)
    private RoomZone zone;

    @Column
    private double cpuTemp;

    @Column
    private double memoryUsage;

    @Column(timestamp = true)
    private Instant timestamp;
}
