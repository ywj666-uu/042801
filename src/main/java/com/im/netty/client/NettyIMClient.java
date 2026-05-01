package com.im.netty.client;

import com.im.client.core.MessageListener;
import com.im.common.Message;
import com.im.common.MessageType;
import com.im.common.UserStatus;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.timeout.IdleStateHandler;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class NettyIMClient {
    
    private static final int HEARTBEAT_INTERVAL = 15;
    
    private final String host;
    private final int port;
    
    private EventLoopGroup group;
    private Channel channel;
    
    private final NettyClientHandler handler;
    private MessageListener listener;
    
    private final AtomicBoolean connected = new AtomicBoolean(false);
    private final AtomicBoolean running = new AtomicBoolean(false);
    
    private Thread heartbeatThread;
    
    public NettyIMClient(String host, int port) {
        this.host = host;
        this.port = port;
        this.handler = new NettyClientHandler();
    }
    
    public void setMessageListener(MessageListener listener) {
        this.listener = listener;
        this.handler.setMessageListener(listener);
    }
    
    public boolean connect() {
        if (connected.get()) {
            return true;
        }
        
        group = new NioEventLoopGroup();
        
        try {
            Bootstrap bootstrap = new Bootstrap();
            bootstrap.group(group)
                     .channel(NioSocketChannel.class)
                     .option(ChannelOption.SO_KEEPALIVE, true)
                     .option(ChannelOption.TCP_NODELAY, true)
                     .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 5000)
                     .handler(new ChannelInitializer<SocketChannel>() {
                         @Override
                         protected void initChannel(SocketChannel ch) throws Exception {
                             ch.pipeline()
                               .addLast(new IdleStateHandler(0, HEARTBEAT_INTERVAL, 0, TimeUnit.SECONDS))
                               .addLast("packetDecoder", new com.im.netty.codec.PacketDecoder())
                               .addLast("messageDecoder", new NettyMessageDecoder())
                               .addLast("messageEncoder", new NettyMessageEncoder())
                               .addLast("clientHandler", handler);
                         }
                     });
            
            ChannelFuture future = bootstrap.connect(host, port).sync();
            channel = future.channel();
            connected.set(true);
            running.set(true);
            
            startHeartbeat();
            
            System.out.println("Connected to server: " + host + ":" + port);
            return true;
            
        } catch (Exception e) {
            System.err.println("Failed to connect to server: " + e.getMessage());
            if (group != null) {
                group.shutdownGracefully();
            }
            return false;
        }
    }
    
    private void startHeartbeat() {
        heartbeatThread = new Thread(() -> {
            while (running.get() && connected.get()) {
                try {
                    Thread.sleep(HEARTBEAT_INTERVAL * 1000);
                    
                    if (running.get() && connected.get() && channel != null && channel.isActive()) {
                        Message heartbeat = new Message(MessageType.HEARTBEAT, null, null, "ping");
                        sendMessage(heartbeat);
                    }
                    
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }, "Netty-Heartbeat-Thread");
        heartbeatThread.setDaemon(true);
        heartbeatThread.start();
    }
    
    public void sendMessage(Message msg) {
        if (!connected.get() || channel == null || !channel.isActive()) {
            System.err.println("Cannot send message - not connected");
            if (listener != null) {
                listener.onConnectionLost();
            }
            return;
        }
        
        try {
            channel.writeAndFlush(msg).sync();
        } catch (InterruptedException e) {
            System.err.println("Failed to send message: " + e.getMessage());
            Thread.currentThread().interrupt();
        }
    }
    
    public void login(String username, String password) {
        if (!connected.get() && !connect()) {
            if (listener != null) {
                listener.onLoginFailed("无法连接到服务器");
            }
            return;
        }
        
        Message msg = new Message(MessageType.LOGIN_REQUEST, username, "server", password);
        sendMessage(msg);
    }
    
    public void register(String username, String password, String nickname) {
        if (!connected.get() && !connect()) {
            if (listener != null) {
                listener.onRegisterFailed("无法连接到服务器");
            }
            return;
        }
        
        String content = password + "|" + nickname;
        Message msg = new Message(MessageType.REGISTER_REQUEST, username, "server", content);
        sendMessage(msg);
    }
    
    public void logout() {
        if (connected.get() && channel != null) {
            Message msg = new Message(MessageType.LOGOUT_REQUEST, null, "server", "");
            sendMessage(msg);
        }
        disconnect();
    }
    
    public void sendPrivateMessage(String toUser, String content) {
        if (!connected.get()) {
            System.err.println("Not connected");
            return;
        }
        
        Message msg = new Message(MessageType.PRIVATE_MESSAGE, null, toUser, content);
        sendMessage(msg);
    }
    
    public void sendGroupMessage(String groupId, String content) {
        if (!connected.get()) {
            System.err.println("Not connected");
            return;
        }
        
        Message msg = new Message(MessageType.GROUP_MESSAGE, null, null, content);
        msg.setGroupId(groupId);
        sendMessage(msg);
    }
    
    public void addFriend(String friendUsername) {
        if (!connected.get()) {
            System.err.println("Not connected");
            return;
        }
        
        Message msg = new Message(MessageType.ADD_FRIEND_REQUEST, null, friendUsername, "");
        sendMessage(msg);
    }
    
    public void requestFriendList() {
        if (!connected.get()) {
            System.err.println("Not connected");
            return;
        }
        
        Message msg = new Message(MessageType.FRIEND_LIST_REQUEST, null, "server", "");
        sendMessage(msg);
    }
    
    public void deleteFriend(String friendUsername) {
        if (!connected.get()) {
            System.err.println("Not connected");
            return;
        }
        
        Message msg = new Message(MessageType.DELETE_FRIEND_REQUEST, null, friendUsername, "");
        sendMessage(msg);
    }
    
    public void updateStatus(UserStatus status) {
        if (!connected.get()) {
            System.err.println("Not connected");
            return;
        }
        
        Message msg = new Message(MessageType.STATUS_UPDATE, null, "server", status.name());
        sendMessage(msg);
    }
    
    public void requestHistory(String targetUser, String groupId) {
        if (!connected.get()) {
            System.err.println("Not connected");
            return;
        }
        
        Message msg = new Message(MessageType.HISTORY_REQUEST, null, targetUser, "");
        msg.setGroupId(groupId);
        sendMessage(msg);
    }
    
    public void disconnect() {
        running.set(false);
        connected.set(false);
        
        if (heartbeatThread != null && heartbeatThread.isAlive()) {
            heartbeatThread.interrupt();
            try {
                heartbeatThread.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        if (channel != null) {
            channel.close();
        }
        
        if (group != null) {
            group.shutdownGracefully();
        }
        
        System.out.println("Client disconnected");
    }
    
    public boolean isConnected() {
        return connected.get() && channel != null && channel.isActive();
    }
}
