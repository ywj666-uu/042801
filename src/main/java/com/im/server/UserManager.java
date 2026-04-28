package com.im.server;

import com.im.common.User;
import com.im.common.UserStatus;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class UserManager {
    private static UserManager instance;
    private Map<String, ClientHandler> onlineUsers;
    private Map<String, UserStatus> userStatuses;
    
    private UserManager() {
        onlineUsers = new ConcurrentHashMap<>();
        userStatuses = new ConcurrentHashMap<>();
    }
    
    public static synchronized UserManager getInstance() {
        if (instance == null) {
            instance = new UserManager();
        }
        return instance;
    }
    
    public void userOnline(String username, ClientHandler handler) {
        onlineUsers.put(username, handler);
        userStatuses.put(username, UserStatus.ONLINE);
    }
    
    public void userOffline(String username) {
        onlineUsers.remove(username);
        userStatuses.put(username, UserStatus.OFFLINE);
    }
    
    public ClientHandler getClientHandler(String username) {
        return onlineUsers.get(username);
    }
    
    public UserStatus getUserStatus(String username) {
        if (onlineUsers.containsKey(username)) {
            return userStatuses.getOrDefault(username, UserStatus.ONLINE);
        }
        return UserStatus.OFFLINE;
    }
    
    public void setUserStatus(String username, UserStatus status) {
        userStatuses.put(username, status);
    }
    
    public boolean isOnline(String username) {
        return onlineUsers.containsKey(username) && 
               userStatuses.get(username) != UserStatus.INVISIBLE;
    }
    
    public boolean isActuallyOnline(String username) {
        return onlineUsers.containsKey(username);
    }
    
    public Map<String, ClientHandler> getOnlineUsers() {
        return onlineUsers;
    }
    
    public int getOnlineCount() {
        return onlineUsers.size();
    }
}
