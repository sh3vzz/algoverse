package com.algoverse.model;

import com.algoverse.dsa.CustomArrayList;
import com.algoverse.dsa.CustomHashMap;
import com.algoverse.dsa.CustomLinkedList;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Permanent AlgoVerse user account containing progression, DSA-backed records,
 * settings, linked accounts, friend requests, and active solo run state.
 */
public class User {
    public String id;
    public String username;
    public String passwordHash;
    public String passwordSalt;
    public String bio = "Exploring the algorithmic cosmos.";
    public String avatarId = "orb-1";
    public long xp = 0L;
    public int credits = 150;
    public long createdAt;
    public long lastSeenAt;

    public PlanTier planTier = PlanTier.CADET;
    public int attemptsUsedToday = 0;
    public String lastAttemptDate = "";

    public int currentStreak = 0;
    public int bestStreak = 0;
    public String lastSolveDate = "";

    public int roomsPlayed = 0;
    public int roomsWon = 0;
    public int roomsWithdrawn = 0;
    public int pinnedPuzzleId = 0;
    public boolean firstLinkRewarded = false;

    public UserSettings settings = new UserSettings();
    public CustomHashMap<String, LinkedAccount> linkedAccounts = new CustomHashMap<>();
    public CustomHashMap<Integer, PuzzleRecord> puzzleRecords = new CustomHashMap<>();
    public CustomHashMap<Integer, SavedGame> savedGames = new CustomHashMap<>();
    public CustomArrayList<String> incomingRequests = new CustomArrayList<>();
    public CustomArrayList<String> outgoingRequests = new CustomArrayList<>();
    public CustomArrayList<SolveHistoryEntry> history = new CustomArrayList<>();
    public CustomLinkedList<String> activity = new CustomLinkedList<>();
    public CustomArrayList<String> badges = new CustomArrayList<>();

    // Transient in-memory solo run (not persisted unless saved via SavedGame)
    public ActiveSoloRun activeSoloRun;

    public static final class ActiveSoloRun {
        public int puzzleId;
        public long startedAt;
        public long baseElapsedMs;
        public int freeHintsUsed;
        public int paidHintsUsed;
        public List<Integer> revealedHints = new ArrayList<>();
        public boolean solutionRevealed;
        public Map<String, Object> actionState = new LinkedHashMap<>();
    }

    /** Computes current level from XP: Level L starts at (L-1)^2 * 100 XP. */
    public int getLevel() {
        return (int) (1 + Math.floor(Math.sqrt(Math.max(0L, xp) / 100.0)));
    }

    public static long xpForLevel(int level) {
        long l = Math.max(1, level) - 1L;
        return l * l * 100L;
    }

    public String getRankTitle() {
        int lvl = getLevel();
        if (lvl >= 19) return "Quantum Architect";
        if (lvl >= 14) return "Flight Director";
        if (lvl >= 10) return "Commander";
        if (lvl >= 7) return "Pilot";
        if (lvl >= 5) return "Astrogator";
        if (lvl >= 3) return "Navigator";
        if (lvl >= 2) return "Scout";
        return "Cadet";
    }

    public int getSolvedCount() {
        int count = 0;
        CustomArrayList<PuzzleRecord> recs = puzzleRecords.values();
        for (int i = 0; i < recs.size(); i++) {
            if (recs.get(i).solved) {
                count++;
            }
        }
        return count;
    }

    public int getTotalScore() {
        int sum = 0;
        CustomArrayList<PuzzleRecord> recs = puzzleRecords.values();
        for (int i = 0; i < recs.size(); i++) {
            sum += recs.get(i).bestScore;
        }
        return sum;
    }

    public int getTotalAttempts() {
        int sum = 0;
        CustomArrayList<PuzzleRecord> recs = puzzleRecords.values();
        for (int i = 0; i < recs.size(); i++) {
            sum += recs.get(i).attempts;
        }
        return sum;
    }

    public boolean hasPlayedAnyPuzzle() {
        return getTotalAttempts() > 0 || !history.isEmpty() || getSolvedCount() > 0;
    }

    public void pushActivity(String message) {
        activity.addFirst(message);
        while (activity.size() > 40) {
            activity.removeLast();
        }
    }

    public boolean addBadge(String badgeId) {
        if (!badges.contains(badgeId)) {
            badges.add(badgeId);
            return true;
        }
        return false;
    }

    public Map<String, Object> toStorageMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("username", username);
        m.put("passwordHash", passwordHash);
        m.put("passwordSalt", passwordSalt);
        m.put("bio", bio);
        m.put("avatarId", avatarId);
        m.put("xp", xp);
        m.put("credits", credits);
        m.put("createdAt", createdAt);
        m.put("lastSeenAt", lastSeenAt);
        m.put("planTier", planTier.name());
        m.put("attemptsUsedToday", attemptsUsedToday);
        m.put("lastAttemptDate", lastAttemptDate);
        m.put("currentStreak", currentStreak);
        m.put("bestStreak", bestStreak);
        m.put("lastSolveDate", lastSolveDate);
        m.put("roomsPlayed", roomsPlayed);
        m.put("roomsWon", roomsWon);
        m.put("roomsWithdrawn", roomsWithdrawn);
        m.put("pinnedPuzzleId", pinnedPuzzleId);
        m.put("firstLinkRewarded", firstLinkRewarded);
        m.put("settings", settings.toMap());

        Map<String, Object> la = new LinkedHashMap<>();
        CustomArrayList<String> laKeys = linkedAccounts.keys();
        for (int i = 0; i < laKeys.size(); i++) {
            String k = laKeys.get(i);
            la.put(k, linkedAccounts.get(k).toMap());
        }
        m.put("linkedAccounts", la);

