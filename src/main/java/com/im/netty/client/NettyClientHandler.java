package com.im.netty.client;

import com.im.client.core.MessageListener;
import com.im.common.Message;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;

import java.util.function.Consumer;

public class NettyClientHandler extends SimpleChannelInboundHandler<Message> {
    
    private MessageListener listener;
    private Consumer<Boolean> connectionListener;
    
    public void setMessageListener(MessageListener listener) {
        this.listener = listener;
    }
    
    public void setConnectionListener(Consumer<Boolean> connectionListener) {
        this.connectionListener = connectionListener;
    }
    
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, Message msg) throws Exception {
        if (listener != null) {
            switch (msg.getType()) {
                case LOGIN_RESPONSE:
                    if ("SUCCESS".equals(msg.getContent())) {
                        listener.onLoginSuccess(msg.getToUser(), msg.getFromUser());
                    } else {
                        listener.onLoginFailed(msg.getContent());
                    }
                    break;
                case REGISTER_RESPONSE:
                    if ("SUCCESS".equals(msg.getContent())) {
                        listener.onRegisterSuccess();
                    } else {
                        listener.onRegisterFailed(msg.getContent());
                    }
                    break;
                case LOGOUT_RESPONSE:
                    listener.onLogout();
                    break;
                case FRIEND_LIST_RESPONSE:
                    listener.onFriendListReceived(msg.getContent());
                    break;
                case ADD_FRIEND_RESPONSE:
                    if ("SUCCESS".equals(msg.getContent())) {
                        listener.onAddFriendSuccess(msg.getToUser());
                    } else {
                        listener.onAddFriendFailed(msg.getContent());
                    }
                    break;
                case FRIEND_STATUS_UPDATE:
                    listener.onFriendStatusChange(msg.getFromUser(), msg.getContent());
                    break;
                case PRIVATE_MESSAGE:
                case GROUP_MESSAGE:
                case HISTORY_RESPONSE:
                    listener.onMessageReceived(msg);
                    break;
                default:
                    listener.onMessageReceived(msg);
            }
        }
    }
    
    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        System.out.println("Connected to server: " + ctx.channel().remoteAddress());
        if (connectionListener != null) {
            connectionListener.accept(true);
        }
    }
    
    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        System.out.println("Disconnected from server: " + ctx.channel().remoteAddress());
        if (listener != null) {
            listener.onConnectionLost();
        }
        if (connectionListener != null) {
            connectionListener.accept(false);
        }
    }
    
    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        System.err.println("Client exception: " + cause.getMessage());
        ctx.close();
    }
}
