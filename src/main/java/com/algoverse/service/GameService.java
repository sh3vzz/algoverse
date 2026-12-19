package com.algoverse.service;

import com.algoverse.dsa.CustomArrayList;
import com.algoverse.dsa.CustomMaxHeap;
import com.algoverse.dsa.SortingAlgorithms;
import com.algoverse.model.PuzzleMeta;
import com.algoverse.model.PuzzleRecord;
import com.algoverse.model.SavedGame;
import com.algoverse.model.SolveHistoryEntry;
import com.algoverse.model.User;
import com.algoverse.puzzle.PuzzleEngine;
import com.algoverse.puzzle.PuzzleRegistry;
import com.algoverse.puzzle.PuzzleResult;
import com.algoverse.store.GameStore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Solo puzzle lifecycle (new / resume / replay), daily limit enforcement,
 * 3-free + paid hint progression, relative speed scoring, XP/credits, and leaderboards.
 */
public class GameService {
    private final GameStore store;
    private final PuzzleRegistry registry;
    private final PuzzleEngine engine;
    private final ProfileService profileService;

    public GameService(GameStore store, PuzzleRegistry registry, PuzzleEngine engine, ProfileService profileService) {
        this.store = store;
        this.registry = registry;
        this.engine = engine;
        this.profileService = profileService;
    }

    public List<Map<String, Object>> listPuzzlesForUser(User u) {
        synchronized (store) {
            List<Map<String, Object>> list = new ArrayList<>(30);
            CustomArrayList<PuzzleMeta> all = registry.all();
            for (int i = 0; i < all.size(); i++) {
                PuzzleMeta meta = all.get(i);
                Map<String, Object> m = meta.toSummaryMap();
                PuzzleRecord rec = u.puzzleRecords.get(meta.id);
                boolean hasSaved = u.savedGames.containsKey(meta.id);
                String status = hasSaved ? "IN_PROGRESS" : (rec != null && rec.solved ? "SOLVED" : "UNPLAYED");
                m.put("status", status);
                m.put("solved", rec != null && rec.solved);
                m.put("attempts", rec != null ? rec.attempts : 0);
                m.put("bestScore", rec != null ? rec.bestScore : 0);
                m.put("bestTimeMs", rec != null && rec.bestTimeMs != Long.MAX_VALUE ? rec.bestTimeMs : null);
                m.put("hasSavedGame", hasSaved);
                list.add(m);
            }
            return list;
        }
    }

    public Map<String, Object> getPuzzleDetailForUser(User u, int id) {
        PuzzleMeta meta = requirePuzzle(id);
        synchronized (store) {
            Map<String, Object> d = meta.toDetailMap(registry.getPuzzleData(id));
            PuzzleRecord rec = u.puzzleRecords.get(id);
            SavedGame sg = u.savedGames.get(id);
            d.put("hasSavedGame", sg != null);
            d.put("savedElapsedMs", sg != null ? sg.elapsedMs : 0L);
            d.put("savedMoves", sg != null ? sg.moves : 0);
            d.put("record", rec != null ? rec.toMap() : new PuzzleRecord(id).toMap());
            d.put("solutionUnlocked", (rec != null && rec.solved)
                    || (sg != null && sg.solutionRevealed)
                    || (u.activeSoloRun != null && u.activeSoloRun.puzzleId == id && u.activeSoloRun.solutionRevealed));
            return d;
        }
    }

