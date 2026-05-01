package com.im.common;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class ChatGroup implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String groupId;
    private String groupName;
    private String creator;
    private List<String> members;
    private long createTime;
    
    public ChatGroup() {
        this.members = new ArrayList<>();
        this.createTime = System.currentTimeMillis();
    }
    
    public ChatGroup(String groupId, String groupName, String creator) {
        this();
        this.groupId = groupId;
        this.groupName = groupName;
        this.creator = creator;
        this.members.add(creator);
    }
    
    public String getGroupId() { return groupId; }
    public void setGroupId(String groupId) { this.groupId = groupId; }
    
    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }
    
    public String getCreator() { return creator; }
    public void setCreator(String creator) { this.creator = creator; }
    
    public List<String> getMembers() { return members; }
    public void setMembers(List<String> members) { this.members = members; }
    
    public long getCreateTime() { return createTime; }
    public void setCreateTime(long createTime) { this.createTime = createTime; }
    
    public void addMember(String username) {
        if (!members.contains(username)) {
            members.add(username);
        }
    }
    
    public void removeMember(String username) {
        members.remove(username);
    }
    
    public boolean isMember(String username) {
        return members.contains(username);
    }
}
