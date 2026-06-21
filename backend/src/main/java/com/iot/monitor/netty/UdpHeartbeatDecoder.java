package com.iot.monitor.netty;

import com.iot.monitor.model.DeviceHeartbeat;
import com.iot.monitor.model.RoomZone;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.socket.DatagramPacket;
import io.netty.handler.codec.MessageToMessageDecoder;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.List;

@Slf4j
public class UdpHeartbeatDecoder extends MessageToMessageDecoder<DatagramPacket> {

    @Override
    protected void decode(ChannelHandlerContext ctx, DatagramPacket packet, List<Object> out) throws Exception {
        ByteBuf buf = packet.content();

        if (buf.readableBytes() < DeviceHeartbeat.HEADER_SIZE) {
            log.debug("数据包过小，丢弃: {} bytes", buf.readableBytes());
            return;
        }

        try {
            short magic = buf.readShort();
            if (magic != DeviceHeartbeat.MAGIC) {
                log.debug("魔数不匹配，丢弃: 0x{}", Integer.toHexString(magic));
                return;
            }

            byte version = buf.readByte();
            if (version != DeviceHeartbeat.VERSION) {
                log.debug("版本不匹配，丢弃: {}", version);
                return;
            }

            byte deviceIdLen = buf.readByte();
            if (deviceIdLen <= 0 || buf.readableBytes() < deviceIdLen + 1 + 4 + 4 + 8) {
                log.debug("设备ID长度无效或数据包不完整，丢弃");
                return;
            }

            byte[] deviceIdBytes = new byte[deviceIdLen];
            buf.readBytes(deviceIdBytes);
            String deviceId = new String(deviceIdBytes, "UTF-8");

            byte zoneCode = buf.readByte();
            RoomZone zone = zoneCode == 0 ? RoomZone.ZONE_A : RoomZone.ZONE_B;

            float cpuTemp = buf.readFloat();
            float memoryUsage = buf.readFloat();
            long timestampMs = buf.readLong();

            DeviceHeartbeat heartbeat = DeviceHeartbeat.builder()
                    .deviceId(deviceId)
                    .zone(zone)
                    .cpuTemp(cpuTemp)
                    .memoryUsage(memoryUsage)
                    .timestamp(timestampMs > 0 ? Instant.ofEpochMilli(timestampMs) : Instant.now())
                    .build();

            out.add(heartbeat);

        } catch (Exception e) {
            log.warn("解码UDP心跳包失败", e);
        }
    }
}
