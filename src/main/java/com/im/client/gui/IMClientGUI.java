package com.im.client.gui;

import com.im.client.core.IMClient;
import com.im.client.core.MessageListener;
import com.im.common.Message;
import com.im.common.MessageType;
import com.im.common.UserStatus;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.Map;

public class IMClientGUI implements MessageListener {
    private IMClient client;
    private JFrame loginFrame;
    private JFrame mainFrame;
    private JTextField usernameField;
    private JPasswordField passwordField;
    private JTextField nicknameField;
    private JTabbedPane loginTabbedPane;
    private JList<String> friendList;
    private DefaultListModel<String> friendListModel;
    private JTextArea chatArea;
    private JTextField messageField;
    private JLabel statusLabel;
    private String currentChatTarget;
    private boolean isGroupChat;
    private Map<String, String> friendNicknames;
    private Map<String, UserStatus> friendStatuses;
    
    private SimpleDateFormat dateFormat = new SimpleDateFormat("HH:mm:ss");
    
    public IMClientGUI() {
        client = new IMClient();
        client.setMessageListener(this);
        friendNicknames = new HashMap<>();
        friendStatuses = new HashMap<>();
        currentChatTarget = null;
        isGroupChat = false;
    }
    
    public void showLoginWindow() {
        loginFrame = new JFrame("即时通讯系统 - 登录");
        loginFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        loginFrame.setSize(400, 350);
        loginFrame.setLocationRelativeTo(null);
        loginFrame.setResizable(false);
        
        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        
        JLabel titleLabel = new JLabel("即时通讯系统", JLabel.CENTER);
        titleLabel.setFont(new Font("微软雅黑", Font.BOLD, 24));
        titleLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));
        mainPanel.add(titleLabel, BorderLayout.NORTH);
        
        loginTabbedPane = new JTabbedPane();
        
        JPanel loginPanel = createLoginPanel();
        JPanel registerPanel = createRegisterPanel();
        
        loginTabbedPane.addTab("登录", loginPanel);
        loginTabbedPane.addTab("注册", registerPanel);
        
        mainPanel.add(loginTabbedPane, BorderLayout.CENTER);
        
        loginFrame.add(mainPanel);
        loginFrame.setVisible(true);
    }
    
    private JPanel createLoginPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        
        gbc.gridx = 0;
        gbc.gridy = 0;
        panel.add(new JLabel("用户名:"), gbc);
        
        gbc.gridx = 1;
        usernameField = new JTextField(15);
        panel.add(usernameField, gbc);
        
        gbc.gridx = 0;
        gbc.gridy = 1;
        panel.add(new JLabel("密码:"), gbc);
        
        gbc.gridx = 1;
        passwordField = new JPasswordField(15);
        panel.add(passwordField, gbc);
        
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        JButton loginButton = new JButton("登录");
        loginButton.setFont(new Font("微软雅黑", Font.BOLD, 14));
        loginButton.addActionListener(e -> login());
        panel.add(loginButton, gbc);
        
        passwordField.addActionListener(e -> login());
        usernameField.addActionListener(e -> passwordField.requestFocus());
        
        return panel;
    }
    
    private JPanel createRegisterPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        
        gbc.gridx = 0;
        gbc.gridy = 0;
        panel.add(new JLabel("用户名:"), gbc);
        
        gbc.gridx = 1;
        JTextField regUsernameField = new JTextField(15);
        panel.add(regUsernameField, gbc);
        
        gbc.gridx = 0;
        gbc.gridy = 1;
        panel.add(new JLabel("密码:"), gbc);
        
        gbc.gridx = 1;
        JPasswordField regPasswordField = new JPasswordField(15);
        panel.add(regPasswordField, gbc);
        
        gbc.gridx = 0;
        gbc.gridy = 2;
        panel.add(new JLabel("昵称:"), gbc);
        
        gbc.gridx = 1;
        nicknameField = new JTextField(15);
        panel.add(nicknameField, gbc);
        
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 2;
        JButton registerButton = new JButton("注册");
        registerButton.setFont(new Font("微软雅黑", Font.BOLD, 14));
        registerButton.addActionListener(e -> {
            String username = regUsernameField.getText();
            String password = new String(regPasswordField.getPassword());
            String nickname = nicknameField.getText();
            if (nickname.isEmpty()) nickname = username;
            client.register(username, password, nickname);
        });
        panel.add(registerButton, gbc);
        
        return panel;
    }
    
    private void login() {
        String username = usernameField.getText();
        String password = new String(passwordField.getPassword());
        
        if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(loginFrame, "请输入用户名和密码", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        client.login(username, password);
    }
    
    private void showMainWindow() {
        loginFrame.dispose();
        
        mainFrame = new JFrame("即时通讯系统 - " + client.getCurrentNickname());
        mainFrame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        mainFrame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                int option = JOptionPane.showConfirmDialog(mainFrame, 
                    "确定要退出吗？", "确认", JOptionPane.YES_NO_OPTION);
                if (option == JOptionPane.YES_OPTION) {
                    client.logout();
                    client.disconnect();
                    System.exit(0);
                }
            }
        });
        mainFrame.setSize(800, 600);
        mainFrame.setLocationRelativeTo(null);
        
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        splitPane.setDividerLocation(250);
        
        JPanel leftPanel = createLeftPanel();
        JPanel rightPanel = createRightPanel();
        
        splitPane.setLeftComponent(leftPanel);
        splitPane.setRightComponent(rightPanel);
        
        mainFrame.add(splitPane, BorderLayout.CENTER);
        
        JPanel bottomPanel = new JPanel(new BorderLayout());
        statusLabel = new JLabel("状态: 在线");
        statusLabel.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        statusLabel.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        
        JPanel statusPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        statusPanel.add(statusLabel);
        
        JComboBox<String> statusCombo = new JComboBox<>(new String[]{"在线", "隐身", "离线"});
        statusCombo.addActionListener(e -> {
            String selected = (String) statusCombo.getSelectedItem();
            UserStatus status = switch (selected) {
                case "在线" -> UserStatus.ONLINE;
                case "隐身" -> UserStatus.INVISIBLE;
                case "离线" -> UserStatus.OFFLINE;
                default -> UserStatus.ONLINE;
            };
            client.updateStatus(status);
            statusLabel.setText("状态: " + selected);
        });
        statusPanel.add(new JLabel("   设置状态:"));
        statusPanel.add(statusCombo);
        
        bottomPanel.add(statusPanel, BorderLayout.CENTER);
        mainFrame.add(bottomPanel, BorderLayout.SOUTH);
        
        mainFrame.setVisible(true);
        client.requestFriendList();
    }
    
    private JPanel createLeftPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("好友列表"));
        
        friendListModel = new DefaultListModel<>();
        friendList = new JList<>(friendListModel);
        friendList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        friendList.setFont(new Font("微软雅黑", Font.PLAIN, 14));
        friendList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                int selectedIndex = friendList.getSelectedIndex();
                if (selectedIndex >= 0) {
                    String selected = friendListModel.get(selectedIndex);
                    String[] parts = selected.split(" \\[");
                    if (parts.length > 0) {
                        currentChatTarget = parts[0].trim();
                        isGroupChat = false;
                        chatArea.setText("");
                        client.requestHistory(currentChatTarget, null);
                    }
                }
            }
        });
        
        JScrollPane scrollPane = new JScrollPane(friendList);
        panel.add(scrollPane, BorderLayout.CENTER);
        
        JPanel buttonPanel = new JPanel(new FlowLayout());
        JButton addFriendButton = new JButton("添加好友");
        addFriendButton.addActionListener(e -> {
            String friendName = JOptionPane.showInputDialog(mainFrame, "请输入要添加的好友用户名:");
            if (friendName != null && !friendName.trim().isEmpty()) {
                client.addFriend(friendName.trim());
            }
        });
        buttonPanel.add(addFriendButton);
        
        JButton refreshButton = new JButton("刷新");
        refreshButton.addActionListener(e -> client.requestFriendList());
        buttonPanel.add(refreshButton);
        
        panel.add(buttonPanel, BorderLayout.SOUTH);
        
        return panel;
    }
    
    private JPanel createRightPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        
        JPanel chatPanel = new JPanel(new BorderLayout());
        chatPanel.setBorder(BorderFactory.createTitledBorder("聊天窗口"));
        
        chatArea = new JTextArea();
        chatArea.setEditable(false);
        chatArea.setFont(new Font("微软雅黑", Font.PLAIN, 14));
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        JScrollPane chatScrollPane = new JScrollPane(chatArea);
        chatPanel.add(chatScrollPane, BorderLayout.CENTER);
        
        JPanel inputPanel = new JPanel(new BorderLayout(10, 10));
        inputPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        
        messageField = new JTextField();
        messageField.setFont(new Font("微软雅黑", Font.PLAIN, 14));
        messageField.addActionListener(e -> sendMessage());
        inputPanel.add(messageField, BorderLayout.CENTER);
        
        JButton sendButton = new JButton("发送");
        sendButton.setFont(new Font("微软雅黑", Font.BOLD, 14));
        sendButton.addActionListener(e -> sendMessage());
        inputPanel.add(sendButton, BorderLayout.EAST);
        
        chatPanel.add(inputPanel, BorderLayout.SOUTH);
        panel.add(chatPanel, BorderLayout.CENTER);
        
        return panel;
    }
    
    private void sendMessage() {
        String content = messageField.getText().trim();
        if (content.isEmpty()) return;
        
        if (currentChatTarget == null) {
            JOptionPane.showMessageDialog(mainFrame, "请先选择一个好友", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        if (isGroupChat) {
            client.sendGroupMessage(currentChatTarget, content);
        } else {
            client.sendPrivateMessage(currentChatTarget, content);
        }
        
        String time = dateFormat.format(System.currentTimeMillis());
        String displayName = client.getCurrentNickname();
        chatArea.append("[" + time + "] " + displayName + " 说:\n");
        chatArea.append("  " + content + "\n\n");
        chatArea.setCaretPosition(chatArea.getDocument().getLength());
        
        messageField.setText("");
    }
    
    @Override
    public void onMessageReceived(Message message) {
        SwingUtilities.invokeLater(() -> {
            if (message.getType() == MessageType.PRIVATE_MESSAGE) {
                String from = message.getFromUser();
                String content = message.getContent();
                String time = dateFormat.format(message.getTimestamp());
                
                String displayName = friendNicknames.getOrDefault(from, from);
                
                if (currentChatTarget != null && currentChatTarget.equals(from) && !isGroupChat) {
                    chatArea.append("[" + time + "] " + displayName + " 说:\n");
                    chatArea.append("  " + content + "\n\n");
                    chatArea.setCaretPosition(chatArea.getDocument().getLength());
                } else {
                    JOptionPane.showMessageDialog(mainFrame, 
                        displayName + " 发来一条消息", "新消息", 
                        JOptionPane.INFORMATION_MESSAGE);
                }
            } else if (message.getType() == MessageType.GROUP_MESSAGE) {
                String from = message.getFromUser();
                String groupId = message.getGroupId();
                String content = message.getContent();
                String time = dateFormat.format(message.getTimestamp());
                
                String displayName = friendNicknames.getOrDefault(from, from);
                
                if (currentChatTarget != null && currentChatTarget.equals(groupId) && isGroupChat) {
                    chatArea.append("[" + time + "] " + displayName + " 说:\n");
                    chatArea.append("  " + content + "\n\n");
                    chatArea.setCaretPosition(chatArea.getDocument().getLength());
                }
            }
        });
    }
    
    @Override
    public void onLoginSuccess(String username, String nickname) {
        SwingUtilities.invokeLater(() -> {
            showMainWindow();
        });
    }
    
    @Override
    public void onLoginFailed(String reason) {
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(loginFrame, "登录失败: " + reason, "错误", JOptionPane.ERROR_MESSAGE);
        });
    }
    
    @Override
    public void onRegisterSuccess() {
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(loginFrame, "注册成功！请登录", "成功", JOptionPane.INFORMATION_MESSAGE);
            loginTabbedPane.setSelectedIndex(0);
        });
    }
    
    @Override
    public void onRegisterFailed(String reason) {
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(loginFrame, "注册失败: " + reason, "错误", JOptionPane.ERROR_MESSAGE);
        });
    }
    
    @Override
    public void onLogout() {
        SwingUtilities.invokeLater(() -> {
            mainFrame.dispose();
            showLoginWindow();
        });
    }
    
    @Override
    public void onFriendListReceived(String friendListStr) {
        SwingUtilities.invokeLater(() -> {
            friendListModel.clear();
            friendNicknames.clear();
            friendStatuses.clear();
            
            if (friendListStr == null || friendListStr.isEmpty()) return;
            
            String[] friends = friendListStr.split(";");
            for (String friend : friends) {
                String[] parts = friend.split("\\|");
                if (parts.length >= 3) {
                    String username = parts[0];
                    String nickname = parts[1];
                    String statusStr = parts[2];
                    
                    friendNicknames.put(username, nickname);
                    try {
                        friendStatuses.put(username, UserStatus.valueOf(statusStr));
                    } catch (IllegalArgumentException e) {
                        friendStatuses.put(username, UserStatus.OFFLINE);
                    }
                    
                    String statusDisplay = switch (statusStr) {
                        case "ONLINE" -> "[在线]";
                        case "INVISIBLE" -> "[隐身]";
                        default -> "[离线]";
                    };
                    
                    friendListModel.addElement(nickname + " " + statusDisplay);
                }
            }
        });
    }
    
    @Override
    public void onAddFriendSuccess(String friendUsername) {
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(mainFrame, "添加好友成功！", "成功", JOptionPane.INFORMATION_MESSAGE);
            client.requestFriendList();
        });
    }
    
    @Override
    public void onAddFriendFailed(String reason) {
        SwingUtilities.invokeLater(() -> {
            JOptionPane.showMessageDialog(mainFrame, "添加好友失败: " + reason, "错误", JOptionPane.ERROR_MESSAGE);
        });
    }
    
    @Override
    public void onFriendStatusChange(String username, String status) {
        SwingUtilities.invokeLater(() -> {
            client.requestFriendList();
        });
    }
    
    @Override
    public void onConnectionLost() {
        SwingUtilities.invokeLater(() -> {
            if (mainFrame != null && mainFrame.isVisible()) {
                JOptionPane.showMessageDialog(mainFrame, "与服务器连接已断开", "错误", JOptionPane.ERROR_MESSAGE);
                mainFrame.dispose();
                showLoginWindow();
            }
        });
    }
    
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        SwingUtilities.invokeLater(() -> {
            IMClientGUI gui = new IMClientGUI();
            gui.showLoginWindow();
        });
    }
}