    public Map<String, Object> startSolo(User u, int puzzleId, String modeRaw) {
        PuzzleMeta meta = requirePuzzle(puzzleId);
        String mode = modeRaw == null ? "new" : modeRaw.trim().toLowerCase();

        synchronized (store) {
            store.syncDailyLimit(u);
            long now = System.currentTimeMillis();

            if ("resume".equals(mode) && u.savedGames.containsKey(puzzleId)) {
                SavedGame sg = u.savedGames.get(puzzleId);
                User.ActiveSoloRun run = new User.ActiveSoloRun();
                run.puzzleId = puzzleId;
                run.startedAt = now;
                run.baseElapsedMs = sg.elapsedMs;
                run.freeHintsUsed = sg.freeHintsUsed;
                run.paidHintsUsed = sg.paidHintsUsed;
                run.revealedHints = new ArrayList<>(sg.revealedHints);
                run.solutionRevealed = sg.solutionRevealed;
                run.actionState = sg.actionState != null && !sg.actionState.isEmpty()
                        ? new LinkedHashMap<>(sg.actionState)
                        : engine.startActionState(puzzleId);
                u.activeSoloRun = run;

                return buildRunDto(u, meta, run, sg.state, sg.elapsedMs, sg.moves, true);
            }

            // New or Replay consumes 1 daily attempt
            if (u.planTier.dailyLimit >= 0 && u.attemptsUsedToday >= u.planTier.dailyLimit) {
                throw new ServiceException(403, "LIMIT_REACHED",
                        "Daily playing limit reached (" + u.planTier.dailyLimit + "/" + u.planTier.dailyLimit
                                + "). Upgrade your plan in Playing Limit to continue today!");
            }

            u.attemptsUsedToday++;
            u.savedGames.remove(puzzleId);
            PuzzleRecord rec = u.puzzleRecords.get(puzzleId);
            if (rec == null) {
                rec = new PuzzleRecord(puzzleId);
                u.puzzleRecords.put(puzzleId, rec);
            }
            rec.attempts++;

            User.ActiveSoloRun run = new User.ActiveSoloRun();
            run.puzzleId = puzzleId;
            run.startedAt = now;
            run.baseElapsedMs = 0L;
            run.actionState = engine.startActionState(puzzleId);
            u.activeSoloRun = run;
            store.updateRankIndex(u);
            store.save();

            return buildRunDto(u, meta, run, null, 0L, 0, false);
        }
    }

    public Map<String, Object> saveSolo(User u, int puzzleId, Map<String, Object> state, long elapsedMs, int moves) {
        requirePuzzle(puzzleId);
        synchronized (store) {
            SavedGame sg = new SavedGame();
            sg.puzzleId = puzzleId;
            sg.state = state == null ? new LinkedHashMap<>() : new LinkedHashMap<>(state);
            sg.elapsedMs = Math.max(0L, elapsedMs);
            sg.moves = Math.max(0, moves);
            sg.savedAt = System.currentTimeMillis();
            if (u.activeSoloRun != null && u.activeSoloRun.puzzleId == puzzleId) {
                sg.freeHintsUsed = u.activeSoloRun.freeHintsUsed;
                sg.paidHintsUsed = u.activeSoloRun.paidHintsUsed;
                sg.revealedHints = new ArrayList<>(u.activeSoloRun.revealedHints);
                sg.solutionRevealed = u.activeSoloRun.solutionRevealed;
                sg.actionState = new LinkedHashMap<>(u.activeSoloRun.actionState);
            }
            u.savedGames.put(puzzleId, sg);
            store.save();
            return Map.of("saved", true, "puzzleId", puzzleId, "elapsedMs", sg.elapsedMs);
        }
    }

    public Map<String, Object> actionSolo(User u, int puzzleId, Map<String, Object> payload) {
        requirePuzzle(puzzleId);
        synchronized (store) {
            if (u.activeSoloRun == null || u.activeSoloRun.puzzleId != puzzleId) {
                User.ActiveSoloRun run = new User.ActiveSoloRun();
                run.puzzleId = puzzleId;
                run.startedAt = System.currentTimeMillis();
                run.actionState = engine.startActionState(puzzleId);
                u.activeSoloRun = run;
            }
            try {
                Map<String, Object> next = engine.handleAction(puzzleId, u.activeSoloRun.actionState, payload);
                return sanitizeActionState(puzzleId, next);
            } catch (IllegalArgumentException ex) {
                throw new ServiceException(400, "INVALID_ACTION", ex.getMessage());
            }
        }
    }

