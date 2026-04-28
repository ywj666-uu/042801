package com.im.server;

import com.im.common.Message;
import com.im.server.db.GroupDAO;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class MessageRouter {
    private static volatile MessageRouter instance;
    private static final Object INSTANCE_LOCK = new Object();
    
    private final UserManager userManager;
    private final GroupDAO groupDAO;
    private final ReadWriteLock lock;
    
    private MessageRouter() {
        this.userManager = UserManager.getInstance();
        this.groupDAO = new GroupDAO();
        this.lock = new ReentrantReadWriteLock();
    }
    
    public static MessageRouter getInstance() {
        if (instance == null) {
            synchronized (INSTANCE_LOCK) {
                if (instance == null) {
                    instance = new MessageRouter();
                }
            }
        }
        return instance;
    }
    
    public boolean routeToUser(Message msg, String username) {
        Objects.requireNonNull(msg, "message cannot be null");
        Objects.requireNonNull(username, "username cannot be null");
        
        lock.readLock().lock();
        try {
            Object handler = userManager.getClientHandler(username);
            if (handler instanceof ClientHandler) {
                ((ClientHandler) handler).sendMessage(msg);
                return true;
            }
            return false;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void routeToGroup(Message msg, String groupId) {
        Objects.requireNonNull(msg, "message cannot be null");
        Objects.requireNonNull(groupId, "groupId cannot be null");
        
        lock.readLock().lock();
        try {
            List<String> members = groupDAO.getGroupMembers(groupId);
            String sender = msg.getFromUser();
            
            for (String member : members) {
                if (!member.equals(sender) && userManager.isActuallyOnline(member)) {
                    routeToUser(msg, member);
                }
            }
        } finally {
            lock.readLock().unlock();
        }
    }
    
    public void broadcastToAll(Message msg, String excludeUser) {
        Objects.requireNonNull(msg, "message cannot be null");
        
        lock.readLock().lock();
        try {
            ConcurrentHashMap<String, Object> onlineUsers = userManager.getOnlineUsers();
            for (Object handler : onlineUsers.values()) {
                if (handler instanceof ClientHandler) {
                    ClientHandler clientHandler = (ClientHandler) handler;
                    if (excludeUser == null || !excludeUser.equals(clientHandler.getCurrentUser())) {
                        clientHandler.sendMessage(msg);
                    }
                }
            }
        } finally {
            lock.readLock().unlock();
        }
    }
}
