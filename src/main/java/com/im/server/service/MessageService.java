package com.im.server.service;

import com.im.common.Message;
import com.im.common.MessageType;
import com.im.server.MessageRouter;
import com.im.server.UserManager;
import com.im.server.db.MessageDAO;

import java.util.List;

public class MessageService {
    private static MessageService instance;
    private MessageDAO messageDAO;
    private MessageRouter messageRouter;
    private UserManager userManager;
    
    private MessageService() {
        this.messageDAO = new MessageDAO();
        this.messageRouter = MessageRouter.getInstance();
        this.userManager = UserManager.getInstance();
    }
    
    public static synchronized MessageService getInstance() {
        if (instance == null) {
            instance = new MessageService();
        }
        return instance;
    }
    
    public synchronized SendMessageResult sendPrivateMessage(Message msg, String currentUser) {
        msg.setType(MessageType.PRIVATE_MESSAGE);
        msg.setFromUser(currentUser);
        
        messageDAO.saveMessage(msg);
        
        boolean delivered = false;
        if (userManager.isActuallyOnline(msg.getToUser())) {
            delivered = messageRouter.routeToUser(msg, msg.getToUser());
        }
        
        return new SendMessageResult(true, delivered);
    }
    
    public synchronized SendMessageResult sendGroupMessage(Message msg, String currentUser) {
        msg.setType(MessageType.GROUP_MESSAGE);
        msg.setFromUser(currentUser);
        
        messageDAO.saveMessage(msg);
        
        messageRouter.routeToGroup(msg, msg.getGroupId());
        
        return new SendMessageResult(true, true);
    }
    
    public List<Message> getPrivateHistory(String currentUser, String targetUser, int limit) {
        List<Message> history = messageDAO.getPrivateMessages(currentUser, targetUser, limit);
        messageDAO.markAllAsRead(targetUser, currentUser);
        return history;
    }
    
    public List<Message> getGroupHistory(String groupId, int limit) {
        return messageDAO.getGroupMessages(groupId, limit);
    }
    
    public List<Message> getOfflineMessages(String username) {
        return messageDAO.getOfflineMessages(username);
    }
    
    public void markMessageAsRead(long timestamp) {
        messageDAO.markAsRead(timestamp);
    }
    
    public static class SendMessageResult {
        public final boolean saved;
        public final boolean delivered;
        
        public SendMessageResult(boolean saved, boolean delivered) {
            this.saved = saved;
            this.delivered = delivered;
        }
    }
}