    public Map<String, Object> requestHintSolo(User u, int puzzleId, boolean confirmPaid) {
        PuzzleMeta meta = requirePuzzle(puzzleId);
        synchronized (store) {
            if (u.activeSoloRun == null || u.activeSoloRun.puzzleId != puzzleId) {
                throw new ServiceException(400, "NO_ACTIVE_RUN", "Start the puzzle first before requesting a hint.");
            }
            User.ActiveSoloRun run = u.activeSoloRun;
            int nextIdx = run.freeHintsUsed + run.paidHintsUsed;
            if (nextIdx >= meta.hints.size()) {
                throw new ServiceException(400, "NO_MORE_HINTS", "All hints for this puzzle have already been revealed.");
            }
            if (nextIdx >= 3) {
                int cost = (nextIdx == 3) ? 30 : 60;
                if (!confirmPaid) {
                    Map<String, Object> ask = new LinkedHashMap<>();
                    ask.put("requiresPayment", true);
                    ask.put("cost", cost);
                    ask.put("hintIndex", nextIdx);
                    ask.put("isSolution", nextIdx == 4);
                    ask.put("credits", u.credits);
                    return ask;
                }
                if (u.credits < cost) {
                    throw new ServiceException(400, "INSUFFICIENT_CREDITS",
                            "Need " + cost + " Cosmic Credits to unlock this hint (balance: " + u.credits + " CR).");
                }
                u.credits -= cost;
                run.paidHintsUsed++;
                if (nextIdx == 4) {
                    run.solutionRevealed = true;
                }
            } else {
                run.freeHintsUsed++;
            }
            run.revealedHints.add(nextIdx);
            store.save();

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("requiresPayment", false);
            res.put("hintIndex", nextIdx);
            res.put("hintText", meta.hints.get(nextIdx));
            res.put("isSolution", nextIdx == 4);
            res.put("freeHintsRemaining", Math.max(0, 3 - run.freeHintsUsed));
            res.put("credits", u.credits);
            res.put("revealedHints", getRevealedHintItems(meta, run.revealedHints));
            return res;
        }
    }

