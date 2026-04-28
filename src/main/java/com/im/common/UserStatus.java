package com.im.common;

import java.io.Serializable;

public enum UserStatus implements Serializable {
    ONLINE("在线"),
    OFFLINE("离线"),
    INVISIBLE("隐身");
    
    private String description;
    
    UserStatus(String description) {
        this.description = description;
    }
    
    public String getDescription() {
        return description;
    }
}
