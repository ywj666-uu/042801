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
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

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
    
    private final ReadWriteLock streamLock;
    private final Lock streamReadLock;
    private final Lock streamWriteLock;
    
    private Thread heartbeatMonitorThread;
    private final Object heartbeatLock;
    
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
        
        this.streamLock = new ReentrantReadWriteLock();
        this.streamReadLock = streamLock.readLock();
        this.streamWriteLock = streamLock.writeLock();
        
        this.heartbeatLock = new Object();
        this.heartbeatMonitorThread = null;
        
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
        streamWriteLock.lock();
        try {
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
        } finally {
            streamWriteLock.unlock();
        }
    }
    
    private void startHeartbeatMonitor() {
        synchronized (heartbeatLock) {
            if (heartbeatMonitorThread != null && heartbeatMonitorThread.isAlive()) {
                System.err.println("Heartbeat monitor already running, skipping start");
                return;
            }
            
            heartbeatMonitorThread = new Thread(() -> {
                while (!Thread.currentThread().isInterrupted() && 
                       running.get() && connected.get()) {
                    try {
                        Thread.sleep(HEARTBEAT_TIMEOUT / 2);
                        
                        if (!running.get() || !connected.get()) {
                            break;
                        }
                        
                        synchronized (heartbeatLock) {
                            long now = System.currentTimeMillis();
                            long elapsed = now - lastHeartbeatTime;
                            
                            if (elapsed > HEARTBEAT_TIMEOUT) {
                                System.err.println("Heartbeat timeout for user: " + 
                                    (currentUser != null ? currentUser : socket.getInetAddress()));
                                running.set(false);
                                break;
                            }
                        }
                        
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }, "Heartbeat-Monitor-" + socket.getInetAddress());
            
            heartbeatMonitorThread.setDaemon(true);
            heartbeatMonitorThread.start();
        }
    }
    
    private void stopHeartbeatMonitor() {
        synchronized (heartbeatLock) {
            if (heartbeatMonitorThread != null && heartbeatMonitorThread.isAlive()) {
                heartbeatMonitorThread.interrupt();
                try {
                    heartbeatMonitorThread.join(2000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                if (heartbeatMonitorThread.isAlive()) {
                    System.err.println("Warning: Heartbeat monitor thread did not terminate gracefully");
                }
            }
            heartbeatMonitorThread = null;
        }
    }
    
    private void mainReadLoop() {
        while (running.get() && connected.get()) {
            if (!running.get() || !connected.get()) {
                break;
            }
            
            try {
                Object obj = readObjectWithRetry();
                
                if (!running.get() || !connected.get()) {
                    break;
                }
                
                if (obj == null) {
                    int errors = consecutiveReadErrors.incrementAndGet();
                    if (errors >= MAX_RETRY_COUNT) {
                        System.err.println("Too many consecutive read errors, disconnecting");
                        running.set(false);
                        break;
                    }
                    continue;
                }
                
                consecutiveReadErrors.set(0);
                
                synchronized (heartbeatLock) {
                    lastHeartbeatTime = System.currentTimeMillis();
                }
                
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
                running.set(false);
                break;
                
            } catch (IOException | ClassNotFoundException e) {
                if (running.get()) {
                    System.err.println("Read loop error: " + e.getMessage());
                    int errors = consecutiveReadErrors.incrementAndGet();
                    if (errors >= MAX_RETRY_COUNT) {
                        System.err.println("Too many errors, disconnecting client");
                        running.set(false);
                        break;
                    }
                }
            }
        }
    }
    
    private Object readObjectWithRetry() throws IOException, ClassNotFoundException {
        int localRetry = 0;
        
        while (localRetry < MAX_RETRY_COUNT && running.get() && connected.get()) {
            if (!running.get() || !connected.get()) {
                return null;
            }
            
            try {
                streamReadLock.lock();
                try {
                    if (in == null) {
                        System.err.println("ObjectInputStream is null, attempting to reinitialize");
                        streamReadLock.unlock();
                        
                        if (!running.get() || !connected.get()) {
                            return null;
                        }
                        
                        if (!reinitializeStreams()) {
                            localRetry++;
                            if (running.get() && connected.get()) {
                                try {
                                    Thread.sleep(RETRY_INTERVAL);
                                } catch (InterruptedException ie) {
                                    Thread.currentThread().interrupt();
                                    throw new IOException("Interrupted during retry sleep", ie);
                                }
                            }
                            continue;
                        }
                        
                        streamReadLock.lock();
                    }
                    
                    if (in == null) {
                        return null;
                    }
                    
                    Object result = in.readObject();
                    return result;
                    
                } finally {
                    if (streamReadLock.tryLock()) {
                        streamReadLock.unlock();
                    }
                }
                
            } catch (SocketTimeoutException e) {
                return null;
                
            } catch (IOException e) {
                localRetry++;
                System.err.println("Read error (attempt " + localRetry + "/" + MAX_RETRY_COUNT + "): " + e.getMessage());
                
                if (!running.get() || !connected.get()) {
                    return null;
                }
                
                if (localRetry < MAX_RETRY_COUNT) {
                    try {
                        Thread.sleep(RETRY_INTERVAL);
                        
                        if (!running.get() || !connected.get()) {
                            return null;
                        }
                        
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
        if (!running.get() || !connected.get()) {
            return false;
        }
        
        streamWriteLock.lock();
        try {
            if (!running.get() || !connected.get()) {
                return false;
            }
            
            System.err.println("Attempting to reinitialize streams...");
            
            try {
                if (out != null) {
                    try {
                        out.close();
                    } catch (IOException ignored) {}
                    out = null;
                }
                if (in != null) {
                    try {
                        in.close();
                    } catch (IOException ignored) {}
                    in = null;
                }
                
                if (!running.get() || !connected.get()) {
                    return false;
                }
                
                if (socket == null || socket.isClosed()) {
                    System.err.println("Socket is null or closed, cannot reinitialize streams");
                    return false;
                }
                
                out = new ObjectOutputStream(socket.getOutputStream());
                out.flush();
                in = new ObjectInputStream(socket.getInputStream());
                
                boolean success = (out != null && in != null);
                
                if (success) {
                    System.err.println("Streams reinitialized successfully");
                } else {
                    System.err.println("Stream reinitialization resulted in null streams");
                }
                
                return success;
                
            } catch (IOException e) {
                System.err.println("Failed to reinitialize streams: " + e.getMessage());
                return false;
            }
        } finally {
            streamWriteLock.unlock();
        }
    }
    
    private void processMessage(Message msg) {
        if (!running.get() || !connected.get()) {
            return;
        }
        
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
            if (running.get() && connected.get()) {
                sendError("内部错误: " + e.getMessage());
            }
        }
    }
    
    private void handleLogin(Message msg) {
        if (!running.get() || !connected.get()) {
            return;
        }
        
        String username = msg.getFromUser();
        String password = msg.getContent();
        
        if (username == null || username.isEmpty() || password == null) {
            sendLoginResponse(false, "用户名或密码为空", null);
            return;
        }
        
        UserService.LoginResult result = userService.login(username, password);
        
        if (!running.get() || !connected.get()) {
            return;
        }
        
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
        if (!running.get() || !connected.get()) {
            return;
        }
        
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
        if (!running.get() || !connected.get()) {
            return;
        }
        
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
        
        if (running.get() && connected.get()) {
            sendRegisterResponse(result.success, result.message);
        }
    }
    
    private void sendRegisterResponse(boolean success, String message) {
        if (!running.get() || !connected.get()) {
            return;
        }
        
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
        
        if (running.get() && connected.get()) {
            Message response = new Message(MessageType.LOGOUT_RESPONSE, "server", currentUser, "SUCCESS");
            sendMessage(response);
        }
        
        running.set(false);
    }
    
    private void handleAddFriend(Message msg) {
        if (!running.get() || !connected.get()) {
            return;
        }
        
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
        
        if (!running.get() || !connected.get()) {
            return;
        }
        
        Message response = new Message();
        response.setType(MessageType.ADD_FRIEND_RESPONSE);
        response.setFromUser(currentUser);
        response.setToUser(friendUsername);
        response.setContent(result.success ? "SUCCESS" : result.message);
        sendMessage(response);
        
        if (result.success && result.friendOnline && running.get() && connected.get()) {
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
        if (!running.get() || !connected.get()) {
            return;
        }
        
        if (currentUser == null) {
            sendError("请先登录");
            return;
        }
        
        String friendListStr = userService.getFriendList(currentUser);
        
        if (!running.get() || !connected.get()) {
            return;
        }
        
        Message response = new Message(
            MessageType.FRIEND_LIST_RESPONSE,
            "server",
            currentUser,
            friendListStr
        );
        sendMessage(response);
    }
    
    private void handleDeleteFriend(Message msg) {
        if (!running.get() || !connected.get()) {
            return;
        }
        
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
        
        if (!running.get() || !connected.get()) {
            return;
        }
        
        Message response = new Message(
            MessageType.DELETE_FRIEND_RESPONSE,
            currentUser,
            friendUsername,
            success ? "SUCCESS" : "删除失败"
        );
        sendMessage(response);
    }
    
    private void handlePrivateMessage(Message msg) {
        if (!running.get() || !connected.get()) {
            return;
        }
        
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
        
        if (!running.get() || !connected.get()) {
            return;
        }
        
        Message ack = new Message(MessageType.PRIVATE_MESSAGE, "server", currentUser, result.saved ? "SENT" : "FAILED");
        ack.setToUser(toUser);
        sendMessage(ack);
    }
    
    private void handleGroupMessage(Message msg) {
        if (!running.get() || !connected.get()) {
            return;
        }
        
        if (currentUser == null) {
            sendError("请先登录");
            return;
        }
        
        MessageService.SendMessageResult result = messageService.sendGroupMessage(msg, currentUser);
        
        if (!running.get() || !connected.get()) {
            return;
        }
        
        Message ack = new Message(MessageType.GROUP_MESSAGE, "server", currentUser, result.saved ? "SENT" : "FAILED");
        ack.setGroupId(msg.getGroupId());
        sendMessage(ack);
    }
    
    private void handleStatusUpdate(Message msg) {
        if (!running.get() || !connected.get()) {
            return;
        }
        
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
            
            if (!running.get() || !connected.get()) {
                return;
            }
            
            Message response = new Message(
                MessageType.STATUS_UPDATE,
                "server",
                currentUser,
                "SUCCESS"
            );
            sendMessage(response);
            
        } catch (IllegalArgumentException e) {
            if (running.get() && connected.get()) {
                sendError("无效的状态值: " + statusStr);
            }
        }
    }
    
    private void handleHistoryRequest(Message msg) {
        if (!running.get() || !connected.get()) {
            return;
        }
        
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
            if (!running.get() || !connected.get()) {
                return;
            }
            sendMessage(m);
        }
        
        if (!running.get() || !connected.get()) {
            return;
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
        synchronized (heartbeatLock) {
            lastHeartbeatTime = System.currentTimeMillis();
        }
        
        if (running.get() && connected.get()) {
            Message response = new Message(MessageType.HEARTBEAT, "server", currentUser, "pong");
            sendMessage(response);
        }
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
            if (!running.get() || !connected.get()) {
                return;
            }
            sendMessage(msg);
            if (msg.getTimestamp() != null) {
                messageService.markMessageAsRead(msg.getTimestamp().getTime());
            }
        }
    }
    
    private void sendError(String errorMsg) {
        if (!running.get() || !connected.get()) {
            return;
        }
        
        Message response = new Message(MessageType.ERROR, "server", currentUser, errorMsg);
        sendMessage(response);
    }
    
    public void sendMessage(Message msg) {
        if (msg == null) {
            System.err.println("Attempted to send null message");
            return;
        }
        
        if (!running.get() || !connected.get()) {
            System.err.println("Cannot send message - handler not running or not connected");
            return;
        }
        
        streamWriteLock.lock();
        try {
            if (!running.get() || !connected.get()) {
                return;
            }
            
            if (out == null) {
                System.err.println("ObjectOutputStream is null, cannot send message");
                connected.set(false);
                return;
            }
            
            try {
                out.writeObject(msg);
                out.flush();
            } catch (IOException e) {
                System.err.println("Failed to send message: " + e.getMessage());
                connected.set(false);
            }
        } finally {
            streamWriteLock.unlock();
        }
    }
    
    private void cleanup() {
        System.err.println("Starting cleanup for client: " + 
            (currentUser != null ? currentUser : socket.getInetAddress()));
        
        running.set(false);
        connected.set(false);
        
        stopHeartbeatMonitor();
        
        if (currentUser != null) {
            try {
                userService.markUserOffline(currentUser);
                notifyFriendsStatusChange(currentUser, UserStatus.OFFLINE);
            } catch (Exception e) {
                System.err.println("Error during user cleanup: " + e.getMessage());
            }
        }
        
        streamWriteLock.lock();
        try {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException ignored) {}
                in = null;
            }
            
            if (out != null) {
                try {
                    out.close();
                } catch (IOException ignored) {}
                out = null;
            }
        } finally {
            streamWriteLock.unlock();
        }
        
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {}
        
        System.out.println("Client disconnected: " + 
            (currentUser != null ? currentUser : socket.getInetAddress()));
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
