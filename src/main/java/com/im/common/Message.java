package com.im.common;

import java.io.Serializable;
import java.sql.Timestamp;

public class Message implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private MessageType type;
    private String fromUser;
    private String toUser;
    private String groupId;
    private String content;
    private Timestamp timestamp;
    private boolean isRead;
    
    public Message() {
        this.timestamp = new Timestamp(System.currentTimeMillis());
        this.isRead = false;
    }
    
    public Message(MessageType type, String fromUser, String toUser, String content) {
        this();
        this.type = type;
        this.fromUser = fromUser;
        this.toUser = toUser;
        this.content = content;
    }
    
    public MessageType getType() { return type; }
    public void setType(MessageType type) { this.type = type; }
    
    public String getFromUser() { return fromUser; }
    public void setFromUser(String fromUser) { this.fromUser = fromUser; }
    
    public String getToUser() { return toUser; }
    public void setToUser(String toUser) { this.toUser = toUser; }
    
    public String getGroupId() { return groupId; }
    public void setGroupId(String groupId) { this.groupId = groupId; }
    
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    
    public Timestamp getTimestamp() { return timestamp; }
    public void setTimestamp(Timestamp timestamp) { this.timestamp = timestamp; }
    
    public boolean isRead() { return isRead; }
    public void setRead(boolean read) { isRead = read; }
}
