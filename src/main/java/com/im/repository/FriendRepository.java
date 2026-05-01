package com.im.repository;

import com.im.entity.FriendEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FriendRepository extends JpaRepository<FriendEntity, FriendEntity.FriendId> {
    
    @Query("SELECT f FROM FriendEntity f WHERE f.id.user1 = :username OR f.id.user2 = :username")
    List<FriendEntity> findByUser(@Param("username") String username);
    
    @Query("SELECT CASE WHEN COUNT(f) > 0 THEN true ELSE false END FROM FriendEntity f WHERE (f.id.user1 = :user1 AND f.id.user2 = :user2) OR (f.id.user1 = :user2 AND f.id.user2 = :user1)")
    boolean existsFriendship(@Param("user1") String user1, @Param("user2") String user2);
    
    @Modifying
    @Query("DELETE FROM FriendEntity f WHERE (f.id.user1 = :user1 AND f.id.user2 = :user2) OR (f.id.user1 = :user2 AND f.id.user2 = :user1)")
    int deleteFriendship(@Param("user1") String user1, @Param("user2") String user2);
}
