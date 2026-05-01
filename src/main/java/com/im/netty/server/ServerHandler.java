package com.im.netty.server;

import com.im.common.*;
import com.im.server.service.MessageService;
import com.im.server.service.UserService;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ChannelHandler.Sharable
public class ServerHandler extends SimpleChannelInboundHandler<Message> {
    
    private final Map<String, Channel> userChannelMap = new ConcurrentHashMap<>();
    private final Map<Channel, String> channelUserMap = new ConcurrentHashMap<>();
    
    @Autowired
    private UserService userService;
    
    @Autowired
    private MessageService messageService;
    
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, Message msg) throws Exception {
        if (msg == null || msg.getType() == null) {
            return;
        }
        
        switch (msg.getType()) {
            case LOGIN_REQUEST:
                handleLogin(ctx, msg);
                break;
            case REGISTER_REQUEST:
                handleRegister(ctx, msg);
                break;
            case LOGOUT_REQUEST:
                handleLogout(ctx, msg);
                break;
            case ADD_FRIEND_REQUEST:
                handleAddFriend(ctx, msg);
                break;
            case FRIEND_LIST_REQUEST:
                handleFriendList(ctx, msg);
                break;
            case DELETE_FRIEND_REQUEST:
                handleDeleteFriend(ctx, msg);
                break;
            case PRIVATE_MESSAGE:
                handlePrivateMessage(ctx, msg);
                break;
            case GROUP_MESSAGE:
                handleGroupMessage(ctx, msg);
                break;
            case STATUS_UPDATE:
                handleStatusUpdate(ctx, msg);
                break;
            case HISTORY_REQUEST:
                handleHistoryRequest(ctx, msg);
                break;
            case HEARTBEAT:
                handleHeartbeat(ctx, msg);
                break;
            default:
                System.err.println("Unhandled message type: " + msg.getType());
        }
    }
    
    private void handleLogin(ChannelHandlerContext ctx, Message msg) {
        String username = msg.getFromUser();
        String password = msg.getContent();
        
        Message response = new Message();
        response.setType(MessageType.LOGIN_RESPONSE);
        response.setToUser(username);
        
        if (userChannelMap.containsKey(username)) {
            response.setContent("该账号已在其他地方登录");
            ctx.writeAndFlush(response);
            return;
        }
        
        UserService.LoginResult result = userService.login(username, password);
        
        if (result.success && result.user != null) {
            userChannelMap.put(username, ctx.channel());
            channelUserMap.put(ctx.channel(), username);
            
            userService.markUserOnline(username, this);
            
            response.setContent("SUCCESS");
            response.setFromUser(result.user.getNickname());
            ctx.writeAndFlush(response);
            
            notifyFriendsStatusChange(username, UserStatus.ONLINE);
            sendOfflineMessages(ctx, username);
        } else {
            response.setContent(result.message);
            ctx.writeAndFlush(response);
        }
    }
    
    private void handleRegister(ChannelHandlerContext ctx, Message msg) {
        String username = msg.getFromUser();
        String content = msg.getContent();
        
        if (username == null || content == null) {
            sendError(ctx, "注册信息不完整");
            return;
        }
        
        String[] parts = content.split("\\|", 2);
        String password = parts[0];
        String nickname = parts.length > 1 ? parts[1] : username;
        
        UserService.RegisterResult result = userService.register(username, password, nickname);
        
        Message response = new Message();
        response.setType(MessageType.REGISTER_RESPONSE);
        response.setContent(result.success ? "SUCCESS" : result.message);
        ctx.writeAndFlush(response);
    }
    
    private void handleLogout(ChannelHandlerContext ctx, Message msg) {
        String username = channelUserMap.get(ctx.channel());
        
        if (username != null) {
            notifyFriendsStatusChange(username, UserStatus.OFFLINE);
            userService.markUserOffline(username);
            userChannelMap.remove(username);
            channelUserMap.remove(ctx.channel());
        }
        
        Message response = new Message(MessageType.LOGOUT_RESPONSE, "server", username, "SUCCESS");
        ctx.writeAndFlush(response);
        ctx.close();
    }
    
    private void handleAddFriend(ChannelHandlerContext ctx, Message msg) {
        String username = channelUserMap.get(ctx.channel());
        if (username == null) {
            sendError(ctx, "请先登录");
            return;
        }
        
        String friendUsername = msg.getToUser();
        if (friendUsername == null || friendUsername.isEmpty()) {
            sendError(ctx, "好友用户名为空");
            return;
        }
        
        UserService.AddFriendResult result = userService.addFriend(username, friendUsername);
        
        Message response = new Message();
        response.setType(MessageType.ADD_FRIEND_RESPONSE);
        response.setFromUser(username);
        response.setToUser(friendUsername);
        response.setContent(result.success ? "SUCCESS" : result.message);
        ctx.writeAndFlush(response);
        
        if (result.success && result.friendOnline) {
            Channel friendChannel = userChannelMap.get(friendUsername);
            if (friendChannel != null && friendChannel.isActive()) {
                Message notifyMsg = new Message(
                    MessageType.ADD_FRIEND_REQUEST,
                    username,
                    friendUsername,
                    "添加了您为好友"
                );
                friendChannel.writeAndFlush(notifyMsg);
            }
        }
    }
    
    private void handleFriendList(ChannelHandlerContext ctx, Message msg) {
        String username = channelUserMap.get(ctx.channel());
        if (username == null) {
            sendError(ctx, "请先登录");
            return;
        }
        
        String friendListStr = userService.getFriendList(username);
        
        Message response = new Message(
            MessageType.FRIEND_LIST_RESPONSE,
            "server",
            username,
            friendListStr
        );
        ctx.writeAndFlush(response);
    }
    
    private void handleDeleteFriend(ChannelHandlerContext ctx, Message msg) {
        String username = channelUserMap.get(ctx.channel());
        if (username == null) {
            sendError(ctx, "请先登录");
            return;
        }
        
        String friendUsername = msg.getToUser();
        boolean success = userService.deleteFriend(username, friendUsername);
        
        Message response = new Message(
            MessageType.DELETE_FRIEND_RESPONSE,
            username,
            friendUsername,
            success ? "SUCCESS" : "删除失败"
        );
        ctx.writeAndFlush(response);
    }
    
    private void handlePrivateMessage(ChannelHandlerContext ctx, Message msg) {
        String username = channelUserMap.get(ctx.channel());
        if (username == null) {
            sendError(ctx, "请先登录");
            return;
        }
        
        String toUser = msg.getToUser();
        if (toUser == null) {
            sendError(ctx, "目标用户为空");
            return;
        }
        
        msg.setFromUser(username);
        MessageService.SendMessageResult result = messageService.sendPrivateMessage(msg, username);
        
        Channel targetChannel = userChannelMap.get(toUser);
        if (targetChannel != null && targetChannel.isActive()) {
            targetChannel.writeAndFlush(msg);
        }
        
        Message ack = new Message(MessageType.PRIVATE_MESSAGE, "server", username, result.saved ? "SENT" : "FAILED");
        ack.setToUser(toUser);
        ctx.writeAndFlush(ack);
    }
    
    private void handleGroupMessage(ChannelHandlerContext ctx, Message msg) {
        String username = channelUserMap.get(ctx.channel());
        if (username == null) {
            sendError(ctx, "请先登录");
            return;
        }
        
        msg.setFromUser(username);
        messageService.sendGroupMessage(msg, username);
        
        Message ack = new Message(MessageType.GROUP_MESSAGE, "server", username, "SENT");
        ack.setGroupId(msg.getGroupId());
        ctx.writeAndFlush(ack);
    }
    
    private void handleStatusUpdate(ChannelHandlerContext ctx, Message msg) {
        String username = channelUserMap.get(ctx.channel());
        if (username == null) {
            sendError(ctx, "请先登录");
            return;
        }
        
        String statusStr = msg.getContent();
        if (statusStr == null) {
            sendError(ctx, "状态为空");
            return;
        }
        
        try {
            UserStatus status = UserStatus.valueOf(statusStr);
            userService.updateStatus(username, status);
            notifyFriendsStatusChange(username, status);
            
            Message response = new Message(
                MessageType.STATUS_UPDATE,
                "server",
                username,
                "SUCCESS"
            );
            ctx.writeAndFlush(response);
            
        } catch (IllegalArgumentException e) {
            sendError(ctx, "无效的状态值: " + statusStr);
        }
    }
    
    private void handleHistoryRequest(ChannelHandlerContext ctx, Message msg) {
        String username = channelUserMap.get(ctx.channel());
        if (username == null) {
            sendError(ctx, "请先登录");
            return;
        }
        
        String target = msg.getToUser();
        String groupId = msg.getGroupId();
        int limit = 100;
        
        List<Message> history;
        if (groupId != null && !groupId.isEmpty()) {
            history = messageService.getGroupHistory(groupId, limit);
        } else if (target != null) {
            history = messageService.getPrivateHistory(username, target, limit);
        } else {
            sendError(ctx, "请求参数无效");
            return;
        }
        
        for (Message m : history) {
            ctx.writeAndFlush(m);
        }
        
        Message endMsg = new Message(
            MessageType.HISTORY_RESPONSE,
            "server",
            username,
            "END"
        );
        ctx.writeAndFlush(endMsg);
    }
    
    private void handleHeartbeat(ChannelHandlerContext ctx, Message msg) {
        Message response = new Message(MessageType.HEARTBEAT, "server", null, "pong");
        ctx.writeAndFlush(response);
    }
    
    private void notifyFriendsStatusChange(String username, UserStatus status) {
        List<String> friends = userService.getUserFriends(username);
        Message statusMsg = new Message(
            MessageType.FRIEND_STATUS_UPDATE,
            username,
            null,
            status.name()
        );
        
        for (String friend : friends) {
            Channel channel = userChannelMap.get(friend);
            if (channel != null && channel.isActive()) {
                channel.writeAndFlush(statusMsg);
            }
        }
    }
    
    private void sendOfflineMessages(ChannelHandlerContext ctx, String username) {
        List<Message> offlineMsgs = messageService.getOfflineMessages(username);
        for (Message msg : offlineMsgs) {
            ctx.writeAndFlush(msg);
            if (msg.getTimestamp() != null) {
                messageService.markMessageAsRead(msg.getTimestamp().getTime());
            }
        }
    }
    
    private void sendError(ChannelHandlerContext ctx, String errorMsg) {
        Message response = new Message(MessageType.ERROR, "server", null, errorMsg);
        ctx.writeAndFlush(response);
    }
    
    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        System.out.println("Client connected: " + ctx.channel().remoteAddress());
    }
    
    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        String username = channelUserMap.remove(ctx.channel());
        if (username != null) {
            userChannelMap.remove(username);
            userService.markUserOffline(username);
            notifyFriendsStatusChange(username, UserStatus.OFFLINE);
            System.out.println("User disconnected: " + username);
        }
        System.out.println("Channel inactive: " + ctx.channel().remoteAddress());
    }
    
    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        System.err.println("Exception caught: " + cause.getMessage());
        ctx.close();
    }
    
    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof IdleStateEvent) {
            IdleStateEvent event = (IdleStateEvent) evt;
            if (event.state() == IdleState.READER_IDLE) {
                System.out.println("Read idle timeout, closing channel: " + ctx.channel().remoteAddress());
                ctx.close();
            }
        } else {
            super.userEventTriggered(ctx, evt);
        }
    }
    
    public Channel getChannel(String username) {
        return userChannelMap.get(username);
    }
    
    public String getUsername(Channel channel) {
        return channelUserMap.get(channel);
    }
    
    public boolean isUserOnline(String username) {
        Channel channel = userChannelMap.get(username);
        return channel != null && channel.isActive();
    }
}
