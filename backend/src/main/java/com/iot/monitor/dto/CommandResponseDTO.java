package com.iot.monitor.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommandResponseDTO {

    public static final String STATUS_SUCCESS = "SUCCESS";
    public static final String STATUS_DEVICE_OFFLINE = "DEVICE_OFFLINE";
    public static final String STATUS_DEVICE_UNREACHABLE = "DEVICE_UNREACHABLE";
    public static final String STATUS_TIMEOUT = "TIMEOUT";
    public static final String STATUS_ERROR = "ERROR";

    private String deviceId;
    private String commandType;
    private boolean success;
    private String status;
    private String result;
    private long executionTimeMs;
    private Instant timestamp;
}
