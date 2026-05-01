package com.im.repository;

import com.im.entity.MessageEntity;
import com.im.common.MessageType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<MessageEntity, Long> {
    
    @Query("SELECT m FROM MessageEntity m WHERE ((m.fromUser = :user1 AND m.toUser = :user2) OR (m.fromUser = :user2 AND m.toUser = :user1)) AND m.groupId IS NULL ORDER BY m.timestamp DESC")
    List<MessageEntity> findPrivateMessages(@Param("user1") String user1, @Param("user2") String user2, Pageable pageable);
    
    @Query("SELECT m FROM MessageEntity m WHERE m.groupId = :groupId ORDER BY m.timestamp DESC")
    List<MessageEntity> findGroupMessages(@Param("groupId") String groupId, Pageable pageable);
    
    @Query("SELECT m FROM MessageEntity m WHERE m.toUser = :username AND m.isRead = false AND m.groupId IS NULL ORDER BY m.timestamp ASC")
    List<MessageEntity> findUnreadMessages(@Param("username") String username);
    
    @Modifying
    @Query("UPDATE MessageEntity m SET m.isRead = true WHERE m.fromUser = :fromUser AND m.toUser = :toUser AND m.isRead = false")
    int markAsRead(@Param("fromUser") String fromUser, @Param("toUser") String toUser);
}