    public Map<String, Object> submitSolo(User u, int puzzleId, Map<String, Object> submission, long clientElapsedMs) {
        PuzzleMeta meta = requirePuzzle(puzzleId);
        synchronized (store) {
            User.ActiveSoloRun run = u.activeSoloRun;
            if (run == null || run.puzzleId != puzzleId) {
                run = new User.ActiveSoloRun();
                run.puzzleId = puzzleId;
                run.startedAt = System.currentTimeMillis() - Math.max(1000L, clientElapsedMs);
                run.actionState = engine.startActionState(puzzleId);
                u.activeSoloRun = run;
            }
            PuzzleResult result = engine.validate(puzzleId, submission, run.actionState);
            if (!result.correct) {
                Map<String, Object> fail = new LinkedHashMap<>();
                fail.put("correct", false);
                fail.put("feedback", result.feedback);
                fail.put("details", result.details);
                return fail;
            }

            long now = System.currentTimeMillis();
            long serverElapsed = run.baseElapsedMs + Math.max(500L, now - run.startedAt - 3000L);
            long elapsedMs = clientElapsedMs > 0
                    ? Math.max(500L, Math.min(clientElapsedMs, serverElapsed + 5000L))
                    : serverElapsed;
            if (clientElapsedMs > 0 && clientElapsedMs < serverElapsed - 5000L) {
                elapsedMs = Math.max(500L, serverElapsed);
            }

            ScoreComputation comp = computeRelativeScore(u, meta, elapsedMs, result.optimal,
                    run.freeHintsUsed, run.paidHintsUsed, run.solutionRevealed);

            PuzzleRecord rec = u.puzzleRecords.get(puzzleId);
            if (rec == null) {
                rec = new PuzzleRecord(puzzleId);
                rec.attempts = 1;
                u.puzzleRecords.put(puzzleId, rec);
            }
            boolean firstTimeSolve = !rec.solved;
            int xpGain = (int) Math.max(15, Math.round(comp.score * (firstTimeSolve ? 0.30 : 0.15)));
            int creditsGain = firstTimeSolve ? (int) Math.round(comp.score * 0.05) + 15 : 10;

            rec.solved = true;
            rec.lastScore = comp.score;
            rec.lastTimeMs = elapsedMs;
            rec.lastSolvedAt = now;
            if (comp.score > rec.bestScore) rec.bestScore = comp.score;
            if (elapsedMs < rec.bestTimeMs) rec.bestTimeMs = elapsedMs;
            int hintsTotal = run.freeHintsUsed + run.paidHintsUsed;
            if (firstTimeSolve || hintsTotal < rec.hintsUsedBest) rec.hintsUsedBest = hintsTotal;
            if (result.moves > 0 && (rec.bestMoves == 0 || result.moves < rec.bestMoves)) {
                rec.bestMoves = result.moves;
            }

            int oldLevel = u.getLevel();
            u.xp += xpGain;
            u.credits += creditsGain;
            int newLevel = u.getLevel();
            ProfileService.updateDailyStreak(u);

            SolveHistoryEntry hist = new SolveHistoryEntry();
            hist.puzzleId = puzzleId;
            hist.puzzleTitle = meta.title;
            hist.mode = "SOLO";
            hist.score = comp.score;
            hist.timeMs = elapsedMs;
            hist.attempts = rec.attempts;
            hist.hintsUsed = hintsTotal;
            hist.xpGained = xpGain;
            hist.timestamp = now;
            hist.wonRoom = false;
            u.history.add(hist);

            u.pushActivity("Solved #" + puzzleId + " " + meta.title + " (" + comp.score + " pts, +" + xpGain + " XP)");
            u.savedGames.remove(puzzleId);
            u.activeSoloRun = null;

            List<String> newBadges = profileService.evaluateBadges(u);
            store.updateRankIndex(u);
            store.save();

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("correct", true);
            res.put("optimal", result.optimal);
            res.put("moves", result.moves);
            res.put("feedback", result.feedback);
            res.put("timeMs", elapsedMs);
            res.put("score", comp.score);
            res.put("baseScore", comp.baseScore);
            res.put("speedBonus", comp.speedBonus);
            res.put("recordBonus", comp.recordBonus);
            res.put("efficiencyBonus", comp.efficiencyBonus);
            res.put("hintPenalty", comp.hintPenalty);
            res.put("isNewSpeedRecord", comp.isNewRecord);
            res.put("rankOnPuzzle", comp.rankOnPuzzle);
            res.put("totalSolversOnPuzzle", comp.totalSolvers);
            res.put("percentileFaster", comp.percentileFaster);
            res.put("compliment", pickCompliment(comp, result.optimal));
            res.put("xpGained", xpGain);
            res.put("creditsGained", creditsGain);
            res.put("leveledUp", newLevel > oldLevel);
            res.put("newLevel", newLevel);
            res.put("newBadges", newBadges);
            res.put("solutionExplanation", meta.solutionExplanation);
            res.put("user", profileService.toPrivateDto(u));
            return res;
        }
    }

    public Map<String, Object> getSolution(User u, int puzzleId) {
        PuzzleMeta meta = requirePuzzle(puzzleId);
        synchronized (store) {
            PuzzleRecord rec = u.puzzleRecords.get(puzzleId);
            SavedGame sg = u.savedGames.get(puzzleId);
            boolean unlocked = (rec != null && rec.solved)
                    || (sg != null && sg.solutionRevealed)
                    || (u.activeSoloRun != null && u.activeSoloRun.puzzleId == puzzleId && u.activeSoloRun.solutionRevealed);
            if (!unlocked) {
                throw new ServiceException(403, "SOLUTION_LOCKED",
                        "Solve this puzzle or unlock the final Solution Hint to inspect the algorithm trace.");
            }
            Map<String, Object> sol = engine.solve(puzzleId);
            sol.put("puzzleId", puzzleId);
            sol.put("title", meta.title);
            sol.put("strategy", meta.strategy);
            sol.put("complexity", meta.complexity);
            sol.put("explanation", meta.solutionExplanation);
            return sol;
        }
    }