        Map<String, Object> pr = new LinkedHashMap<>();
        CustomArrayList<Integer> prKeys = puzzleRecords.keys();
        for (int i = 0; i < prKeys.size(); i++) {
            Integer pid = prKeys.get(i);
            pr.put(String.valueOf(pid), puzzleRecords.get(pid).toMap());
        }
        m.put("puzzleRecords", pr);

        Map<String, Object> sg = new LinkedHashMap<>();
        CustomArrayList<Integer> sgKeys = savedGames.keys();
        for (int i = 0; i < sgKeys.size(); i++) {
            Integer pid = sgKeys.get(i);
            sg.put(String.valueOf(pid), savedGames.get(pid).toMap());
        }
        m.put("savedGames", sg);

        m.put("incomingRequests", incomingRequests.toList());
        m.put("outgoingRequests", outgoingRequests.toList());

        List<Object> hist = new ArrayList<>();
        for (int i = 0; i < history.size(); i++) {
            hist.add(history.get(i).toMap());
        }
        m.put("history", hist);
        m.put("activity", activity.toList());
        m.put("badges", badges.toList());
        return m;
    }

    @SuppressWarnings("unchecked")
    public static User fromStorageMap(Map<String, Object> m) {
        User u = new User();
        u.id = String.valueOf(m.get("id"));
        u.username = String.valueOf(m.get("username"));
        u.passwordHash = String.valueOf(m.get("passwordHash"));
        u.passwordSalt = String.valueOf(m.get("passwordSalt"));
        u.bio = String.valueOf(m.getOrDefault("bio", u.bio));
        u.avatarId = String.valueOf(m.getOrDefault("avatarId", "orb-1"));
        u.xp = m.get("xp") instanceof Number n ? n.longValue() : 0L;
        u.credits = m.get("credits") instanceof Number n ? n.intValue() : 150;
        u.createdAt = m.get("createdAt") instanceof Number n ? n.longValue() : System.currentTimeMillis();
        u.lastSeenAt = m.get("lastSeenAt") instanceof Number n ? n.longValue() : u.createdAt;
        u.planTier = PlanTier.fromString(String.valueOf(m.getOrDefault("planTier", "CADET")));
        u.attemptsUsedToday = m.get("attemptsUsedToday") instanceof Number n ? n.intValue() : 0;
        u.lastAttemptDate = String.valueOf(m.getOrDefault("lastAttemptDate", ""));
        u.currentStreak = m.get("currentStreak") instanceof Number n ? n.intValue() : 0;
        u.bestStreak = m.get("bestStreak") instanceof Number n ? n.intValue() : 0;
        u.lastSolveDate = String.valueOf(m.getOrDefault("lastSolveDate", ""));
        u.roomsPlayed = m.get("roomsPlayed") instanceof Number n ? n.intValue() : 0;
        u.roomsWon = m.get("roomsWon") instanceof Number n ? n.intValue() : 0;
        u.roomsWithdrawn = m.get("roomsWithdrawn") instanceof Number n ? n.intValue() : 0;
        u.pinnedPuzzleId = m.get("pinnedPuzzleId") instanceof Number n ? n.intValue() : 0;
        u.firstLinkRewarded = Boolean.TRUE.equals(m.get("firstLinkRewarded"));
        if (m.get("settings") instanceof Map<?, ?> sm) {
            u.settings = UserSettings.fromMap((Map<String, Object>) sm);
        }
        if (m.get("linkedAccounts") instanceof Map<?, ?> lam) {
            for (Map.Entry<?, ?> e : lam.entrySet()) {
                if (e.getValue() instanceof Map<?, ?> vm) {
                    u.linkedAccounts.put(String.valueOf(e.getKey()), LinkedAccount.fromMap((Map<String, Object>) vm));
                }
            }
        }
        if (m.get("puzzleRecords") instanceof Map<?, ?> prm) {
            for (Map.Entry<?, ?> e : prm.entrySet()) {
                if (e.getValue() instanceof Map<?, ?> vm) {
                    int pid = Integer.parseInt(String.valueOf(e.getKey()));
                    u.puzzleRecords.put(pid, PuzzleRecord.fromMap((Map<String, Object>) vm));
                }
            }
        }
        if (m.get("savedGames") instanceof Map<?, ?> sgm) {
            for (Map.Entry<?, ?> e : sgm.entrySet()) {
                if (e.getValue() instanceof Map<?, ?> vm) {
                    int pid = Integer.parseInt(String.valueOf(e.getKey()));
                    u.savedGames.put(pid, SavedGame.fromMap((Map<String, Object>) vm));
                }
            }
        }
        if (m.get("incomingRequests") instanceof List<?> ir) {
            for (Object o : ir) u.incomingRequests.add(String.valueOf(o));
        }
        if (m.get("outgoingRequests") instanceof List<?> or) {
            for (Object o : or) u.outgoingRequests.add(String.valueOf(o));
        }
        if (m.get("history") instanceof List<?> hl) {
            for (Object o : hl) {
                if (o instanceof Map<?, ?> hm) {
                    u.history.add(SolveHistoryEntry.fromMap((Map<String, Object>) hm));
                }
            }
        }
        if (m.get("activity") instanceof List<?> al) {
            for (Object o : al) u.activity.addLast(String.valueOf(o));
        }
        if (m.get("badges") instanceof List<?> bl) {
            for (Object o : bl) u.badges.add(String.valueOf(o));
        }
        return u;
    }
}
