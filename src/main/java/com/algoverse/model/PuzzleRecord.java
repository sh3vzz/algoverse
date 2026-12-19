package com.algoverse.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Per-puzzle performance summary for a single user.
 */
public class PuzzleRecord {
    public int puzzleId;
    public boolean solved;
    public int attempts;
    public int bestScore;
    public int lastScore;
    public long bestTimeMs = Long.MAX_VALUE;
    public long lastTimeMs;
    public int bestMoves;
    public int hintsUsedBest;
    public long lastSolvedAt;

    public PuzzleRecord() {}

    public PuzzleRecord(int puzzleId) {
        this.puzzleId = puzzleId;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("puzzleId", puzzleId);
        m.put("solved", solved);
        m.put("attempts", attempts);
        m.put("bestScore", bestScore);
        m.put("lastScore", lastScore);
        m.put("bestTimeMs", bestTimeMs == Long.MAX_VALUE ? null : bestTimeMs);
        m.put("lastTimeMs", lastTimeMs);
        m.put("bestMoves", bestMoves);
        m.put("hintsUsedBest", hintsUsedBest);
        m.put("lastSolvedAt", lastSolvedAt);
        return m;
    }

    public static PuzzleRecord fromMap(Map<String, Object> m) {
        PuzzleRecord r = new PuzzleRecord();
        r.puzzleId = numInt(m.get("puzzleId"), 0);
        r.solved = Boolean.TRUE.equals(m.get("solved"));
        r.attempts = numInt(m.get("attempts"), 0);
        r.bestScore = numInt(m.get("bestScore"), 0);
        r.lastScore = numInt(m.get("lastScore"), 0);
        Object bt = m.get("bestTimeMs");
        r.bestTimeMs = bt instanceof Number n ? n.longValue() : Long.MAX_VALUE;
        r.lastTimeMs = numLong(m.get("lastTimeMs"), 0L);
        r.bestMoves = numInt(m.get("bestMoves"), 0);
        r.hintsUsedBest = numInt(m.get("hintsUsedBest"), 0);
        r.lastSolvedAt = numLong(m.get("lastSolvedAt"), 0L);
        return r;
    }

    private static int numInt(Object o, int def) {
        return o instanceof Number n ? n.intValue() : def;
    }

    private static long numLong(Object o, long def) {
        return o instanceof Number n ? n.longValue() : def;
    }
}
