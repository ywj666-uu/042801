package com.im.server;

import com.im.common.*;
import com.im.server.service.MessageService;
import com.im.server.service.UserService;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class ClientHandler implements Runnable {
    private static final int HEARTBEAT_TIMEOUT = 30000;
    private static final int MAX_RETRY_COUNT = 3;
    private static final int RETRY_INTERVAL = 1000;
    private static final int SOCKET_TIMEOUT = 5000;
    
    private final Socket socket;
    private ObjectInputStream in;
    private ObjectOutputStream out;
    private String currentUser;
    
    private final UserService userService;
    private final MessageService messageService;
    private final MessageRouter messageRouter;
    
    private final AtomicBoolean running;
    private final AtomicBoolean connected;
    private final AtomicInteger retryCount;
    private final AtomicInteger consecutiveReadErrors;
    
    private volatile long lastHeartbeatTime;
    
    public ClientHandler(Socket socket) {
        this.socket = Objects.requireNonNull(socket, "socket cannot be null");
        this.userService = UserService.getInstance();
        this.messageService = MessageService.getInstance();
        this.messageRouter = MessageRouter.getInstance();
        this.running = new AtomicBoolean(true);
        this.connected = new AtomicBoolean(false);
        this.retryCount = new AtomicInteger(0);
        this.consecutiveReadErrors = new AtomicInteger(0);
        this.lastHeartbeatTime = System.currentTimeMillis();
    }
    
    @Override
    public void run() {
        try {
            if (!initializeStreams()) {
                System.err.println("Failed to initialize streams for client: " + socket.getInetAddress());
                return;
            }
            
            connected.set(true);
            System.out.println("Client connected: " + socket.getInetAddress());
            
            startHeartbeatMonitor();
            mainReadLoop();
            
        } catch (Exception e) {
            System.err.println("Error in client handler: " + e.getMessage());
        } finally {
            cleanup();
        }
    }
    
    private boolean initializeStreams() {
        try {
            socket.setSoTimeout(SOCKET_TIMEOUT);
            socket.setKeepAlive(true);
            
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            
            in = new ObjectInputStream(socket.getInputStream());
            
            if (out == null || in == null) {
                System.err.println("Object streams initialization failed - null stream detected");
                return false;
            }
            
            return true;
            
        } catch (IOException e) {
            System.err.println("Failed to initialize object streams: " + e.getMessage());
            return false;
        }
    }
    
    private void startHeartbeatMonitor() {
        Thread heartbeatMonitor = new Thread(() -> {
            while (running.get() && connected.get()) {
                try {
                    Thread.sleep(HEARTBEAT_TIMEOUT / 2);
                    
                    long now = System.currentTimeMillis();
                    long elapsed = now - lastHeartbeatTime;
                    
                    if (elapsed > HEARTBEAT_TIMEOUT) {
                        System.err.println("Heartbeat timeout for user: " + currentUser);
                        running.set(false);
                        break;
                    }
                    
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }, "Heartbeat-Monitor-" + socket.getInetAddress());
        heartbeatMonitor.setDaemon(true);
        heartbeatMonitor.start();
    }
    
    private void mainReadLoop() {
        while (running.get()) {
            try {
                Object obj = readObjectWithRetry();
                
                if (obj == null) {
                    int errors = consecutiveReadErrors.incrementAndGet();
                    if (errors >= MAX_RETRY_COUNT) {
                        System.err.println("Too many consecutive read errors, disconnecting");
                        break;
                    }
                    continue;
                }
                
                consecutiveReadErrors.set(0);
                lastHeartbeatTime = System.currentTimeMillis();
                
                if (obj instanceof Message) {
                    Message msg = (Message) obj;
                    processMessage(msg);
                }
                
            } catch (SocketTimeoutException e) {
                continue;
                
            } catch (SocketException e) {
                if (running.get()) {
                    System.err.println("Socket error: " + e.getMessage());
                }
                break;
                
            } catch (IOException | ClassNotFoundException e) {
                if (running.get()) {
                    System.err.println("Read loop error: " + e.getMessage());
                    int errors = consecutiveReadErrors.incrementAndGet();
                    if (errors >= MAX_RETRY_COUNT) {
                        System.err.println("Too many errors, disconnecting client");
                        break;
                    }
                }
            }
        }
    }
    
    private Object readObjectWithRetry() throws IOException, ClassNotFoundException {
        int localRetry = 0;
        
        while (localRetry < MAX_RETRY_COUNT && running.get()) {
            try {
                if (in == null) {
                    System.err.println("ObjectInputStream is null, attempting to reinitialize");
                    if (!reinitializeStreams()) {
                        localRetry++;
                        Thread.sleep(RETRY_INTERVAL);
                        continue;
                    }
                }
                
                return in.readObject();
                
            } catch (SocketTimeoutException e) {
                return null;
                
            } catch (IOException e) {
                localRetry++;
                System.err.println("Read error (attempt " + localRetry + "/" + MAX_RETRY_COUNT + "): " + e.getMessage());
                
                if (localRetry < MAX_RETRY_COUNT) {
                    try {
                        Thread.sleep(RETRY_INTERVAL);
                        if (reinitializeStreams()) {
                            continue;
                        }
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new IOException("Interrupted during retry", ie);
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted", e);
            }
        }
        
        return null;
    }
    
    private boolean reinitializeStreams() {
        try {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException ignored) {}
            }
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {}
            }
            
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());
            
            return out != null && in != null;
            
        } catch (IOException e) {
            System.err.println("Failed to reinitialize streams: " + e.getMessage());
            return false;
        }
    }
    
    private void processMessage(Message msg) {
        if (msg == null || msg.getType() == null) {
            System.err.println("Invalid message received: null or null type");
            return;
        }
        
        try {
            switch (msg.getType()) {
                case LOGIN_REQUEST:
                    handleLogin(msg);
                    break;
                case REGISTER_REQUEST:
                    handleRegister(msg);
                    break;
                case LOGOUT_REQUEST:
                    handleLogout(msg);
                    break;
                case ADD_FRIEND_REQUEST:
                    handleAddFriend(msg);
                    break;
                case FRIEND_LIST_REQUEST:
                    handleFriendList(msg);
                    break;
                case DELETE_FRIEND_REQUEST:
                    handleDeleteFriend(msg);
                    break;
                case PRIVATE_MESSAGE:
                    handlePrivateMessage(msg);
                    break;
                case GROUP_MESSAGE:
                    handleGroupMessage(msg);
                    break;
                case STATUS_UPDATE:
                    handleStatusUpdate(msg);
                    break;
                case HISTORY_REQUEST:
                    handleHistoryRequest(msg);
                    break;
                case HEARTBEAT:
                    handleHeartbeat(msg);
                    break;
                default:
                    System.err.println("Unhandled message type: " + msg.getType());
            }
        } catch (Exception e) {
            System.err.println("Error processing message type " + msg.getType() + ": " + e.getMessage());
            sendError("内部错误: " + e.getMessage());
        }
    }
    
    private void handleLogin(Message msg) {
        String username = msg.getFromUser();
        String password = msg.getContent();
        
        if (username == null || username.isEmpty() || password == null) {
            sendLoginResponse(false, "用户名或密码为空", null);
            return;
        }
        
        UserService.LoginResult result = userService.login(username, password);
        
        if (result.success && result.user != null) {
            currentUser = username;
            userService.markUserOnline(username, this);
            sendLoginResponse(true, "SUCCESS", result.user);
            
            notifyFriendsStatusChange(username, UserStatus.ONLINE);
            sendOfflineMessages(username);
        } else {
            sendLoginResponse(false, result.message, null);
        }
    }
    
    private void sendLoginResponse(boolean success, String message, User user) {
        Message response = new Message();
        response.setType(MessageType.LOGIN_RESPONSE);
        response.setToUser(user != null ? user.getUsername() : null);
        response.setContent(message);
        
        if (success && user != null) {
            response.setFromUser(user.getNickname());
        }
        
        sendMessage(response);
    }
    
    private void handleRegister(Message msg) {
        String username = msg.getFromUser();
        String content = msg.getContent();
        
        if (username == null || username.isEmpty() || content == null) {
            sendRegisterResponse(false, "注册信息不完整");
            return;
        }
        
        String[] parts = content.split("\\|", 2);
        String password = parts[0];
        String nickname = parts.length > 1 ? parts[1] : username;
        
        UserService.RegisterResult result = userService.register(username, password, nickname);
        sendRegisterResponse(result.success, result.message);
    }
    
    private void sendRegisterResponse(boolean success, String message) {
        Message response = new Message();
        response.setType(MessageType.REGISTER_RESPONSE);
        response.setContent(message);
        sendMessage(response);
    }
    
    private void handleLogout(Message msg) {
        if (currentUser != null) {
            notifyFriendsStatusChange(currentUser, UserStatus.OFFLINE);
            userService.markUserOffline(currentUser);
        }
        
        Message response = new Message(MessageType.LOGOUT_RESPONSE, "server", currentUser, "SUCCESS");
        sendMessage(response);
        running.set(false);
    }
    
    private void handleAddFriend(Message msg) {
        if (currentUser == null) {
            sendError("请先登录");
            return;
        }
        
        String friendUsername = msg.getToUser();
        if (friendUsername == null || friendUsername.isEmpty()) {
            sendError("好友用户名为空");
            return;
        }
        
        UserService.AddFriendResult result = userService.addFriend(currentUser, friendUsername);
        
        Message response = new Message();
        response.setType(MessageType.ADD_FRIEND_RESPONSE);
        response.setFromUser(currentUser);
        response.setToUser(friendUsername);
        response.setContent(result.success ? "SUCCESS" : result.message);
        sendMessage(response);
        
        if (result.success && result.friendOnline) {
            Message notifyMsg = new Message(
                MessageType.ADD_FRIEND_REQUEST,
                currentUser,
                friendUsername,
                "添加了您为好友"
            );
            messageRouter.routeToUser(notifyMsg, friendUsername);
        }
    }
    
    private void handleFriendList(Message msg) {
        if (currentUser == null) {
            sendError("请先登录");
            return;
        }
        
        String friendListStr = userService.getFriendList(currentUser);
        
        Message response = new Message(
            MessageType.FRIEND_LIST_RESPONSE,
            "server",
            currentUser,
            friendListStr
        );
        sendMessage(response);
    }
    
    private void handleDeleteFriend(Message msg) {
        if (currentUser == null) {
            sendError("请先登录");
            return;
        }
        
        String friendUsername = msg.getToUser();
        if (friendUsername == null) {
            sendError("好友用户名为空");
            return;
        }
        
        boolean success = userService.deleteFriend(currentUser, friendUsername);
        
        Message response = new Message(
            MessageType.DELETE_FRIEND_RESPONSE,
            currentUser,
            friendUsername,
            success ? "SUCCESS" : "删除失败"
        );
        sendMessage(response);
    }
    
    private void handlePrivateMessage(Message msg) {
        if (currentUser == null) {
            sendError("请先登录");
            return;
        }
        
        String toUser = msg.getToUser();
        if (toUser == null) {
            sendError("目标用户为空");
            return;
        }
        
        MessageService.SendMessageResult result = messageService.sendPrivateMessage(msg, currentUser);
        
        Message ack = new Message(MessageType.PRIVATE_MESSAGE, "server", currentUser, result.saved ? "SENT" : "FAILED");
        ack.setToUser(toUser);
        sendMessage(ack);
    }
    
    private void handleGroupMessage(Message msg) {
        if (currentUser == null) {
            sendError("请先登录");
            return;
        }
        
        MessageService.SendMessageResult result = messageService.sendGroupMessage(msg, currentUser);
        
        Message ack = new Message(MessageType.GROUP_MESSAGE, "server", currentUser, result.saved ? "SENT" : "FAILED");
        ack.setGroupId(msg.getGroupId());
        sendMessage(ack);
    }
    
    private void handleStatusUpdate(Message msg) {
        if (currentUser == null) {
            sendError("请先登录");
            return;
        }
        
        String statusStr = msg.getContent();
        if (statusStr == null) {
            sendError("状态为空");
            return;
        }
        
        try {
            UserStatus status = UserStatus.valueOf(statusStr);
            userService.updateStatus(currentUser, status);
            notifyFriendsStatusChange(currentUser, status);
            
            Message response = new Message(
                MessageType.STATUS_UPDATE,
                "server",
                currentUser,
                "SUCCESS"
            );
            sendMessage(response);
            
        } catch (IllegalArgumentException e) {
            sendError("无效的状态值: " + statusStr);
        }
    }
    
    private void handleHistoryRequest(Message msg) {
        if (currentUser == null) {
            sendError("请先登录");
            return;
        }
        
        String target = msg.getToUser();
        String groupId = msg.getGroupId();
        int limit = 100;
        
        List<Message> history;
        if (groupId != null && !groupId.isEmpty()) {
            history = messageService.getGroupHistory(groupId, limit);
        } else if (target != null) {
            history = messageService.getPrivateHistory(currentUser, target, limit);
        } else {
            sendError("请求参数无效");
            return;
        }
        
        for (Message m : history) {
            sendMessage(m);
        }
        
        Message endMsg = new Message(
            MessageType.HISTORY_RESPONSE,
            "server",
            currentUser,
            "END"
        );
        sendMessage(endMsg);
    }
    
    private void handleHeartbeat(Message msg) {
        lastHeartbeatTime = System.currentTimeMillis();
        Message response = new Message(MessageType.HEARTBEAT, "server", currentUser, "pong");
        sendMessage(response);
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
            if (userService.isUserActuallyOnline(friend)) {
                messageRouter.routeToUser(statusMsg, friend);
            }
        }
    }
    
    private void sendOfflineMessages(String username) {
        List<Message> offlineMsgs = messageService.getOfflineMessages(username);
        for (Message msg : offlineMsgs) {
            sendMessage(msg);
            if (msg.getTimestamp() != null) {
                messageService.markMessageAsRead(msg.getTimestamp().getTime());
            }
        }
    }
    
    private void sendError(String errorMsg) {
        Message response = new Message(MessageType.ERROR, "server", currentUser, errorMsg);
        sendMessage(response);
    }
    
    public void sendMessage(Message msg) {
        if (msg == null) {
            System.err.println("Attempted to send null message");
            return;
        }
        
        if (out == null) {
            System.err.println("ObjectOutputStream is null, cannot send message");
            return;
        }
        
        synchronized (out) {
            try {
                out.writeObject(msg);
                out.flush();
            } catch (IOException e) {
                System.err.println("Failed to send message: " + e.getMessage());
                connected.set(false);
            }
        }
    }
    
    private void cleanup() {
        running.set(false);
        connected.set(false);
        
        if (currentUser != null) {
            try {
                userService.markUserOffline(currentUser);
                notifyFriendsStatusChange(currentUser, UserStatus.OFFLINE);
            } catch (Exception e) {
                System.err.println("Error during cleanup: " + e.getMessage());
            }
        }
        
        try {
            if (in != null) {
                in.close();
            }
        } catch (IOException ignored) {}
        
        try {
            if (out != null) {
                out.close();
            }
        } catch (IOException ignored) {}
        
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {}
        
        System.out.println("Client disconnected: " + (currentUser != null ? currentUser : socket.getInetAddress()));
    }
    
    public String getCurrentUser() {
        return currentUser;
    }
    
    public boolean isRunning() {
        return running.get();
    }
    
    public boolean isConnected() {
        return connected.get();
    }
}
