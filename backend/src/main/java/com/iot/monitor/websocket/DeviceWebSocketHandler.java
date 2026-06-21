package com.iot.monitor.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.iot.monitor.dto.CommandResponseDTO;
import com.iot.monitor.model.Device;
import com.iot.monitor.model.RoomZone;
import com.iot.monitor.service.DeviceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
@Component
public class DeviceWebSocketHandler extends TextWebSocketHandler {

    private final DeviceService deviceService;
    private final ObjectMapper objectMapper;

    @Value("${websocket.device-timeout:30000}")
    private long deviceTimeout;

    private final Map<String, WebSocketSession> deviceSessions = new ConcurrentHashMap<>();
    private final Map<String, PendingCommand> pendingCommands = new ConcurrentHashMap<>();

    public DeviceWebSocketHandler(DeviceService deviceService, ObjectMapper objectMapper) {
        this.deviceService = deviceService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String deviceId = getDeviceIdFromSession(session);
        String zoneParam = getZoneFromSession(session);

        if (deviceId == null || zoneParam == null) {
            session.close(CloseStatus.POLICY_VIOLATION.withReason("缺少deviceId或zone参数"));
            return;
        }

        RoomZone zone = RoomZone.valueOf(zoneParam);
        deviceSessions.put(deviceId, session);

        Device device = deviceService.registerDevice(deviceId, zone);
        log.info("设备连接成功: deviceId={}, zone={}", deviceId, zone);

        session.setTextMessageSizeLimit(1024 * 1024);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String deviceId = getDeviceIdFromSession(session);
        String payload = message.getPayload();

        log.debug("收到设备消息: deviceId={}, payload={}", deviceId, payload);

        try {
            Map<String, Object> msg = objectMapper.readValue(payload, Map.class);
            String type = (String) msg.get("type");

            if ("heartbeat".equals(type)) {
                handleHeartbeat(deviceId, msg);
            } else if ("command_response".equals(type)) {
                handleCommandResponse(deviceId, msg);
            } else if ("report".equals(type)) {
                handleDeviceReport(deviceId, msg);
            }
        } catch (Exception e) {
            log.error("处理设备消息失败: deviceId={}", deviceId, e);
        }
    }

    private void handleHeartbeat(String deviceId, Map<String, Object> msg) {
        deviceService.updateHeartbeat(deviceId);
        Map<String, Object> data = (Map<String, Object>) msg.get("data");
        if (data != null) {
            Double cpuTemp = ((Number) data.get("cpuTemp")).doubleValue();
            Double memoryUsage = ((Number) data.get("memoryUsage")).doubleValue();
            deviceService.updateDeviceStatus(deviceId, cpuTemp, memoryUsage);
        }
    }

    private void handleCommandResponse(String deviceId, Map<String, Object> msg) {
        Map<String, Object> data = (Map<String, Object>) msg.get("data");
        String commandId = (String) msg.get("commandId");

        PendingCommand pending = pendingCommands.remove(commandId);
        if (pending != null) {
            boolean success = (Boolean) data.getOrDefault("success", false);
            String result = (String) data.get("result");
            long executionTime = ((Number) data.getOrDefault("executionTimeMs", 0)).longValue();

            CommandResponseDTO response = CommandResponseDTO.builder()
                    .deviceId(deviceId)
                    .commandType(pending.commandType)
                    .success(success)
                    .result(result)
                    .executionTimeMs(executionTime)
                    .timestamp(Instant.now())
                    .build();

            pending.complete(response);
        }
    }

    private void handleDeviceReport(String deviceId, Map<String, Object> msg) {
        Map<String, Object> data = (Map<String, Object>) msg.get("data");
        Double cpuTemp = ((Number) data.get("cpuTemp")).doubleValue();
        Double memoryUsage = ((Number) data.get("memoryUsage")).doubleValue();

        deviceService.reportDeviceStatus(deviceId, cpuTemp, memoryUsage);
    }

    public CommandResponseDTO sendCommand(String deviceId, String commandType, long timeoutMs) throws InterruptedException {
        WebSocketSession session = deviceSessions.get(deviceId);
        if (session == null || !session.isOpen()) {
            return CommandResponseDTO.builder()
                    .deviceId(deviceId)
                    .commandType(commandType)
                    .success(false)
                    .result("设备不在线")
                    .executionTimeMs(0)
                    .timestamp(Instant.now())
                    .build();
        }

        String commandId = "cmd_" + System.currentTimeMillis() + "_" + deviceId;
        PendingCommand pending = new PendingCommand(commandId, commandType);
        pendingCommands.put(commandId, pending);

        try {
            Map<String, Object> commandMsg = new HashMap<>();
            commandMsg.put("type", "command");
            commandMsg.put("commandId", commandId);
            commandMsg.put("commandType", commandType);
            commandMsg.put("timestamp", Instant.now().toString());

            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(commandMsg)));

            return pending.waitForResult(timeoutMs);
        } catch (Exception e) {
            pendingCommands.remove(commandId);
            log.error("发送命令失败: deviceId={}, commandType={}", deviceId, commandType, e);
            return CommandResponseDTO.builder()
                    .deviceId(deviceId)
                    .commandType(commandType)
                    .success(false)
                    .result("发送命令失败: " + e.getMessage())
                    .executionTimeMs(0)
                    .timestamp(Instant.now())
                    .build();
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        String deviceId = getDeviceIdFromSession(session);
        if (deviceId != null) {
            deviceSessions.remove(deviceId);
            deviceService.markDeviceOffline(deviceId);
            log.info("设备断开连接: deviceId={}, status={}", deviceId, status);
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        String deviceId = getDeviceIdFromSession(session);
        log.error("WebSocket传输错误: deviceId={}", deviceId, exception);
    }

    private String getDeviceIdFromSession(WebSocketSession session) {
        String query = session.getUri().getQuery();
        if (query != null) {
            for (String param : query.split("&")) {
                String[] pair = param.split("=");
                if (pair.length == 2 && "deviceId".equals(pair[0])) {
                    return pair[1];
                }
            }
        }
        return null;
    }

    private String getZoneFromSession(WebSocketSession session) {
        String query = session.getUri().getQuery();
        if (query != null) {
            for (String param : query.split("&")) {
                String[] pair = param.split("=");
                if (pair.length == 2 && "zone".equals(pair[0])) {
                    return pair[1];
                }
            }
        }
        return null;
    }

    public boolean isDeviceOnline(String deviceId) {
        WebSocketSession session = deviceSessions.get(deviceId);
        return session != null && session.isOpen();
    }

    private static class PendingCommand {
        private final String commandId;
        private final String commandType;
        private final ReentrantLock lock = new ReentrantLock();
        private final Condition condition = lock.newCondition();
        private CommandResponseDTO response;
        private boolean completed = false;

        public PendingCommand(String commandId, String commandType) {
            this.commandId = commandId;
            this.commandType = commandType;
        }

        public void complete(CommandResponseDTO response) {
            lock.lock();
            try {
                this.response = response;
                this.completed = true;
                condition.signalAll();
            } finally {
                lock.unlock();
            }
        }

        public CommandResponseDTO waitForResult(long timeoutMs) throws InterruptedException {
            lock.lock();
            try {
                if (!completed) {
                    condition.await(timeoutMs, TimeUnit.MILLISECONDS);
                }
                if (!completed) {
                    return CommandResponseDTO.builder()
                            .commandType(commandType)
                            .success(false)
                            .result("命令执行超时")
                            .executionTimeMs(timeoutMs)
                            .timestamp(Instant.now())
                            .build();
                }
                return response;
            } finally {
                lock.unlock();
            }
        }
    }
}
