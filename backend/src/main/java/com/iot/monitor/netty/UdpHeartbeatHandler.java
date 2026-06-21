package com.iot.monitor.netty;

import com.iot.monitor.model.DeviceHeartbeat;
import com.iot.monitor.reactor.HeartbeatStreamProcessor;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.atomic.AtomicLong;

@Slf4j
public class UdpHeartbeatHandler extends SimpleChannelInboundHandler<DeviceHeartbeat> {

    private final HeartbeatStreamProcessor streamProcessor;
    private final AtomicLong receivedCount = new AtomicLong(0);
    private final AtomicLong errorCount = new AtomicLong(0);

    public UdpHeartbeatHandler(HeartbeatStreamProcessor streamProcessor) {
        this.streamProcessor = streamProcessor;
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, DeviceHeartbeat heartbeat) throws Exception {
        streamProcessor.publish(heartbeat);

        long count = receivedCount.incrementAndGet();
        if (count % 10000 == 0) {
            log.info("已接收 {} 条UDP心跳, 错误: {}", count, errorCount.get());
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        errorCount.incrementAndGet();
        if (log.isDebugEnabled()) {
            log.debug("UDP处理异常", cause);
        }
    }

    public long getReceivedCount() {
        return receivedCount.get();
    }

    public long getErrorCount() {
        return errorCount.get();
    }
}