    public Map<String, Object> getScoreboard(User viewer) {
        synchronized (store) {
            // Personal records
            List<Map<String, Object>> personal = new ArrayList<>();
            CustomArrayList<PuzzleMeta> all = registry.all();
            for (int i = 0; i < all.size(); i++) {
                PuzzleMeta meta = all.get(i);
                PuzzleRecord rec = viewer.puzzleRecords.get(meta.id);
                if (rec != null && (rec.attempts > 0 || rec.solved)) {
                    Map<String, Object> r = rec.toMap();
                    r.put("title", meta.title);
                    r.put("difficulty", meta.difficulty);
                    personal.add(r);
                }
            }

            // Global leaderboard via CustomMaxHeap + SortingAlgorithms.mergeSort (only users who played >= 1 puzzle)
            CustomArrayList<User> activeUsers = new CustomArrayList<>();
            CustomMaxHeap<User> heap = new CustomMaxHeap<>((a, b) -> {
                int c = Integer.compare(a.getTotalScore(), b.getTotalScore());
                if (c != 0) return c;
                c = Long.compare(a.xp, b.xp);
                if (c != 0) return c;
                return b.username.compareToIgnoreCase(a.username);
            });
            CustomArrayList<User> allUsers = store.usersById.values();
            for (int i = 0; i < allUsers.size(); i++) {
                User u = allUsers.get(i);
                if (u.hasPlayedAnyPuzzle()) {
                    heap.insert(u);
                }
            }
            CustomArrayList<User> top = heap.topK(100);
            SortingAlgorithms.mergeSort(top, (a, b) -> {
                int c = Integer.compare(b.getTotalScore(), a.getTotalScore());
                if (c != 0) return c;
                c = Long.compare(b.xp, a.xp);
                if (c != 0) return c;
                c = Integer.compare(b.getSolvedCount(), a.getSolvedCount());
                if (c != 0) return c;
                return a.username.compareToIgnoreCase(b.username);
            });

            List<Map<String, Object>> global = new ArrayList<>();
            for (int i = 0; i < top.size(); i++) {
                User u = top.get(i);
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("rank", i + 1);
                row.put("userId", u.id);
                row.put("username", u.username);
                row.put("avatarId", u.avatarId);
                row.put("level", u.getLevel());
                row.put("rankTitle", u.getRankTitle());
                row.put("totalScore", u.getTotalScore());
                row.put("xp", u.xp);
                row.put("solvedCount", u.getSolvedCount());
                row.put("roomsWon", u.roomsWon);
                global.add(row);
            }

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("personal", personal);
            res.put("global", global);
            res.put("viewerRank", store.getGlobalRank(viewer));
            res.put("totalActivePlayers", heap.size());
            return res;
        }
    }

