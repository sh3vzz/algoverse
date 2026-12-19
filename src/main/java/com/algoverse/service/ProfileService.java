package com.algoverse.service;

import com.algoverse.dsa.CustomArrayList;
import com.algoverse.model.LinkedAccount;
import com.algoverse.model.PlanTier;
import com.algoverse.model.PuzzleMeta;
import com.algoverse.model.PuzzleRecord;
import com.algoverse.model.User;
import com.algoverse.model.UserSettings;
import com.algoverse.puzzle.PuzzleRegistry;
import com.algoverse.store.GameStore;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Manages user profiles, settings, simulated linked accounts, plan upgrades,
 * demo credit top-ups, badges, and DSA strategy mastery analytics.
 */
public class ProfileService {
    private static final Set<String> VALID_PROVIDERS = Set.of(
            "google", "github", "linkedin", "x", "discord", "instagram"
    );
    private static final String[] STRATEGY_KEYS = {
            "invariants", "decrease", "divide", "dp", "transform", "graph", "greedy", "analysis"
    };

    private final GameStore store;
    private final PuzzleRegistry registry;

    public ProfileService(GameStore store, PuzzleRegistry registry) {
        this.store = store;
        this.registry = registry;
    }

    public Map<String, Object> toPrivateDto(User u) {
        synchronized (store) {
            store.syncDailyLimit(u);
            Map<String, Object> m = buildBaseProfileMap(u);
            m.put("credits", u.credits);
            m.put("planTier", u.planTier.name());
            m.put("planDisplayName", u.planTier.displayName);
            m.put("dailyLimit", u.planTier.dailyLimit);
            m.put("attemptsUsedToday", u.attemptsUsedToday);
            m.put("attemptsLeftToday", u.planTier.dailyLimit < 0
                    ? -1
                    : Math.max(0, u.planTier.dailyLimit - u.attemptsUsedToday));
            m.put("resetInMs", millisUntilMidnight());
            m.put("settings", u.settings.toMap());

            List<Object> linked = new ArrayList<>();
            CustomArrayList<String> keys = u.linkedAccounts.keys();
            for (int i = 0; i < keys.size(); i++) {
                linked.add(u.linkedAccounts.get(keys.get(i)).toMap());
            }
            m.put("linkedAccounts", linked);
            m.put("savedGameIds", u.savedGames.keys().toList());
            m.put("incomingRequestsCount", u.incomingRequests.size());
            m.put("outgoingRequestsCount", u.outgoingRequests.size());
            m.put("activity", u.activity.toList());
            return m;
        }
    }

    public Map<String, Object> toPublicDto(User target, User viewer) {
        synchronized (store) {
            Map<String, Object> m = buildBaseProfileMap(target);
            List<Object> pubLinked = new ArrayList<>();
            CustomArrayList<String> keys = target.linkedAccounts.keys();
            for (int i = 0; i < keys.size(); i++) {
                LinkedAccount acc = target.linkedAccounts.get(keys.get(i));
                if (acc.isPublic) {
                    pubLinked.add(acc.toMap());
                }
            }
            m.put("publicLinkedAccounts", pubLinked);

            List<Object> recent = new ArrayList<>();
            int start = Math.max(0, target.history.size() - 10);
            for (int i = target.history.size() - 1; i >= start; i--) {
                recent.add(target.history.get(i).toMap());
            }
            m.put("recentHistory", recent);

            String status = "NONE";
            if (viewer != null) {
                if (viewer.id.equals(target.id)) {
                    status = "SELF";
                } else if (store.friendGraph.hasEdge(viewer.id, target.id)) {
                    status = "FRIEND";
                } else if (viewer.outgoingRequests.contains(target.id)) {
                    status = "OUTGOING";
                } else if (viewer.incomingRequests.contains(target.id)) {
                    status = "INCOMING";
                }
            }
            m.put("friendshipStatus", status);
            return m;
        }
    }

    private Map<String, Object> buildBaseProfileMap(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        int lvl = u.getLevel();
        m.put("id", u.id);
        m.put("username", u.username);
        m.put("bio", u.bio);
        m.put("avatarId", u.avatarId);
        m.put("xp", u.xp);
        m.put("level", lvl);
        m.put("rankTitle", u.getRankTitle());
        m.put("currentLevelXp", User.xpForLevel(lvl));
        m.put("nextLevelXp", User.xpForLevel(lvl + 1));
        m.put("createdAt", u.createdAt);
        m.put("lastSeenAt", u.lastSeenAt);
        m.put("online", (System.currentTimeMillis() - u.lastSeenAt) < 120_000L);
        m.put("solvedCount", u.getSolvedCount());
        m.put("totalScore", u.getTotalScore());
        m.put("globalRank", store.getGlobalRank(u));
        m.put("roomsPlayed", u.roomsPlayed);
        m.put("roomsWon", u.roomsWon);
        m.put("roomsWithdrawn", u.roomsWithdrawn);
        m.put("currentStreak", u.currentStreak);
        m.put("bestStreak", u.bestStreak);
        m.put("pinnedPuzzleId", u.pinnedPuzzleId);
        m.put("badges", u.badges.toList());
        m.put("mastery", computeMastery(u));
        return m;
    }

