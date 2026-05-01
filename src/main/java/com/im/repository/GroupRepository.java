package com.im.repository;

import com.im.entity.GroupEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GroupRepository extends JpaRepository<GroupEntity, Long> {
    
    Optional<GroupEntity> findByGroupId(String groupId);
    
    boolean existsByGroupId(String groupId);
    
    @Query("SELECT g FROM GroupEntity g WHERE :username MEMBER OF g.members")
    List<GroupEntity> findByMember(@Param("username") String username);
    
    @Query("SELECT g FROM GroupEntity g WHERE g.groupName LIKE %:keyword% OR g.groupId LIKE %:keyword%")
    List<GroupEntity> searchGroups(@Param("keyword") String keyword);
}
