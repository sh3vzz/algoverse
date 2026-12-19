package com.algoverse.model;

import com.algoverse.dsa.CustomArrayList;
import com.algoverse.dsa.CustomQueue;

/**
 * Competitive multiplayer room supporting custom or difficulty-filtered random puzzles,
 * validity duration, locked entry once started, live leader tracking, and skip/withdraw rules.
 */
public class Room {
    public String code;
    public String name;
    public String creatorId;
    public String creatorUsername;
    public String status = "WAITING"; // WAITING, IN_PROGRESS, COMPLETED, EXPIRED
    public long createdAt;
    public long expiresAt;
    public int validityMinutes = 15;
    public long startedAt = 0L;
    public long countdownEndsAt = 0L;
    public long completedAt = 0L;

    public String puzzleSelectionMode = "RANDOM"; // CUSTOM or RANDOM
    public String difficultyFilter = "MIXED";     // EASY, MEDIUM, HARD, MIXED
    public int targetWinCount = 3;
    public int maxPlayers = 4;
    public boolean isPublic = true;
    public boolean allowHints = true;

    public CustomArrayList<Integer> puzzleIds = new CustomArrayList<>();
    public CustomArrayList<RoomPlayer> players = new CustomArrayList<>();

    public String winnerId;
    public String winnerUsername;
    public long winnerTimeMs;

    public CustomQueue<ChatMessage> chat = new CustomQueue<>();

    public RoomPlayer findPlayer(String userId) {
        for (int i = 0; i < players.size(); i++) {
            RoomPlayer p = players.get(i);
            if (p.userId.equals(userId)) {
                return p;
            }
        }
        return null;
    }

    public void addChat(ChatMessage msg) {
        chat.enqueue(msg);
        while (chat.size() > 60) {
            chat.dequeue();
        }
    }
}