    public Map<String, Object> updateProfile(User u, String bio, String avatarId, Integer pinnedPuzzleId) {
        synchronized (store) {
            if (bio != null) {
                String clean = bio.trim();
                if (clean.length() > 240) {
                    clean = clean.substring(0, 240);
                }
                u.bio = clean;
            }
            if (avatarId != null && !avatarId.isBlank()) {
                String av = avatarId.trim();
                if (isValidAvatar(av)) {
                    u.avatarId = av;
                } else {
                    throw new ServiceException(400, "INVALID_AVATAR",
                            "Avatar must be orb-1..orb-8 or a PNG/JPEG/WebP data URI under 150 KB.");
                }
            }
            if (pinnedPuzzleId != null) {
                if (pinnedPuzzleId == 0 || (pinnedPuzzleId >= 1 && pinnedPuzzleId <= 30)) {
                    u.pinnedPuzzleId = pinnedPuzzleId;
                }
            }
            store.save();
            return toPrivateDto(u);
        }
    }

    private boolean isValidAvatar(String av) {
        for (int i = 1; i <= 8; i++) {
            if (("orb-" + i).equals(av)) return true;
        }
        if (av.length() <= 155_000 && (av.startsWith("data:image/png;base64,")
                || av.startsWith("data:image/jpeg;base64,")
                || av.startsWith("data:image/webp;base64,"))) {
            return true;
        }
        return false;
    }

    public Map<String, Object> updateSettings(User u, Map<String, Object> settingsMap) {
        synchronized (store) {
            u.settings = UserSettings.fromMap(settingsMap);
            store.save();
            return toPrivateDto(u);
        }
    }

    public Map<String, Object> linkAccount(User u, String providerRaw, String handleRaw, String urlRaw, boolean isPublic) {
        if (providerRaw == null || handleRaw == null || handleRaw.trim().isEmpty()) {
            throw new ServiceException(400, "INVALID_INPUT", "Provider and handle/email are required.");
        }
        String provider = providerRaw.trim().toLowerCase(Locale.ROOT);
        if (!VALID_PROVIDERS.contains(provider)) {
            throw new ServiceException(400, "INVALID_PROVIDER", "Unsupported provider: " + provider);
        }
        String handle = handleRaw.trim();
        if (handle.length() > 80) handle = handle.substring(0, 80);
        String url = urlRaw == null ? "" : urlRaw.trim();
        if (url.length() > 160) url = url.substring(0, 160);

        synchronized (store) {
            LinkedAccount acc = new LinkedAccount(provider, handle, url, System.currentTimeMillis(), isPublic);
            u.linkedAccounts.put(provider, acc);
            if (!u.firstLinkRewarded) {
                u.firstLinkRewarded = true;
                u.xp += 25;
                u.pushActivity("Linked first account (" + provider + ") +25 XP");
            } else {
                u.pushActivity("Linked " + provider + " account (" + handle + ")");
            }
            evaluateBadges(u);
            store.updateRankIndex(u);
            store.save();
            return toPrivateDto(u);
        }
    }

    public Map<String, Object> unlinkAccount(User u, String providerRaw) {
        String provider = providerRaw == null ? "" : providerRaw.trim().toLowerCase(Locale.ROOT);
        synchronized (store) {
            u.linkedAccounts.remove(provider);
            u.pushActivity("Unlinked " + provider + " account");
            store.save();
            return toPrivateDto(u);
        }
    }

