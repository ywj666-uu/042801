package com.im.server.db;

import com.im.common.Message;
import com.im.common.MessageType;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MessageDAO {
    public boolean saveMessage(Message message) {
        String sql = "INSERT INTO messages (from_user, to_user, group_id, content, timestamp, is_read, message_type) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, message.getFromUser());
            pstmt.setString(2, message.getToUser());
            pstmt.setString(3, message.getGroupId());
            pstmt.setString(4, message.getContent());
            pstmt.setTimestamp(5, message.getTimestamp());
            pstmt.setInt(6, message.isRead() ? 1 : 0);
            pstmt.setInt(7, message.getType().ordinal());
            pstmt.executeUpdate();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
    
    public List<Message> getPrivateMessages(String user1, String user2, int limit) {
        List<Message> messages = new ArrayList<>();
        String sql = """
            SELECT * FROM messages 
            WHERE ((from_user = ? AND to_user = ?) OR (from_user = ? AND to_user = ?)) 
            AND group_id IS NULL 
            ORDER BY timestamp DESC 
            LIMIT ?
            """;
        try (Connection conn = DBManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, user1);
            pstmt.setString(2, user2);
            pstmt.setString(3, user2);
            pstmt.setString(4, user1);
            pstmt.setInt(5, limit);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                Message msg = resultSetToMessage(rs);
                messages.add(0, msg);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return messages;
    }
    
    public List<Message> getGroupMessages(String groupId, int limit) {
        List<Message> messages = new ArrayList<>();
        String sql = """
            SELECT * FROM messages 
            WHERE group_id = ? 
            ORDER BY timestamp DESC 
            LIMIT ?
            """;
        try (Connection conn = DBManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, groupId);
            pstmt.setInt(2, limit);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                Message msg = resultSetToMessage(rs);
                messages.add(0, msg);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return messages;
    }
    
    public List<Message> getOfflineMessages(String username) {
        List<Message> messages = new ArrayList<>();
        String sql = """
            SELECT * FROM messages 
            WHERE to_user = ? AND is_read = 0 AND group_id IS NULL 
            ORDER BY timestamp ASC
            """;
        try (Connection conn = DBManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                Message msg = resultSetToMessage(rs);
                messages.add(msg);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return messages;
    }
    
    public boolean markAsRead(long messageId) {
        String sql = "UPDATE messages SET is_read = 1 WHERE id = ?";
        try (Connection conn = DBManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setLong(1, messageId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
    
    public boolean markAllAsRead(String fromUser, String toUser) {
        String sql = "UPDATE messages SET is_read = 1 WHERE from_user = ? AND to_user = ? AND is_read = 0";
        try (Connection conn = DBManager.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, fromUser);
            pstmt.setString(2, toUser);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
    
    private Message resultSetToMessage(ResultSet rs) throws SQLException {
        Message msg = new Message();
        msg.setFromUser(rs.getString("from_user"));
        msg.setToUser(rs.getString("to_user"));
        msg.setGroupId(rs.getString("group_id"));
        msg.setContent(rs.getString("content"));
        msg.setTimestamp(rs.getTimestamp("timestamp"));
        msg.setRead(rs.getInt("is_read") == 1);
        msg.setType(MessageType.values()[rs.getInt("message_type")]);
        return msg;
    }
}
