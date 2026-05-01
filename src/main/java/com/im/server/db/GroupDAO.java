package com.im.server.db;

import com.im.common.ChatGroup;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class GroupDAO {
    public boolean createGroup(ChatGroup group) {
        String groupSql = "INSERT INTO chat_groups (group_id, group_name, creator, create_time) VALUES (?, ?, ?, ?)";
        String memberSql = "INSERT INTO group_members (group_id, username) VALUES (?, ?)";
        
        try (Connection conn = DBManager.getConnection();
             PreparedStatement groupStmt = conn.prepareStatement(groupSql);
             PreparedStatement memberStmt = conn.prepareStatement(memberSql)) {
            
            groupStmt.setString(1, group.getGroupId());
            groupStmt.setString(2, group.getGroupName());
            groupStmt.setString(3, group.getCreator());
            groupStmt.setTimestamp(4, new Timestamp(group.getCreateTime()));
            groupStmt.executeUpdate();
            
            for (String member : group.getMembers()) {
                memberStmt.setString(1, group.getGroupId());
                memberStmt.setString(2, member);
                memberStmt.executeUpdate();
            }
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
    
    public ChatGroup findGroupById(String groupId) {
        String sql = "SELECT * FROM chat_groups WHERE group_id = ?";
        try (Connection conn = DBManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, groupId);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                ChatGroup group = new ChatGroup();
                group.setGroupId(rs.getString("group_id"));
                group.setGroupName(rs.getString("group_name"));
                group.setCreator(rs.getString("creator"));
                group.setCreateTime(rs.getTimestamp("create_time").getTime());
                group.setMembers(getGroupMembers(groupId));
                return group;
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }
    
    public List<String> getGroupMembers(String groupId) {
        List<String> members = new ArrayList<>();
        String sql = "SELECT username FROM group_members WHERE group_id = ?";
        try (Connection conn = DBManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, groupId);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                members.add(rs.getString("username"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return members;
    }
    
    public boolean addMember(String groupId, String username) {
        String checkSql = "SELECT * FROM group_members WHERE group_id = ? AND username = ?";
        try (Connection conn = DBManager.getConnection();
             PreparedStatement checkStmt = conn.prepareStatement(checkSql)) {
            checkStmt.setString(1, groupId);
            checkStmt.setString(2, username);
            ResultSet rs = checkStmt.executeQuery();
            if (rs.next()) {
                return false;
            }
            
            String insertSql = "INSERT INTO group_members (group_id, username) VALUES (?, ?)";
            try (PreparedStatement pstmt = conn.prepareStatement(insertSql)) {
                pstmt.setString(1, groupId);
                pstmt.setString(2, username);
                pstmt.executeUpdate();
                return true;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
    
    public boolean removeMember(String groupId, String username) {
        String sql = "DELETE FROM group_members WHERE group_id = ? AND username = ?";
        try (Connection conn = DBManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, groupId);
            pstmt.setString(2, username);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
    
    public List<ChatGroup> getUserGroups(String username) {
        List<ChatGroup> groups = new ArrayList<>();
        String sql = """
            SELECT g.* FROM chat_groups g 
            JOIN group_members m ON g.group_id = m.group_id 
            WHERE m.username = ?
            """;
        try (Connection conn = DBManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                ChatGroup group = new ChatGroup();
                group.setGroupId(rs.getString("group_id"));
                group.setGroupName(rs.getString("group_name"));
                group.setCreator(rs.getString("creator"));
                group.setCreateTime(rs.getTimestamp("create_time").getTime());
                group.setMembers(getGroupMembers(group.getGroupId()));
                groups.add(group);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return groups;
    }
    
    public List<ChatGroup> searchGroups(String keyword) {
        List<ChatGroup> groups = new ArrayList<>();
        String sql = "SELECT * FROM chat_groups WHERE group_name LIKE ? OR group_id LIKE ?";
        try (Connection conn = DBManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, "%" + keyword + "%");
            pstmt.setString(2, "%" + keyword + "%");
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                ChatGroup group = new ChatGroup();
                group.setGroupId(rs.getString("group_id"));
                group.setGroupName(rs.getString("group_name"));
                group.setCreator(rs.getString("creator"));
                group.setCreateTime(rs.getTimestamp("create_time").getTime());
                groups.add(group);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return groups;
    }
}