    public Map<String, Object> getPuzzleLeaderboard(int puzzleId) {
        PuzzleMeta meta = requirePuzzle(puzzleId);
        synchronized (store) {
            record Entry(User user, PuzzleRecord rec) {}
            CustomMaxHeap<Entry> heap = new CustomMaxHeap<>((a, b) -> {
                int c = Integer.compare(a.rec.bestScore, b.rec.bestScore);
                if (c != 0) return c;
                return Long.compare(b.rec.bestTimeMs, a.rec.bestTimeMs);
            });
            CustomArrayList<User> allUsers = store.usersById.values();
            for (int i = 0; i < allUsers.size(); i++) {
                User u = allUsers.get(i);
                PuzzleRecord rec = u.puzzleRecords.get(puzzleId);
                if (rec != null && rec.solved) {
                    heap.insert(new Entry(u, rec));
                }
            }
            CustomArrayList<Entry> top = heap.topK(50);
            SortingAlgorithms.mergeSort(top, (a, b) -> {
                int c = Integer.compare(b.rec.bestScore, a.rec.bestScore);
                if (c != 0) return c;
                c = Long.compare(a.rec.bestTimeMs, b.rec.bestTimeMs);
                if (c != 0) return c;
                c = Integer.compare(a.rec.attempts, b.rec.attempts);
                if (c != 0) return c;
                return a.user.username.compareToIgnoreCase(b.user.username);
            });

            List<Map<String, Object>> rows = new ArrayList<>();
            for (int i = 0; i < top.size(); i++) {
                Entry e = top.get(i);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("rank", i + 1);
                m.put("userId", e.user.id);
                m.put("username", e.user.username);
                m.put("avatarId", e.user.avatarId);
                m.put("level", e.user.getLevel());
                m.put("score", e.rec.bestScore);
                m.put("bestTimeMs", e.rec.bestTimeMs);
                m.put("attempts", e.rec.attempts);
                m.put("hintsUsed", e.rec.hintsUsedBest);
                rows.add(m);
            }
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("puzzleId", puzzleId);
            res.put("title", meta.title);
            res.put("difficulty", meta.difficulty);
            res.put("entries", rows);
            return res;
        }
    }

