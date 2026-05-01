package com.im.common;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class User implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String username;
    private String password;
    private String nickname;
    private UserStatus status;
    private List<String> friends;
    private List<String> groups;
    
    public User() {
        this.status = UserStatus.OFFLINE;
        this.friends = new ArrayList<>();
        this.groups = new ArrayList<>();
    }
    
    public User(String username, String password, String nickname) {
        this();
        this.username = username;
        this.password = password;
        this.nickname = nickname;
    }
    
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    
    public UserStatus getStatus() { return status; }
    public void setStatus(UserStatus status) { this.status = status; }
    
    public List<String> getFriends() { return friends; }
    public void setFriends(List<String> friends) { this.friends = friends; }
    
    public List<String> getGroups() { return groups; }
    public void setGroups(List<String> groups) { this.groups = groups; }
    
    public void addFriend(String friendUsername) {
        if (!friends.contains(friendUsername)) {
            friends.add(friendUsername);
        }
    }
    
    public void removeFriend(String friendUsername) {
        friends.remove(friendUsername);
    }
    
    public void addGroup(String groupId) {
        if (!groups.contains(groupId)) {
            groups.add(groupId);
        }
    }
    
    public void removeGroup(String groupId) {
        groups.remove(groupId);
    }
}
