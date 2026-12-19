package com.algoverse.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Metadata and book reference for one of the 30 algorithmic puzzles (#1-#30, pp. 32-39).
 */
public class PuzzleMeta {
    public final int id;
    public final String title;
    public final int bookPage;
    public final int hintPage;
    public final int solutionPage;
    public final String difficulty;   // EASY, MEDIUM, HARD
    public final String strategy;
    public final String strategyKey;  // invariants, decrease, divide, dp, transform, graph, greedy, analysis
    public final String complexity;
    public final int parTimeSeconds;
    public final String statement;
    public final String objective;
    public final String tutorial;
    public final List<String> hints;  // 5 hints: indices 0..2 free, 3 paid (30 CR), 4 full solution (60 CR)
    public final String solutionExplanation;
    public final String musicTitle;
    public final String optimalInfo;

    public PuzzleMeta(
            int id,
            String title,
            int bookPage,
            int hintPage,
            int solutionPage,
            String difficulty,
            String strategy,
            String strategyKey,
            String complexity,
            int parTimeSeconds,
            String statement,
            String objective,
            String tutorial,
            List<String> hints,
            String solutionExplanation,
            String musicTitle,
            String optimalInfo
    ) {
        this.id = id;
        this.title = title;
        this.bookPage = bookPage;
        this.hintPage = hintPage;
        this.solutionPage = solutionPage;
        this.difficulty = difficulty;
        this.strategy = strategy;
        this.strategyKey = strategyKey;
        this.complexity = complexity;
        this.parTimeSeconds = parTimeSeconds;
        this.statement = statement;
        this.objective = objective;
        this.tutorial = tutorial;
        this.hints = hints;
        this.solutionExplanation = solutionExplanation;
        this.musicTitle = musicTitle;
        this.optimalInfo = optimalInfo;
    }

    public Map<String, Object> toSummaryMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("title", title);
        m.put("bookPage", bookPage);
        m.put("hintPage", hintPage);
        m.put("solutionPage", solutionPage);
        m.put("difficulty", difficulty);
        m.put("strategy", strategy);
        m.put("strategyKey", strategyKey);
        m.put("complexity", complexity);
        m.put("parTimeSeconds", parTimeSeconds);
        m.put("statement", statement);
        m.put("objective", objective);
        m.put("musicTitle", musicTitle);
        m.put("optimalInfo", optimalInfo);
        return m;
    }

    public Map<String, Object> toDetailMap(Map<String, Object> puzzleData) {
        Map<String, Object> m = toSummaryMap();
        m.put("tutorial", tutorial);
        m.put("freeHintsCount", 3);
        m.put("data", puzzleData);
        return m;
    }
}
