package com.iot.monitor.netty;

import com.iot.monitor.reactor.HeartbeatStreamProcessor;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.socket.nio.NioDatagramChannel;

public class UdpChannelInitializer extends ChannelInitializer<NioDatagramChannel> {

    private final HeartbeatStreamProcessor streamProcessor;

    public UdpChannelInitializer(HeartbeatStreamProcessor streamProcessor) {
        this.streamProcessor = streamProcessor;
    }

    @Override
    protected void initChannel(NioDatagramChannel ch) throws Exception {
        ch.pipeline()
                .addLast("decoder", new UdpHeartbeatDecoder())
                .addLast("handler", new UdpHeartbeatHandler(streamProcessor));
    }
}
