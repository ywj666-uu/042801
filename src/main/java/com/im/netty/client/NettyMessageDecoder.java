package com.im.netty.client;

import com.im.common.Message;
import com.im.netty.codec.JsonMessageCodec;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;

import java.util.List;

public class NettyMessageDecoder extends ByteToMessageDecoder {
    
    private static final int MAGIC_NUMBER = 0x12345678;
    private static final int VERSION = 1;
    private static final int HEADER_LENGTH = 9;
    
    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) throws Exception {
        if (in.readableBytes() < HEADER_LENGTH) {
            return;
        }
        
        in.markReaderIndex();
        
        int magic = in.readInt();
        if (magic != MAGIC_NUMBER) {
            System.err.println("Invalid magic number: " + magic);
            ctx.close();
            return;
        }
        
        byte version = in.readByte();
        if (version != VERSION) {
            System.err.println("Unsupported version: " + version);
            ctx.close();
            return;
        }
        
        int bodyLength = in.readInt();
        if (in.readableBytes() < bodyLength) {
            in.resetReaderIndex();
            return;
        }
        
        byte[] body = new byte[bodyLength];
        in.readBytes(body);
        
        Message message = JsonMessageCodec.decode(body);
        if (message != null) {
            out.add(message);
        }
    }
}
