package com.algoverse.puzzle;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Unified dispatcher routing interactive actions, validation, and algorithm solutions across all 30 puzzles.
 */
public class PuzzleEngine {
    public Map<String, Object> startActionState(int puzzleId) {
        if (puzzleId <= 10) return EasyPuzzleSolvers.startActionState(puzzleId);
        if (puzzleId <= 20) return MediumPuzzleSolvers.startActionState(puzzleId);
        return new LinkedHashMap<>();
    }

    public Map<String, Object> handleAction(int puzzleId, Map<String, Object> state, Map<String, Object> payload) {
        if (puzzleId <= 10) return EasyPuzzleSolvers.handleAction(puzzleId, state, payload);
        if (puzzleId <= 20) return MediumPuzzleSolvers.handleAction(puzzleId, state, payload);
        throw new IllegalArgumentException("Puzzle #" + puzzleId + " has no interactive action endpoint");
    }

    public PuzzleResult validate(int puzzleId, Map<String, Object> submission, Map<String, Object> actionState) {
        Map<String, Object> sub = submission == null ? new LinkedHashMap<>() : submission;
        Map<String, Object> act = actionState == null ? new LinkedHashMap<>() : actionState;
        if (puzzleId >= 1 && puzzleId <= 10) return EasyPuzzleSolvers.validate(puzzleId, sub, act);
        if (puzzleId >= 11 && puzzleId <= 20) return MediumPuzzleSolvers.validate(puzzleId, sub, act);
        if (puzzleId >= 21 && puzzleId <= 30) return HardPuzzleSolvers.validate(puzzleId, sub);
        return new PuzzleResult(false, false, 0, "Invalid puzzle ID: " + puzzleId);
    }

    public Map<String, Object> solve(int puzzleId) {
        if (puzzleId >= 1 && puzzleId <= 10) return EasyPuzzleSolvers.solve(puzzleId);
        if (puzzleId >= 11 && puzzleId <= 20) return MediumPuzzleSolvers.solve(puzzleId);
        if (puzzleId >= 21 && puzzleId <= 30) return HardPuzzleSolvers.solve(puzzleId);
        throw new IllegalArgumentException("Invalid puzzle ID: " + puzzleId);
    }
}
