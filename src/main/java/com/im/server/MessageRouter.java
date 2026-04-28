package com.im.server;

import com.im.common.Message;
import com.im.server.db.GroupDAO;

import java.util.List;

public class MessageRouter {
    private static MessageRouter instance;
    private UserManager userManager;
    private GroupDAO groupDAO;
    
    private MessageRouter() {
        this.userManager = UserManager.getInstance();
        this.groupDAO = new GroupDAO();
    }
    
    public static synchronized MessageRouter getInstance() {
        if (instance == null) {
            instance = new MessageRouter();
        }
        return instance;
    }
    
    public boolean routeToUser(Message msg, String username) {
        ClientHandler handler = userManager.getClientHandler(username);
        if (handler != null) {
            handler.sendMessage(msg);
            return true;
        }
        return false;
    }
    
    public void routeToGroup(Message msg, String groupId) {
        List<String> members = groupDAO.getGroupMembers(groupId);
        String sender = msg.getFromUser();
        
        for (String member : members) {
            if (!member.equals(sender) && userManager.isActuallyOnline(member)) {
                routeToUser(msg, member);
            }
        }
    }
    
    public void broadcastToAll(Message msg, String excludeUser) {
        for (ClientHandler handler : userManager.getOnlineUsers().values()) {
            if (!handler.getCurrentUser().equals(excludeUser)) {
                handler.sendMessage(msg);
            }
        }
    }
}
