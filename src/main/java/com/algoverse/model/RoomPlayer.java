package com.algoverse.model;

import com.algoverse.dsa.CustomArrayList;
import com.algoverse.dsa.CustomHashMap;
import com.algoverse.dsa.CustomQueue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-player state inside a competitive multiplayer room, featuring a {@link CustomQueue}
 * for skip-and-complete-at-end puzzle rotation.
 */
public class RoomPlayer {
    public String userId;
    public String username;
    public String avatarId;
    public int level;
    public boolean ready;
    public String status = "PLAYING"; // PLAYING, FINISHED, WITHDRAWN

    public CustomQueue<Integer> pendingQueue = new CustomQueue<>();
    public CustomHashMap<Integer, Integer> skippedIds = new CustomHashMap<>();
    public CustomArrayList<Integer> solvedIds = new CustomArrayList<>();

    public int freeHintsUsed = 0;
    public int paidHintsUsed = 0;
    public int currentPuzzleFreeHints = 0;
    public int currentPuzzlePaidHints = 0;
    public List<Integer> currentPuzzleRevealedHints = new ArrayList<>();
    public boolean currentPuzzleSolutionRevealed = false;
    public long currentPuzzleStartedAt = 0L;
    public Map<String, Object> currentPuzzleActionState = new LinkedHashMap<>();

    public long finishedAt = 0L;
    public long totalTimeMs = 0L;
    public int roomScore = 0;
    public int xpDelta = 0;
    public int creditsDelta = 0;
    public long joinedAt = 0L;
    public int placement = 0;

    public Integer getCurrentPuzzleId() {
        return pendingQueue.isEmpty() ? null : pendingQueue.peek();
    }

    /**
     * Player can withdraw once they have skipped at least once (i.e. tried moving uncompleted puzzle to the end)
     * or only 1 puzzle remains and it was skipped/attempted.
     */
    public boolean isCanWithdraw(String roomStatus) {
        if (!"IN_PROGRESS".equals(roomStatus) || !"PLAYING".equals(status)) {
            return false;
        }
        Integer cur = getCurrentPuzzleId();
        if (cur == null) {
            return false;
        }
        if (skippedIds.getOrDefault(cur, 0) >= 1) {
            return true;
        }
        if (pendingQueue.size() == 1 && !skippedIds.isEmpty()) {
            return true;
        }
        // Also allow withdraw if every remaining puzzle in queue has been skipped at least once
        List<Integer> list = pendingQueue.toList();
        if (list.isEmpty()) return false;
        for (Integer pid : list) {
            if (skippedIds.getOrDefault(pid, 0) < 1) {
                return false;
            }
        }
        return true;
    }

    public Map<String, Object> toPublicMap(int targetWinCount, String roomStatus) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", userId);
        m.put("username", username);
        m.put("avatarId", avatarId);
        m.put("level", level);
        m.put("ready", ready);
        m.put("status", status);
        m.put("solvedCount", solvedIds.size());
        m.put("targetWinCount", targetWinCount);
        m.put("solvedIds", solvedIds.toList());
        m.put("currentPuzzleId", getCurrentPuzzleId());
        m.put("pendingQueue", pendingQueue.toList());
        Map<String, Integer> skips = new LinkedHashMap<>();
        CustomArrayList<Integer> skKeys = skippedIds.keys();
        for (int i = 0; i < skKeys.size(); i++) {
            Integer pid = skKeys.get(i);
            skips.put(String.valueOf(pid), skippedIds.get(pid));
        }
        m.put("skippedIds", skips);
        m.put("roomScore", roomScore);
        m.put("totalTimeMs", totalTimeMs);
        m.put("finishedAt", finishedAt);
        m.put("placement", placement);
        m.put("xpDelta", xpDelta);
        m.put("creditsDelta", creditsDelta);
        m.put("canWithdraw", isCanWithdraw(roomStatus));
        return m;
    }
}
