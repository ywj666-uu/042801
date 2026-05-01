package com.im.netty.codec;

import com.im.common.Message;
import com.im.common.MessageType;
import com.im.common.UserStatus;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.alibaba.fastjson.serializer.SerializerFeature;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;

public class JsonMessageCodec {
    
    private static final String TYPE_FIELD = "type";
    private static final String FROM_FIELD = "from";
    private static final String TO_FIELD = "to";
    private static final String GROUP_FIELD = "groupId";
    private static final String CONTENT_FIELD = "content";
    private static final String TIMESTAMP_FIELD = "timestamp";
    private static final String READ_FIELD = "isRead";
    
    public static byte[] encode(Message message) {
        JSONObject json = new JSONObject();
        json.put(TYPE_FIELD, message.getType().name());
        json.put(FROM_FIELD, message.getFromUser());
        json.put(TO_FIELD, message.getToUser());
        json.put(GROUP_FIELD, message.getGroupId());
        json.put(CONTENT_FIELD, message.getContent());
        if (message.getTimestamp() != null) {
            json.put(TIMESTAMP_FIELD, message.getTimestamp().getTime());
        }
        json.put(READ_FIELD, message.isRead());
        return json.toJSONString().getBytes(StandardCharsets.UTF_8);
    }
    
    public static Message decode(byte[] data) {
        String jsonStr = new String(data, StandardCharsets.UTF_8);
        JSONObject json = JSON.parseObject(jsonStr);
        
        Message message = new Message();
        
        String typeStr = json.getString(TYPE_FIELD);
        if (typeStr != null) {
            try {
                message.setType(MessageType.valueOf(typeStr));
            } catch (IllegalArgumentException e) {
                message.setType(MessageType.ERROR);
            }
        }
        
        message.setFromUser(json.getString(FROM_FIELD));
        message.setToUser(json.getString(TO_FIELD));
        message.setGroupId(json.getString(GROUP_FIELD));
        message.setContent(json.getString(CONTENT_FIELD));
        
        Long timestamp = json.getLong(TIMESTAMP_FIELD);
        if (timestamp != null) {
            message.setTimestamp(new Timestamp(timestamp));
        }
        
        Boolean isRead = json.getBoolean(READ_FIELD);
        if (isRead != null) {
            message.setRead(isRead);
        }
        
        return message;
    }
    
    public static String toJsonString(Message message) {
        return JSON.toJSONString(message, SerializerFeature.WriteDateUseDateFormat);
    }
    
    public static Message fromJsonString(String json) {
        return JSON.parseObject(json, Message.class);
    }
}
