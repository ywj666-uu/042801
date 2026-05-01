package com.im.entity;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "chat_groups", indexes = {
    @Index(name = "idx_creator", columnList = "creator")
})
public class GroupEntity {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "group_id", unique = true, nullable = false, length = 100)
    private String groupId;
    
    @Column(name = "group_name", nullable = false, length = 100)
    private String groupName;
    
    @Column(nullable = false, length = 50)
    private String creator;
    
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(
        name = "group_members",
        joinColumns = @JoinColumn(name = "group_id", referencedColumnName = "group_id")
    )
    @Column(name = "username", length = 50)
    private Set<String> members = new HashSet<>();
    
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        if (members == null) {
            members = new HashSet<>();
        }
        if (creator != null && !members.contains(creator)) {
            members.add(creator);
        }
    }
    
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    
    public String getGroupId() { return groupId; }
    public void setGroupId(String groupId) { this.groupId = groupId; }
    
    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }
    
    public String getCreator() { return creator; }
    public void setCreator(String creator) { this.creator = creator; }
    
    public Set<String> getMembers() { return members; }
    public void setMembers(Set<String> members) { this.members = members; }
    
    public void addMember(String username) {
        if (members == null) {
            members = new HashSet<>();
        }
        members.add(username);
    }
    
    public void removeMember(String username) {
        if (members != null) {
            members.remove(username);
        }
    }
    
    public boolean isMember(String username) {
        return members != null && members.contains(username);
    }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
