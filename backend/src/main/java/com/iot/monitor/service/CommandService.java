package com.iot.monitor.service;

import com.iot.monitor.dto.CommandResponseDTO;
import com.iot.monitor.websocket.DeviceWebSocketHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class CommandService {

    private final DeviceWebSocketHandler webSocketHandler;
    private final DeviceService deviceService;
    private final Map<String, CommandResponseDTO> commandHistory = new ConcurrentHashMap<>();

    public CommandService(DeviceWebSocketHandler webSocketHandler, DeviceService deviceService) {
        this.webSocketHandler = webSocketHandler;
        this.deviceService = deviceService;
    }

    public CommandResponseDTO sendSelfCheckCommand(String deviceId) {
        log.info("向设备 {} 发送自检命令", deviceId);

        if (!deviceService.isDeviceExists(deviceId)) {
            log.warn("设备 {} 不存在，无法发送自检命令", deviceId);
            CommandResponseDTO response = CommandResponseDTO.builder()
                    .deviceId(deviceId)
                    .commandType("SELF_CHECK")
                    .success(false)
                    .status(CommandResponseDTO.STATUS_DEVICE_UNREACHABLE)
                    .result("设备不存在")
                    .executionTimeMs(0)
                    .timestamp(java.time.Instant.now())
                    .build();
            commandHistory.put(deviceId + "_" + System.currentTimeMillis(), response);
            return response;
        }

        boolean isOnline = deviceService.isDeviceOnline(deviceId)
                || webSocketHandler.isDeviceOnline(deviceId);

        if (!isOnline) {
            log.warn("设备 {} 离线（不可达），自检命令未发送", deviceId);
            CommandResponseDTO response = CommandResponseDTO.builder()
                    .deviceId(deviceId)
                    .commandType("SELF_CHECK")
                    .success(false)
                    .status(CommandResponseDTO.STATUS_DEVICE_UNREACHABLE)
                    .result("设备不可达（离线状态）")
                    .executionTimeMs(0)
                    .timestamp(java.time.Instant.now())
                    .build();
            commandHistory.put(deviceId + "_" + System.currentTimeMillis(), response);
            return response;
        }

        long startTime = System.currentTimeMillis();
        CommandResponseDTO response;

        try {
            response = webSocketHandler.sendCommand(deviceId, "SELF_CHECK", 30000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("发送自检命令被中断: deviceId={}", deviceId, e);
            response = CommandResponseDTO.builder()
                    .deviceId(deviceId)
                    .commandType("SELF_CHECK")
                    .success(false)
                    .status(CommandResponseDTO.STATUS_ERROR)
                    .result("命令发送被中断")
                    .executionTimeMs(0)
                    .timestamp(java.time.Instant.now())
                    .build();
        } catch (Exception e) {
            log.error("发送自检命令异常: deviceId={}", deviceId, e);
            response = CommandResponseDTO.builder()
                    .deviceId(deviceId)
                    .commandType("SELF_CHECK")
                    .success(false)
                    .status(CommandResponseDTO.STATUS_ERROR)
                    .result("命令发送异常: " + e.getMessage())
                    .executionTimeMs(0)
                    .timestamp(java.time.Instant.now())
                    .build();
        }

        if (response.getDeviceId() == null) {
            response.setDeviceId(deviceId);
        }
        if (response.getStatus() == null) {
            if (response.isSuccess()) {
                response.setStatus(CommandResponseDTO.STATUS_SUCCESS);
            } else if (response.getResult() != null && response.getResult().contains("超时")) {
                response.setStatus(CommandResponseDTO.STATUS_TIMEOUT);
            } else if (response.getResult() != null && response.getResult().contains("不在线")) {
                response.setStatus(CommandResponseDTO.STATUS_DEVICE_OFFLINE);
            } else {
                response.setStatus(CommandResponseDTO.STATUS_ERROR);
            }
        }

        commandHistory.put(deviceId + "_" + startTime, response);

        log.info("设备 {} 自检命令执行完成，耗时: {}ms, 成功: {}, 状态: {}",
                deviceId, response.getExecutionTimeMs(), response.isSuccess(), response.getStatus());

        return response;
    }

    public CommandResponseDTO sendCustomCommand(String deviceId, String commandType) {
        log.info("向设备 {} 发送自定义命令: {}", deviceId, commandType);

        boolean isOnline = deviceService.isDeviceOnline(deviceId)
                || webSocketHandler.isDeviceOnline(deviceId);

        if (!isOnline) {
            log.warn("设备 {} 离线（不可达），自定义命令未发送: {}", deviceId, commandType);
            CommandResponseDTO response = CommandResponseDTO.builder()
                    .deviceId(deviceId)
                    .commandType(commandType)
                    .success(false)
                    .status(CommandResponseDTO.STATUS_DEVICE_UNREACHABLE)
                    .result("设备不可达（离线状态）")
                    .executionTimeMs(0)
                    .timestamp(java.time.Instant.now())
                    .build();
            commandHistory.put(deviceId + "_" + System.currentTimeMillis(), response);
            return response;
        }

        CommandResponseDTO response;

        try {
            response = webSocketHandler.sendCommand(deviceId, commandType, 30000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("发送自定义命令被中断: deviceId={}, commandType={}", deviceId, commandType, e);
            response = CommandResponseDTO.builder()
                    .deviceId(deviceId)
                    .commandType(commandType)
                    .success(false)
                    .status(CommandResponseDTO.STATUS_ERROR)
                    .result("命令发送被中断")
                    .executionTimeMs(0)
                    .timestamp(java.time.Instant.now())
                    .build();
        } catch (Exception e) {
            log.error("发送自定义命令异常: deviceId={}, commandType={}", deviceId, commandType, e);
            response = CommandResponseDTO.builder()
                    .deviceId(deviceId)
                    .commandType(commandType)
                    .success(false)
                    .status(CommandResponseDTO.STATUS_ERROR)
                    .result("命令发送异常: " + e.getMessage())
                    .executionTimeMs(0)
                    .timestamp(java.time.Instant.now())
                    .build();
        }

        if (response.getDeviceId() == null) {
            response.setDeviceId(deviceId);
        }
        if (response.getStatus() == null) {
            if (response.isSuccess()) {
                response.setStatus(CommandResponseDTO.STATUS_SUCCESS);
            } else if (response.getResult() != null && response.getResult().contains("超时")) {
                response.setStatus(CommandResponseDTO.STATUS_TIMEOUT);
            } else if (response.getResult() != null && response.getResult().contains("不在线")) {
                response.setStatus(CommandResponseDTO.STATUS_DEVICE_OFFLINE);
            } else {
                response.setStatus(CommandResponseDTO.STATUS_ERROR);
            }
        }

        commandHistory.put(deviceId + "_" + System.currentTimeMillis(), response);

        return response;
    }

    public Map<String, CommandResponseDTO> getCommandHistory() {
        return commandHistory;
    }
}