    public List<Map<String, Object>> listPlans() {
        List<Map<String, Object>> plans = new ArrayList<>();
        for (PlanTier t : PlanTier.values()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.name());
            m.put("displayName", t.displayName);
            m.put("dailyLimit", t.dailyLimit);
            m.put("creditCost", t.creditCost);
            m.put("description", t.description);
            plans.add(m);
        }
        return plans;
    }

    public Map<String, Object> purchasePlan(User u, String tierRaw) {
        PlanTier target = PlanTier.fromString(tierRaw);
        synchronized (store) {
            if (target.ordinal() <= u.planTier.ordinal()) {
                throw new ServiceException(400, "PLAN_ALREADY_OWNED",
                        "You already hold the " + u.planTier.displayName + " plan or higher.");
            }
            if (u.credits < target.creditCost) {
                throw new ServiceException(400, "INSUFFICIENT_CREDITS",
                        "Need " + target.creditCost + " CR to upgrade to " + target.displayName
                                + " (you have " + u.credits + " CR). Use Demo Top-Up or solve puzzles to earn more!");
            }
            u.credits -= target.creditCost;
            u.planTier = target;
            u.pushActivity("Upgraded daily plan to " + target.displayName + " (-" + target.creditCost + " CR)");
            store.save();
            return toPrivateDto(u);
        }
    }

    public Map<String, Object> demoTopUpCredits(User u, int amount) {
        int clamped = switch (amount) {
            case 100, 250, 500 -> amount;
            default -> 250;
        };
        synchronized (store) {
            u.credits += clamped;
            u.pushActivity("(Demo Simulation) Added +" + clamped + " Cosmic Credits");
            store.save();
            return toPrivateDto(u);
        }
    }

    public List<String> evaluateBadges(User u) {
        List<String> newlyUnlocked = new ArrayList<>();
        int solved = u.getSolvedCount();
        if (solved >= 1 && u.addBadge("first_launch")) newlyUnlocked.add("first_launch");
        if (solved >= 10 && u.addBadge("explorer_10")) newlyUnlocked.add("explorer_10");
        if (solved >= 30 && u.addBadge("grandmaster_30")) newlyUnlocked.add("grandmaster_30");
        if (u.roomsWon >= 1 && u.addBadge("room_champion")) newlyUnlocked.add("room_champion");
        if (!u.linkedAccounts.isEmpty() && u.addBadge("social_link")) newlyUnlocked.add("social_link");
        if (u.currentStreak >= 3 && u.addBadge("streak_3")) newlyUnlocked.add("streak_3");

        boolean easyAll = true, medAll = true, hardAll = true, purist = false;
        for (int id = 1; id <= 30; id++) {
            PuzzleRecord rec = u.puzzleRecords.get(id);
            boolean ok = rec != null && rec.solved;
            if (ok && rec.hintsUsedBest == 0) {
                purist = true;
            }
            if (id <= 10 && !ok) easyAll = false;
            else if (id > 10 && id <= 20 && !ok) medAll = false;
            else if (id > 20 && !ok) hardAll = false;
        }
        if (purist && u.addBadge("purist")) newlyUnlocked.add("purist");
        if (easyAll && u.addBadge("easy_clear")) newlyUnlocked.add("easy_clear");
        if (medAll && u.addBadge("medium_clear")) newlyUnlocked.add("medium_clear");
        if (hardAll && u.addBadge("hard_clear")) newlyUnlocked.add("hard_clear");
        return newlyUnlocked;
    }

    public Map<String, Object> computeMastery(User u) {
        Map<String, int[]> counts = new LinkedHashMap<>();
        for (String k : STRATEGY_KEYS) counts.put(k, new int[]{0, 0});
        CustomArrayList<PuzzleMeta> all = registry.all();
        for (int i = 0; i < all.size(); i++) {
            PuzzleMeta meta = all.get(i);
            int[] pair = counts.get(meta.strategyKey);
            if (pair == null) continue;
            pair[1]++;
            PuzzleRecord rec = u.puzzleRecords.get(meta.id);
            if (rec != null && rec.solved) {
                pair[0]++;
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, int[]> e : counts.entrySet()) {
            int s = e.getValue()[0], t = e.getValue()[1];
            int pct = t == 0 ? 0 : (int) Math.round((s * 100.0) / t);
            out.put(e.getKey(), Map.of("solved", s, "total", t, "percent", pct));
        }
        return out;
    }

    public static void updateDailyStreak(User u) {
        String today = LocalDate.now().toString();
        String yesterday = LocalDate.now().minusDays(1).toString();
        if (today.equals(u.lastSolveDate)) {
            if (u.currentStreak == 0) u.currentStreak = 1;
        } else if (yesterday.equals(u.lastSolveDate)) {
            u.currentStreak += 1;
            u.lastSolveDate = today;
        } else {
            u.currentStreak = 1;
            u.lastSolveDate = today;
        }
        if (u.currentStreak > u.bestStreak) {
            u.bestStreak = u.currentStreak;
        }
    }

    private static long millisUntilMidnight() {
        ZonedDateTime now = ZonedDateTime.now(ZoneId.systemDefault());
        ZonedDateTime midnight = now.toLocalDate().plusDays(1).atStartOfDay(ZoneId.systemDefault());
        return Math.max(0L, midnight.toInstant().toEpochMilli() - now.toInstant().toEpochMilli());
    }
}
