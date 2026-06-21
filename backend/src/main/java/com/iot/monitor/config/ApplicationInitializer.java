package com.iot.monitor.config;

import com.iot.monitor.service.DeviceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class ApplicationInitializer implements CommandLineRunner {

    private final DeviceService deviceService;

    @Value("${simulation.device-count:2000}")
    private int deviceCount;

    public ApplicationInitializer(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @Override
    public void run(String... args) {
        log.info("开始初始化IoT监控系统...");

        deviceService.initializeMockDevices(deviceCount);

        log.info("IoT监控系统初始化完成，共注册 {} 个设备", deviceCount);
        log.info("API文档: http://localhost:8080/api/");
        log.info("WebSocket端点: ws://localhost:8080/ws/device");
    }

    @Scheduled(fixedRate = 30000)
    public void scheduledHealthCheck() {
        log.debug("执行定时设备健康检查...");
        deviceService.checkDeviceHealth();
        log.debug("健康检查完成，在线设备: {}/{}",
                deviceService.getOnlineDeviceCount(),
                deviceService.getTotalDeviceCount());
    }
}
