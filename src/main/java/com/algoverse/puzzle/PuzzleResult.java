package com.algoverse.puzzle;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Result returned by server-side puzzle validation.
 */
public class PuzzleResult {
    public final boolean correct;
    public final boolean optimal;
    public final int moves;
    public final String feedback;
    public final Map<String, Object> details;

    public PuzzleResult(boolean correct, boolean optimal, int moves, String feedback) {
        this(correct, optimal, moves, feedback, new LinkedHashMap<>());
    }

    public PuzzleResult(boolean correct, boolean optimal, int moves, String feedback, Map<String, Object> details) {
        this.correct = correct;
        this.optimal = optimal;
        this.moves = moves;
        this.feedback = feedback;
        this.details = details == null ? new LinkedHashMap<>() : details;
    }
}
