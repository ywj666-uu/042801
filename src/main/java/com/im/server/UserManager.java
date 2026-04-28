package com.im.server;

import com.im.common.UserStatus;

import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class UserManager {
    private static volatile UserManager instance;
    private static final Object INSTANCE_LOCK = new Object();
    
    private final ConcurrentHashMap<String, Object> onlineUsers;
    private final ConcurrentHashMap<String, UserStatus> userStatuses;
    private final ReadWriteLock statusLock;
    private final AtomicInteger onlineCount;
    
    private UserManager() {
        this.onlineUsers = new ConcurrentHashMap<>();
        this.userStatuses = new ConcurrentHashMap<>();
        this.statusLock = new ReentrantReadWriteLock();
        this.onlineCount = new AtomicInteger(0);
    }
    
    public static UserManager getInstance() {
        if (instance == null) {
            synchronized (INSTANCE_LOCK) {
                if (instance == null) {
                    instance = new UserManager();
                }
            }
        }
        return instance;
    }
    
    public void userOnline(String username, Object handler) {
        Objects.requireNonNull(username, "username cannot be null");
        Objects.requireNonNull(handler, "handler cannot be null");
        
        statusLock.writeLock().lock();
        try {
            Object previous = onlineUsers.put(username, handler);
            if (previous == null) {
                onlineCount.incrementAndGet();
            }
            userStatuses.put(username, UserStatus.ONLINE);
        } finally {
            statusLock.writeLock().unlock();
        }
    }
    
    public void userOffline(String username) {
        Objects.requireNonNull(username, "username cannot be null");
        
        statusLock.writeLock().lock();
        try {
            Object removed = onlineUsers.remove(username);
            if (removed != null) {
                onlineCount.decrementAndGet();
            }
            userStatuses.put(username, UserStatus.OFFLINE);
        } finally {
            statusLock.writeLock().unlock();
        }
    }
    
    public Object getClientHandler(String username) {
        Objects.requireNonNull(username, "username cannot be null");
        
        statusLock.readLock().lock();
        try {
            return onlineUsers.get(username);
        } finally {
            statusLock.readLock().unlock();
        }
    }
    
    public UserStatus getUserStatus(String username) {
        Objects.requireNonNull(username, "username cannot be null");
        
        statusLock.readLock().lock();
        try {
            if (onlineUsers.containsKey(username)) {
                return userStatuses.getOrDefault(username, UserStatus.ONLINE);
            }
            return UserStatus.OFFLINE;
        } finally {
            statusLock.readLock().unlock();
        }
    }
    
    public void setUserStatus(String username, UserStatus status) {
        Objects.requireNonNull(username, "username cannot be null");
        Objects.requireNonNull(status, "status cannot be null");
        
        statusLock.writeLock().lock();
        try {
            if (onlineUsers.containsKey(username)) {
                userStatuses.put(username, status);
            }
        } finally {
            statusLock.writeLock().unlock();
        }
    }
    
    public boolean isOnline(String username) {
        Objects.requireNonNull(username, "username cannot be null");
        
        statusLock.readLock().lock();
        try {
            return onlineUsers.containsKey(username) && 
                   userStatuses.get(username) != UserStatus.INVISIBLE;
        } finally {
            statusLock.readLock().unlock();
        }
    }
    
    public boolean isActuallyOnline(String username) {
        Objects.requireNonNull(username, "username cannot be null");
        
        statusLock.readLock().lock();
        try {
            return onlineUsers.containsKey(username);
        } finally {
            statusLock.readLock().unlock();
        }
    }
    
    public Set<String> getOnlineUsernames() {
        statusLock.readLock().lock();
        try {
            return Set.copyOf(onlineUsers.keySet());
        } finally {
            statusLock.readLock().unlock();
        }
    }
    
    public ConcurrentHashMap<String, Object> getOnlineUsers() {
        return onlineUsers;
    }
    
    public int getOnlineCount() {
        return onlineCount.get();
    }
}
