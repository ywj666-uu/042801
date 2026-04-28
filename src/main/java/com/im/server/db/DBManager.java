package com.im.server.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DBManager {
    private static final String DB_URL = "jdbc:sqlite:im_system.db";
    private static Connection connection;
    
    public static synchronized Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            connection = DriverManager.getConnection(DB_URL);
            initTables();
        }
        return connection;
    }
    
    private static void initTables() throws SQLException {
        String createUserTable = """
            CREATE TABLE IF NOT EXISTS users (
                username TEXT PRIMARY KEY,
                password TEXT NOT NULL,
                nickname TEXT,
                status INTEGER DEFAULT 0
            )
            """;
        
        String createFriendTable = """
            CREATE TABLE IF NOT EXISTS friends (
                user1 TEXT,
                user2 TEXT,
                PRIMARY KEY (user1, user2),
                FOREIGN KEY (user1) REFERENCES users(username),
                FOREIGN KEY (user2) REFERENCES users(username)
            )
            """;
        
        String createMessageTable = """
            CREATE TABLE IF NOT EXISTS messages (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                from_user TEXT,
                to_user TEXT,
                group_id TEXT,
                content TEXT,
                timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                is_read INTEGER DEFAULT 0,
                message_type INTEGER
            )
            """;
        
        String createGroupTable = """
            CREATE TABLE IF NOT EXISTS chat_groups (
                group_id TEXT PRIMARY KEY,
                group_name TEXT,
                creator TEXT,
                create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            )
            """;
        
        String createGroupMemberTable = """
            CREATE TABLE IF NOT EXISTS group_members (
                group_id TEXT,
                username TEXT,
                PRIMARY KEY (group_id, username),
                FOREIGN KEY (group_id) REFERENCES chat_groups(group_id),
                FOREIGN KEY (username) REFERENCES users(username)
            )
            """;
        
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(createUserTable);
            stmt.execute(createFriendTable);
            stmt.execute(createMessageTable);
            stmt.execute(createGroupTable);
            stmt.execute(createGroupMemberTable);
        }
    }
    
    public static void closeConnection() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
