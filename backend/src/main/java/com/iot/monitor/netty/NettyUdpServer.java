package com.iot.monitor.netty;

import com.iot.monitor.reactor.HeartbeatStreamProcessor;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioDatagramChannel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;

@Slf4j
@Component
public class NettyUdpServer {

    @Value("${netty.udp.port:9090}")
    private int port;

    @Value("${netty.udp.threads:4}")
    private int workerThreads;

    @Value("${netty.udp.so_rcvbuf:26214400}")
    private int soRcvBuf;

    private final HeartbeatStreamProcessor streamProcessor;

    private EventLoopGroup bossGroup;
    private Channel channel;
    private volatile boolean running = false;

    public NettyUdpServer(HeartbeatStreamProcessor streamProcessor) {
        this.streamProcessor = streamProcessor;
    }

    @PostConstruct
    public void start() {
        try {
            bossGroup = new NioEventLoopGroup(workerThreads);

            Bootstrap bootstrap = new Bootstrap();
            bootstrap.group(bossGroup)
                    .channel(NioDatagramChannel.class)
                    .option(ChannelOption.SO_BROADCAST, false)
                    .option(ChannelOption.SO_REUSEADDR, true)
                    .option(ChannelOption.SO_RCVBUF, soRcvBuf)
                    .handler(new UdpChannelInitializer(streamProcessor));

            channel = bootstrap.bind(port).sync().channel();
            running = true;
            log.info("Netty UDP 服务器已启动，监听端口: {}, 工作线程: {}, 接收缓冲区: {} bytes",
                    port, workerThreads, soRcvBuf);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Netty UDP 服务器启动被中断", e);
        } catch (Exception e) {
            log.error("Netty UDP 服务器启动失败", e);
        }
    }

    @PreDestroy
    public void stop() {
        running = false;
        if (channel != null) {
            channel.close();
        }
        if (bossGroup != null) {
            bossGroup.shutdownGracefully();
        }
        log.info("Netty UDP 服务器已停止");
    }

    public boolean isRunning() {
        return running;
    }

    public int getPort() {
        return port;
    }
}
