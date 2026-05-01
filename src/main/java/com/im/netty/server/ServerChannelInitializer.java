package com.im.netty.server;

import com.im.netty.codec.MessageDecoder;
import com.im.netty.codec.MessageEncoder;
import com.im.netty.codec.PacketDecoder;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.timeout.IdleStateHandler;

import java.util.concurrent.TimeUnit;

public class ServerChannelInitializer extends ChannelInitializer<SocketChannel> {
    
    private static final int READ_IDLE_TIMEOUT = 60;
    private static final int WRITE_IDLE_TIMEOUT = 0;
    private static final int ALL_IDLE_TIMEOUT = 0;
    
    private final ServerHandler serverHandler;
    
    public ServerChannelInitializer(ServerHandler serverHandler) {
        this.serverHandler = serverHandler;
    }
    
    @Override
    protected void initChannel(SocketChannel ch) throws Exception {
        ChannelPipeline pipeline = ch.pipeline();
        
        pipeline.addLast("idleStateHandler", new IdleStateHandler(
            READ_IDLE_TIMEOUT, WRITE_IDLE_TIMEOUT, ALL_IDLE_TIMEOUT, TimeUnit.SECONDS));
        
        pipeline.addLast("packetDecoder", new PacketDecoder());
        pipeline.addLast("messageDecoder", new MessageDecoder());
        pipeline.addLast("messageEncoder", new MessageEncoder());
        pipeline.addLast("serverHandler", serverHandler);
    }
}
