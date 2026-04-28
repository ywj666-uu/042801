package com.im.client.core;

import com.im.common.Message;

public interface MessageListener {
    void onMessageReceived(Message message);
    void onLoginSuccess(String username, String nickname);
    void onLoginFailed(String reason);
    void onRegisterSuccess();
    void onRegisterFailed(String reason);
    void onLogout();
    void onFriendListReceived(String friendList);
    void onAddFriendSuccess(String friendUsername);
    void onAddFriendFailed(String reason);
    void onFriendStatusChange(String username, String status);
    void onConnectionLost();
}
