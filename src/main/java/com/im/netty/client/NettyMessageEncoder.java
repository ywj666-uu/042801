package com.im.netty.client;

import com.im.common.Message;
import com.im.netty.codec.JsonMessageCodec;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToByteEncoder;

public class NettyMessageEncoder extends MessageToByteEncoder<Message> {
    
    private static final int MAGIC_NUMBER = 0x12345678;
    private static final int VERSION = 1;
    
    @Override
    protected void encode(ChannelHandlerContext ctx, Message message, ByteBuf out) throws Exception {
        byte[] body = JsonMessageCodec.encode(message);
        
        out.writeInt(MAGIC_NUMBER);
        out.writeByte(VERSION);
        out.writeInt(body.length);
        out.writeBytes(body);
    }
}
