package com.algoverse.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lobby/in-match chat message stored in a room's bounded CustomQueue.
 */
public class ChatMessage {
    public String id;
    public String userId;
    public String username;
    public String text;
    public long timestamp;
    public boolean system;

    public ChatMessage() {}

    public ChatMessage(String id, String userId, String username, String text, long timestamp, boolean system) {
        this.id = id;
        this.userId = userId;
        this.username = username;
        this.text = text;
        this.timestamp = timestamp;
        this.system = system;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("userId", userId);
        m.put("username", username);
        m.put("text", text);
        m.put("timestamp", timestamp);
        m.put("system", system);
        return m;
    }
}
