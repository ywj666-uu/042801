package com.im.netty.server;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PreDestroy;

@Component
public class NettyServer {
    
    @Value("${im.server.port:8888}")
    private int port;
    
    @Value("${im.server.boss-threads:1}")
    private int bossThreads;
    
    @Value("${im.server.worker-threads:0}")
    private int workerThreads;
    
    @Autowired
    private ServerHandler serverHandler;
    
    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private volatile boolean running = false;
    
    public void start() throws InterruptedException {
        if (running) {
            return;
        }
        
        bossGroup = new NioEventLoopGroup(bossThreads);
        workerGroup = new NioEventLoopGroup(workerThreads);
        
        try {
            ServerBootstrap bootstrap = new ServerBootstrap();
            bootstrap.group(bossGroup, workerGroup)
                     .channel(NioServerSocketChannel.class)
                     .option(ChannelOption.SO_BACKLOG, 128)
                     .childOption(ChannelOption.SO_KEEPALIVE, true)
                     .childOption(ChannelOption.TCP_NODELAY, true)
                     .childHandler(new ServerChannelInitializer(serverHandler));
            
            ChannelFuture future = bootstrap.bind(port).sync();
            running = true;
            
            System.out.println("========================================");
            System.out.println("  Netty IM Server Started Successfully");
            System.out.println("  Port: " + port);
            System.out.println("========================================");
            
            future.channel().closeFuture().sync();
            
        } finally {
            stop();
        }
    }
    
    @PreDestroy
    public void stop() {
        if (!running) {
            return;
        }
        
        running = false;
        System.out.println("Shutting down Netty IM Server...");
        
        if (workerGroup != null) {
            workerGroup.shutdownGracefully();
        }
        if (bossGroup != null) {
            bossGroup.shutdownGracefully();
        }
        
        System.out.println("Netty IM Server stopped.");
    }
    
    public int getPort() {
        return port;
    }
    
    public boolean isRunning() {
        return running;
    }
}
