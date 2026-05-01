package com.im.server.service;

import com.im.common.Message;
import com.im.common.User;
import com.im.common.UserStatus;
import com.im.server.UserManager;
import com.im.server.db.UserDAO;

import java.util.List;

public class UserService {
    private static UserService instance;
    private UserDAO userDAO;
    private UserManager userManager;
    
    private UserService() {
        this.userDAO = new UserDAO();
        this.userManager = UserManager.getInstance();
    }
    
    public static synchronized UserService getInstance() {
        if (instance == null) {
            instance = new UserService();
        }
        return instance;
    }
    
    public synchronized LoginResult login(String username, String password) {
        if (userManager.isActuallyOnline(username)) {
            return new LoginResult(false, "该账号已在其他地方登录", null);
        }
        
        User user = userDAO.login(username, password);
        if (user != null) {
            return new LoginResult(true, "SUCCESS", user);
        } else {
            return new LoginResult(false, "用户名或密码错误", null);
        }
    }
    
    public synchronized void markUserOnline(String username, Object clientHandler) {
        userManager.userOnline(username, clientHandler);
        userDAO.updateStatus(username, UserStatus.ONLINE);
    }
    
    public synchronized void markUserOffline(String username) {
        userManager.userOffline(username);
        userDAO.updateStatus(username, UserStatus.OFFLINE);
    }
    
    public synchronized RegisterResult register(String username, String password, String nickname) {
        if (userDAO.findByUsername(username) != null) {
            return new RegisterResult(false, "用户名已存在");
        }
        
        User newUser = new User(username, password, nickname);
        boolean success = userDAO.register(newUser);
        
        if (success) {
            return new RegisterResult(true, "SUCCESS");
        } else {
            return new RegisterResult(false, "注册失败，请稍后重试");
        }
    }
    
    public AddFriendResult addFriend(String currentUser, String friendUsername) {
        User friend = userDAO.findByUsername(friendUsername);
        if (friend == null) {
            return new AddFriendResult(false, "用户不存在", false);
        }
        
        boolean success = userDAO.addFriend(currentUser, friendUsername);
        if (success) {
            boolean isOnline = userManager.isActuallyOnline(friendUsername);
            return new AddFriendResult(true, "SUCCESS", isOnline);
        } else {
            return new AddFriendResult(false, "添加失败，可能已是好友", false);
        }
    }
    
    public String getFriendList(String currentUser) {
        List<String> friends = userDAO.getFriends(currentUser);
        
        StringBuilder friendListBuilder = new StringBuilder();
        for (String friend : friends) {
            UserStatus status = userManager.getUserStatus(friend);
            User user = userDAO.findByUsername(friend);
            String nickname = user != null ? user.getNickname() : friend;
            friendListBuilder.append(friend).append("|").append(nickname).append("|").append(status).append(";");
        }
        
        return friendListBuilder.toString();
    }
    
    public boolean deleteFriend(String currentUser, String friendUsername) {
        return userDAO.removeFriend(currentUser, friendUsername);
    }
    
    public void updateStatus(String username, UserStatus status) {
        userManager.setUserStatus(username, status);
        userDAO.updateStatus(username, status);
    }
    
    public UserStatus getUserStatus(String username) {
        return userManager.getUserStatus(username);
    }
    
    public boolean isUserActuallyOnline(String username) {
        return userManager.isActuallyOnline(username);
    }
    
    public List<String> getUserFriends(String username) {
        return userDAO.getFriends(username);
    }
    
    public User findUserByUsername(String username) {
        return userDAO.findByUsername(username);
    }
    
    public static class LoginResult {
        public final boolean success;
        public final String message;
        public final User user;
        
        public LoginResult(boolean success, String message, User user) {
            this.success = success;
            this.message = message;
            this.user = user;
        }
    }
    
    public static class RegisterResult {
        public final boolean success;
        public final String message;
        
        public RegisterResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }
    
    public static class AddFriendResult {
        public final boolean success;
        public final String message;
        public final boolean friendOnline;
        
        public AddFriendResult(boolean success, String message, boolean friendOnline) {
            this.success = success;
            this.message = message;
            this.friendOnline = friendOnline;
        }
    }
}
