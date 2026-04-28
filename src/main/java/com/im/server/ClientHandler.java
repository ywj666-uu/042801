package com.im.server;

import com.im.common.*;
import com.im.server.db.MessageDAO;
import com.im.server.db.UserDAO;
import com.im.server.db.GroupDAO;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.List;

public class ClientHandler implements Runnable {
    private Socket socket;
    private ObjectInputStream in;
    private ObjectOutputStream out;
    private String currentUser;
    private UserDAO userDAO;
    private MessageDAO messageDAO;
    private GroupDAO groupDAO;
    private boolean running;
    private UserManager userManager;
    private MessageRouter messageRouter;
    
    public ClientHandler(Socket socket) {
        this.socket = socket;
        this.userDAO = new UserDAO();
        this.messageDAO = new MessageDAO();
        this.groupDAO = new GroupDAO();
        this.userManager = UserManager.getInstance();
        this.messageRouter = MessageRouter.getInstance();
        this.running = true;
    }
    
    @Override
    public void run() {
        try {
            out = new ObjectOutputStream(socket.getOutputStream());
            in = new ObjectInputStream(socket.getInputStream());
            
            while (running) {
                try {
                    Object obj = in.readObject();
                    if (obj instanceof Message) {
                        Message msg = (Message) obj;
                        handleMessage(msg);
                    }
                } catch (ClassNotFoundException | IOException e) {
                    if (running) {
                        e.printStackTrace();
                        disconnect();
                    }
                    break;
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            disconnect();
        }
    }
    
    private void handleMessage(Message msg) {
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
                sendMessage(new Message(MessageType.HEARTBEAT, "server", currentUser, "pong"));
                break;
            default:
                break;
        }
    }
    
    private void handleLogin(Message msg) {
        String username = msg.getFromUser();
        String password = msg.getContent();
        
        Message response = new Message();
        response.setType(MessageType.LOGIN_RESPONSE);
        response.setToUser(username);
        
        if (userManager.isActuallyOnline(username)) {
            response.setContent("该账号已在其他地方登录");
            sendMessage(response);
            return;
        }
        
        User user = userDAO.login(username, password);
        if (user != null) {
            currentUser = username;
            userManager.userOnline(username, this);
            userDAO.updateStatus(username, UserStatus.ONLINE);
            
            response.setContent("SUCCESS");
            response.setFromUser(user.getNickname());
            sendMessage(response);
            
            notifyFriendsStatusChange(username, UserStatus.ONLINE);
            sendOfflineMessages(username);
        } else {
            response.setContent("用户名或密码错误");
            sendMessage(response);
        }
    }
    
    private void handleRegister(Message msg) {
        String username = msg.getFromUser();
        String[] parts = msg.getContent().split("\\|", 2);
        String password = parts[0];
        String nickname = parts.length > 1 ? parts[1] : username;
        
        Message response = new Message();
        response.setType(MessageType.REGISTER_RESPONSE);
        response.setToUser(username);
        
        if (userDAO.findByUsername(username) != null) {
            response.setContent("用户名已存在");
            sendMessage(response);
            return;
        }
        
        User newUser = new User(username, password, nickname);
        boolean success = userDAO.register(newUser);
        
        if (success) {
            response.setContent("SUCCESS");
        } else {
            response.setContent("注册失败，请稍后重试");
        }
        sendMessage(response);
    }
    
    private void handleLogout(Message msg) {
        if (currentUser != null) {
            notifyFriendsStatusChange(currentUser, UserStatus.OFFLINE);
            userManager.userOffline(currentUser);
            userDAO.updateStatus(currentUser, UserStatus.OFFLINE);
        }
        
        Message response = new Message(MessageType.LOGOUT_RESPONSE, "server", currentUser, "SUCCESS");
        sendMessage(response);
        running = false;
    }
    
    private void handleAddFriend(Message msg) {
        String friendUsername = msg.getToUser();
        Message response = new Message();
        response.setType(MessageType.ADD_FRIEND_RESPONSE);
        response.setFromUser(currentUser);
        response.setToUser(friendUsername);
        
        User friend = userDAO.findByUsername(friendUsername);
        if (friend == null) {
            response.setContent("用户不存在");
            sendMessage(response);
            return;
        }
        
        boolean success = userDAO.addFriend(currentUser, friendUsername);
        if (success) {
            response.setContent("SUCCESS");
            
            if (userManager.isActuallyOnline(friendUsername)) {
                Message notifyMsg = new Message(
                    MessageType.ADD_FRIEND_REQUEST,
                    currentUser,
                    friendUsername,
                    "添加了您为好友"
                );
                messageRouter.routeToUser(notifyMsg, friendUsername);
            }
        } else {
            response.setContent("添加失败，可能已是好友");
        }
        sendMessage(response);
    }
    
    private void handleFriendList(Message msg) {
        List<String> friends = userDAO.getFriends(currentUser);
        
        StringBuilder friendListBuilder = new StringBuilder();
        for (String friend : friends) {
            UserStatus status = userManager.getUserStatus(friend);
            User user = userDAO.findByUsername(friend);
            String nickname = user != null ? user.getNickname() : friend;
            friendListBuilder.append(friend).append("|").append(nickname).append("|").append(status).append(";");
        }
        
        Message response = new Message(
            MessageType.FRIEND_LIST_RESPONSE,
            "server",
            currentUser,
            friendListBuilder.toString()
        );
        sendMessage(response);
    }
    
    private void handleDeleteFriend(Message msg) {
        String friendUsername = msg.getToUser();
        boolean success = userDAO.removeFriend(currentUser, friendUsername);
        
        Message response = new Message(
            MessageType.DELETE_FRIEND_RESPONSE,
            currentUser,
            friendUsername,
            success ? "SUCCESS" : "删除失败"
        );
        sendMessage(response);
    }
    
    private void handlePrivateMessage(Message msg) {
        msg.setType(MessageType.PRIVATE_MESSAGE);
        msg.setFromUser(currentUser);
        
        messageDAO.saveMessage(msg);
        
        if (userManager.isActuallyOnline(msg.getToUser())) {
            messageRouter.routeToUser(msg, msg.getToUser());
        }
        
        Message ack = new Message(MessageType.PRIVATE_MESSAGE, "server", currentUser, "SENT");
        ack.setToUser(msg.getToUser());
        sendMessage(ack);
    }
    
    private void handleGroupMessage(Message msg) {
        msg.setType(MessageType.GROUP_MESSAGE);
        msg.setFromUser(currentUser);
        
        messageDAO.saveMessage(msg);
        
        messageRouter.routeToGroup(msg, msg.getGroupId());
        
        Message ack = new Message(MessageType.GROUP_MESSAGE, "server", currentUser, "SENT");
        ack.setGroupId(msg.getGroupId());
        sendMessage(ack);
    }
    
    private void handleStatusUpdate(Message msg) {
        String statusStr = msg.getContent();
        UserStatus status = UserStatus.valueOf(statusStr);
        
        userManager.setUserStatus(currentUser, status);
        userDAO.updateStatus(currentUser, status);
        
        notifyFriendsStatusChange(currentUser, status);
        
        Message response = new Message(
            MessageType.STATUS_UPDATE,
            "server",
            currentUser,
            "SUCCESS"
        );
        sendMessage(response);
    }
    
    private void handleHistoryRequest(Message msg) {
        String target = msg.getToUser();
        String groupId = msg.getGroupId();
        int limit = 100;
        
        List<Message> history;
        if (groupId != null && !groupId.isEmpty()) {
            history = messageDAO.getGroupMessages(groupId, limit);
        } else {
            history = messageDAO.getPrivateMessages(currentUser, target, limit);
            messageDAO.markAllAsRead(target, currentUser);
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
    
    private void notifyFriendsStatusChange(String username, UserStatus status) {
        List<String> friends = userDAO.getFriends(username);
        Message statusMsg = new Message(
            MessageType.FRIEND_STATUS_UPDATE,
            username,
            null,
            status.name()
        );
        
        for (String friend : friends) {
            if (userManager.isActuallyOnline(friend)) {
                messageRouter.routeToUser(statusMsg, friend);
            }
        }
    }
    
    private void sendOfflineMessages(String username) {
        List<Message> offlineMsgs = messageDAO.getOfflineMessages(username);
        for (Message msg : offlineMsgs) {
            sendMessage(msg);
            messageDAO.markAsRead(msg.getTimestamp().getTime());
        }
    }
    
    public void sendMessage(Message msg) {
        try {
            if (out != null) {
                out.writeObject(msg);
                out.flush();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    
    private void disconnect() {
        running = false;
        if (currentUser != null) {
            userManager.userOffline(currentUser);
            userDAO.updateStatus(currentUser, UserStatus.OFFLINE);
            notifyFriendsStatusChange(currentUser, UserStatus.OFFLINE);
        }
        try {
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null) socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    
    public String getCurrentUser() {
        return currentUser;
    }
}
