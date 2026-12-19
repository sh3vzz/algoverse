package com.algoverse.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable history entry recorded whenever a user completes a puzzle in Solo or Room mode.
 */
public class SolveHistoryEntry {
    public int puzzleId;
    public String puzzleTitle;
    public String mode; // "SOLO" or "ROOM"
    public int score;
    public long timeMs;
    public int attempts;
    public int hintsUsed;
    public int xpGained;
    public long timestamp;
    public boolean wonRoom;

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("puzzleId", puzzleId);
        m.put("puzzleTitle", puzzleTitle);
        m.put("mode", mode);
        m.put("score", score);
        m.put("timeMs", timeMs);
        m.put("attempts", attempts);
        m.put("hintsUsed", hintsUsed);
        m.put("xpGained", xpGained);
        m.put("timestamp", timestamp);
        m.put("wonRoom", wonRoom);
        return m;
    }

    public static SolveHistoryEntry fromMap(Map<String, Object> m) {
        SolveHistoryEntry e = new SolveHistoryEntry();
        e.puzzleId = m.get("puzzleId") instanceof Number n ? n.intValue() : 0;
        e.puzzleTitle = String.valueOf(m.getOrDefault("puzzleTitle", ""));
        e.mode = String.valueOf(m.getOrDefault("mode", "SOLO"));
        e.score = m.get("score") instanceof Number n ? n.intValue() : 0;
        e.timeMs = m.get("timeMs") instanceof Number n ? n.longValue() : 0L;
        e.attempts = m.get("attempts") instanceof Number n ? n.intValue() : 1;
        e.hintsUsed = m.get("hintsUsed") instanceof Number n ? n.intValue() : 0;
        e.xpGained = m.get("xpGained") instanceof Number n ? n.intValue() : 0;
        e.timestamp = m.get("timestamp") instanceof Number n ? n.longValue() : 0L;
        e.wonRoom = Boolean.TRUE.equals(m.get("wonRoom"));
        return e;
    }
}
