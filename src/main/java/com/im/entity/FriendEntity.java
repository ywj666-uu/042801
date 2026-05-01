package com.im.entity;

import javax.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "friends", indexes = {
    @Index(name = "idx_user1", columnList = "user1"),
    @Index(name = "idx_user2", columnList = "user2")
})
public class FriendEntity {
    
    @EmbeddedId
    private FriendId id;
    
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    public FriendEntity() {}
    
    public FriendEntity(String user1, String user2) {
        this.id = new FriendId(user1, user2);
    }
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
    
    public FriendId getId() { return id; }
    public void setId(FriendId id) { this.id = id; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    
    @Embeddable
    public static class FriendId implements Serializable {
        private static final long serialVersionUID = 1L;
        
        @Column(name = "user1", length = 50, nullable = false)
        private String user1;
        
        @Column(name = "user2", length = 50, nullable = false)
        private String user2;
        
        public FriendId() {}
        
        public FriendId(String user1, String user2) {
            this.user1 = user1;
            this.user2 = user2;
        }
        
        public String getUser1() { return user1; }
        public void setUser1(String user1) { this.user1 = user1; }
        
        public String getUser2() { return user2; }
        public void setUser2(String user2) { this.user2 = user2; }
        
        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof FriendId)) return false;
            FriendId friendId = (FriendId) o;
            return (user1.equals(friendId.user1) && user2.equals(friendId.user2)) ||
                   (user1.equals(friendId.user2) && user2.equals(friendId.user1));
        }
        
        @Override
        public int hashCode() {
            return user1.hashCode() + user2.hashCode();
        }
    }
}
