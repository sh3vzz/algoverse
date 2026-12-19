package com.algoverse.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Persisted mid-puzzle state allowing a user to resume an unfinished solo puzzle later.
 */
public class SavedGame {
    public int puzzleId;
    public Map<String, Object> state = new LinkedHashMap<>();
    public Map<String, Object> actionState = new LinkedHashMap<>();
    public long elapsedMs;
    public int moves;
    public int freeHintsUsed;
    public int paidHintsUsed;
    public List<Integer> revealedHints = new ArrayList<>();
    public boolean solutionRevealed;
    public long savedAt;

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("puzzleId", puzzleId);
        m.put("state", state);
        m.put("actionState", actionState);
        m.put("elapsedMs", elapsedMs);
        m.put("moves", moves);
        m.put("freeHintsUsed", freeHintsUsed);
        m.put("paidHintsUsed", paidHintsUsed);
        m.put("revealedHints", revealedHints);
        m.put("solutionRevealed", solutionRevealed);
        m.put("savedAt", savedAt);
        return m;
    }

    @SuppressWarnings("unchecked")
    public static SavedGame fromMap(Map<String, Object> m) {
        SavedGame g = new SavedGame();
        g.puzzleId = m.get("puzzleId") instanceof Number n ? n.intValue() : 0;
        if (m.get("state") instanceof Map<?, ?> st) {
            g.state = new LinkedHashMap<>((Map<String, Object>) st);
        }
        if (m.get("actionState") instanceof Map<?, ?> ast) {
            g.actionState = new LinkedHashMap<>((Map<String, Object>) ast);
        }
        g.elapsedMs = m.get("elapsedMs") instanceof Number n ? n.longValue() : 0L;
        g.moves = m.get("moves") instanceof Number n ? n.intValue() : 0;
        g.freeHintsUsed = m.get("freeHintsUsed") instanceof Number n ? n.intValue() : 0;
        g.paidHintsUsed = m.get("paidHintsUsed") instanceof Number n ? n.intValue() : 0;
        if (m.get("revealedHints") instanceof List<?> rh) {
            for (Object o : rh) {
                if (o instanceof Number n) {
                    g.revealedHints.add(n.intValue());
                }
            }
        }
        g.solutionRevealed = Boolean.TRUE.equals(m.get("solutionRevealed"));
        g.savedAt = m.get("savedAt") instanceof Number n ? n.longValue() : 0L;
        return g;
    }
}