    public Map<String, Object> getDsaMetrics() {
        synchronized (store) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("usersMapSize", store.usersById.size());
            m.put("usersMapBuckets", store.usersById.getBucketCount());
            m.put("usersMapLoadFactor", Math.round(store.usersById.getLoadFactor() * 1000.0) / 1000.0);
            m.put("trieWords", store.userTrie.wordCount());
            m.put("avlSize", store.globalRankTree.size());
            m.put("avlHeight", store.globalRankTree.height());
            m.put("friendGraphVertices", store.friendGraph.vertexCount());
            m.put("friendGraphEdges", store.friendGraph.edgeCount());
            m.put("activeRooms", store.roomsByCode.size());
            m.put("puzzlesIndexed", registry.count());
            return m;
        }
    }

    // --- Shared Score & Helpers ---

    public ScoreComputation computeRelativeScore(
            User player, PuzzleMeta meta, long elapsedMs, boolean optimal,
            int freeHints, int paidHints, boolean solutionRevealed
    ) {
        double otherSumSec = 0.0;
        long otherBestMs = Long.MAX_VALUE;
        int otherCount = 0;
        int fasterThanCount = 0;
        int rank = 1;

        CustomArrayList<User> all = store.usersById.values();
        for (int i = 0; i < all.size(); i++) {
            User other = all.get(i);
            if (other.id.equals(player.id)) continue;
            PuzzleRecord rec = other.puzzleRecords.get(meta.id);
            if (rec != null && rec.solved && rec.bestTimeMs < Long.MAX_VALUE) {
                otherCount++;
                otherSumSec += rec.bestTimeMs / 1000.0;
                if (rec.bestTimeMs < otherBestMs) otherBestMs = rec.bestTimeMs;
                if (rec.bestTimeMs < elapsedMs) {
                    rank++;
                } else {
                    fasterThanCount++;
                }
            }
        }

        double userSec = Math.max(1.0, elapsedMs / 1000.0);
        double refAvgSec = otherCount > 0 ? (otherSumSec / otherCount) : meta.parTimeSeconds;
        int base = switch (meta.difficulty) {
            case "HARD" -> 1000;
            case "MEDIUM" -> 750;
            default -> 500;
        };
        double speedRatio = Math.max(0.30, Math.min(2.50, refAvgSec / userSec));
        int speedBonus = (int) Math.round(base * 0.60 * speedRatio);
        boolean isNewRecord = otherCount > 0 && elapsedMs < otherBestMs;
        int recordBonus = isNewRecord ? 250 : 0;
        int efficiencyBonus = optimal ? 150 : 0;
        int hintPenalty = freeHints * 25 + paidHints * 80;

        int score = solutionRevealed
                ? 100
                : Math.max(100, base + speedBonus + recordBonus + efficiencyBonus - hintPenalty);
        int percentileFaster = otherCount == 0 ? 100 : (int) Math.round((fasterThanCount * 100.0) / otherCount);
        return new ScoreComputation(score, base, speedBonus, recordBonus, efficiencyBonus, hintPenalty,
                isNewRecord, rank, otherCount + 1, percentileFaster);
    }

    public static final class ScoreComputation {
        public final int score, baseScore, speedBonus, recordBonus, efficiencyBonus, hintPenalty;
        public final boolean isNewRecord;
        public final int rankOnPuzzle, totalSolvers, percentileFaster;

        ScoreComputation(int score, int baseScore, int speedBonus, int recordBonus, int efficiencyBonus,
                         int hintPenalty, boolean isNewRecord, int rankOnPuzzle, int totalSolvers, int percentileFaster) {
            this.score = score;
            this.baseScore = baseScore;
            this.speedBonus = speedBonus;
            this.recordBonus = recordBonus;
            this.efficiencyBonus = efficiencyBonus;
            this.hintPenalty = hintPenalty;
            this.isNewRecord = isNewRecord;
            this.rankOnPuzzle = rankOnPuzzle;
            this.totalSolvers = totalSolvers;
            this.percentileFaster = percentileFaster;
        }
    }

    public static Map<String, Object> sanitizeActionState(int puzzleId, Map<String, Object> state) {
        if (state == null) return new LinkedHashMap<>();
        Map<String, Object> copy = new LinkedHashMap<>(state);
        if (puzzleId == 11) {
            copy.remove("secretStack");
        }
        return copy;
    }

    public static List<Map<String, Object>> getRevealedHintItems(PuzzleMeta meta, List<Integer> indices) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (indices == null) return out;
        for (int idx : indices) {
            if (idx >= 0 && idx < meta.hints.size()) {
                out.add(Map.of(
                        "index", idx,
                        "text", meta.hints.get(idx),
                        "isSolution", idx == 4
                ));
            }
        }
        return out;
    }

    private String pickCompliment(ScoreComputation c, boolean optimal) {
        if (c.isNewRecord) return "WARP-SPEED RECORD! New Fastest Solver!";
        if (c.percentileFaster >= 85 && optimal) return "QUANTUM GENIUS! Blazingly Optimal!";
        if (c.percentileFaster >= 60) return "STELLAR EXECUTION! Outpaced the Fleet!";
        if (optimal) return "FLAWLESS ALGORITHM! Optimal Complexity!";
        return "MISSION COMPLETE! Puzzle Conquered!";
    }

    private Map<String, Object> buildRunDto(
            User u, PuzzleMeta meta, User.ActiveSoloRun run,
            Map<String, Object> savedState, long elapsedMs, int moves, boolean resumed
    ) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("resumed", resumed);
        res.put("puzzle", meta.toDetailMap(registry.getPuzzleData(meta.id)));
        res.put("savedState", savedState);
        res.put("elapsedMs", elapsedMs);
        res.put("moves", moves);
        res.put("freeHintsRemaining", Math.max(0, 3 - run.freeHintsUsed));
        res.put("revealedHints", getRevealedHintItems(meta, run.revealedHints));
        res.put("solutionRevealed", run.solutionRevealed);
        res.put("actionState", sanitizeActionState(meta.id, run.actionState));
        res.put("user", profileService.toPrivateDto(u));
        return res;
    }

    public PuzzleMeta requirePuzzle(int id) {
        PuzzleMeta meta = registry.get(id);
        if (meta == null) {
            throw new ServiceException(404, "PUZZLE_NOT_FOUND", "Puzzle #" + id + " does not exist.");
        }
        return meta;
    }
}
