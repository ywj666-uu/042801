package com.im.client.core;

import com.im.common.Message;
import com.im.common.MessageType;
import com.im.common.UserStatus;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class IMClient {
    private static final String SERVER_HOST = "localhost";
    private static final int SERVER_PORT = 8888;
    
    private Socket socket;
    private ObjectInputStream in;
    private ObjectOutputStream out;
    private String currentUser;
    private String currentNickname;
    private UserStatus currentStatus;
    private MessageListener listener;
    private boolean connected;
    private ExecutorService executor;
    private Thread listenerThread;
    
    public IMClient() {
        this.connected = false;
        this.executor = Executors.newSingleThreadExecutor();
        this.currentStatus = UserStatus.OFFLINE;
    }
    
    public void setMessageListener(MessageListener listener) {
        this.listener = listener;
    }
    
    public boolean connect() {
        try {
            socket = new Socket(SERVER_HOST, SERVER_PORT);
            out = new ObjectOutputStream(socket.getOutputStream());
            in = new ObjectInputStream(socket.getInputStream());
            connected = true;
            
            startMessageListener();
            return true;
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }
    
    private void startMessageListener() {
        listenerThread = new Thread(() -> {
            while (connected && !Thread.currentThread().isInterrupted()) {
                try {
                    Object obj = in.readObject();
                    if (obj instanceof Message) {
                        Message msg = (Message) obj;
                        handleServerMessage(msg);
                    }
                } catch (IOException | ClassNotFoundException e) {
                    if (connected) {
                        connected = false;
                        if (listener != null) {
                            listener.onConnectionLost();
                        }
                    }
                    break;
                }
            }
        });
        listenerThread.start();
    }
    
    private void handleServerMessage(Message msg) {
        if (listener == null) return;
        
        switch (msg.getType()) {
            case LOGIN_RESPONSE:
                if ("SUCCESS".equals(msg.getContent())) {
                    currentNickname = msg.getFromUser();
                    currentStatus = UserStatus.ONLINE;
                    listener.onLoginSuccess(currentUser, currentNickname);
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
                currentUser = null;
                currentNickname = null;
                currentStatus = UserStatus.OFFLINE;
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
            case ADD_FRIEND_REQUEST:
                listener.onMessageReceived(msg);
                break;
                
            case HISTORY_RESPONSE:
                if (!"END".equals(msg.getContent())) {
                    listener.onMessageReceived(msg);
                }
                break;
                
            default:
                break;
        }
    }
    
    public void login(String username, String password) {
        if (!connected) {
            if (!connect()) {
                if (listener != null) {
                    listener.onLoginFailed("无法连接到服务器");
                }
                return;
            }
        }
        
        currentUser = username;
        Message msg = new Message(MessageType.LOGIN_REQUEST, username, "server", password);
        sendMessage(msg);
    }
    
    public void register(String username, String password, String nickname) {
        if (!connected) {
            if (!connect()) {
                if (listener != null) {
                    listener.onRegisterFailed("无法连接到服务器");
                }
                return;
            }
        }
        
        String content = password + "|" + nickname;
        Message msg = new Message(MessageType.REGISTER_REQUEST, username, "server", content);
        sendMessage(msg);
    }
    
    public void logout() {
        if (connected && currentUser != null) {
            Message msg = new Message(MessageType.LOGOUT_REQUEST, currentUser, "server", "");
            sendMessage(msg);
        }
    }
    
    public void sendPrivateMessage(String toUser, String content) {
        if (!connected) return;
        
        Message msg = new Message(MessageType.PRIVATE_MESSAGE, currentUser, toUser, content);
        sendMessage(msg);
    }
    
    public void sendGroupMessage(String groupId, String content) {
        if (!connected) return;
        
        Message msg = new Message(MessageType.GROUP_MESSAGE, currentUser, null, content);
        msg.setGroupId(groupId);
        sendMessage(msg);
    }
    
    public void addFriend(String friendUsername) {
        if (!connected) return;
        
        Message msg = new Message(MessageType.ADD_FRIEND_REQUEST, currentUser, friendUsername, "");
        sendMessage(msg);
    }
    
    public void requestFriendList() {
        if (!connected) return;
        
        Message msg = new Message(MessageType.FRIEND_LIST_REQUEST, currentUser, "server", "");
        sendMessage(msg);
    }
    
    public void deleteFriend(String friendUsername) {
        if (!connected) return;
        
        Message msg = new Message(MessageType.DELETE_FRIEND_REQUEST, currentUser, friendUsername, "");
        sendMessage(msg);
    }
    
    public void updateStatus(UserStatus status) {
        if (!connected) return;
        
        currentStatus = status;
        Message msg = new Message(MessageType.STATUS_UPDATE, currentUser, "server", status.name());
        sendMessage(msg);
    }
    
    public void requestHistory(String targetUser, String groupId) {
        if (!connected) return;
        
        Message msg = new Message(MessageType.HISTORY_REQUEST, currentUser, targetUser, "");
        msg.setGroupId(groupId);
        sendMessage(msg);
    }
    
    private void sendMessage(Message msg) {
        executor.execute(() -> {
            try {
                if (out != null) {
                    out.writeObject(msg);
                    out.flush();
                }
            } catch (IOException e) {
                e.printStackTrace();
                connected = false;
                if (listener != null) {
                    listener.onConnectionLost();
                }
            }
        });
    }
    
    public void disconnect() {
        connected = false;
        if (listenerThread != null) {
            listenerThread.interrupt();
        }
        try {
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null) socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        executor.shutdown();
    }
    
    public String getCurrentUser() {
        return currentUser;
    }
    
    public String getCurrentNickname() {
        return currentNickname;
    }
    
    public UserStatus getCurrentStatus() {
        return currentStatus;
    }
    
    public boolean isConnected() {
        return connected;
    }
}
