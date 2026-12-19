package com.algoverse.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Represents a locally simulated linked external account (Google, GitHub, LinkedIn, etc.).
 */
public class LinkedAccount {
    public String provider;
    public String handle;
    public String displayUrl;
    public long linkedAt;
    public boolean isPublic = true;

    public LinkedAccount() {}

    public LinkedAccount(String provider, String handle, String displayUrl, long linkedAt, boolean isPublic) {
        this.provider = provider;
        this.handle = handle;
        this.displayUrl = displayUrl;
        this.linkedAt = linkedAt;
        this.isPublic = isPublic;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("provider", provider);
        m.put("handle", handle);
        m.put("displayUrl", displayUrl);
        m.put("linkedAt", linkedAt);
        m.put("isPublic", isPublic);
        return m;
    }

    public static LinkedAccount fromMap(Map<String, Object> m) {
        LinkedAccount a = new LinkedAccount();
        a.provider = String.valueOf(m.getOrDefault("provider", ""));
        a.handle = String.valueOf(m.getOrDefault("handle", ""));
        a.displayUrl = String.valueOf(m.getOrDefault("displayUrl", ""));
        Object la = m.get("linkedAt");
        a.linkedAt = la instanceof Number n ? n.longValue() : 0L;
        Object pub = m.get("isPublic");
        a.isPublic = !(pub instanceof Boolean b) || b;
        return a;
    }
}
