package com.im.repository;

import com.im.entity.UserEntity;
import com.im.common.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<UserEntity, Long> {
    
    Optional<UserEntity> findByUsername(String username);
    
    Optional<UserEntity> findByUsernameAndPassword(String username, String password);
    
    boolean existsByUsername(String username);
    
    List<UserEntity> findByStatus(UserStatus status);
    
    @Modifying
    @Query("UPDATE UserEntity u SET u.status = :status WHERE u.username = :username")
    int updateStatus(@Param("username") String username, @Param("status") UserStatus status);
    
    @Query("SELECT u FROM UserEntity u WHERE u.username LIKE %:keyword% AND u.username != :excludeUsername")
    List<UserEntity> searchUsers(@Param("keyword") String keyword, @Param("excludeUsername") String excludeUsername);
}
