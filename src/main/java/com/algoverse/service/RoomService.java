package com.algoverse.service;

import com.algoverse.dsa.CustomArrayList;
import com.algoverse.dsa.CustomMaxHeap;
import com.algoverse.dsa.SortingAlgorithms;
import com.algoverse.model.ChatMessage;
import com.algoverse.model.PuzzleMeta;
import com.algoverse.model.PuzzleRecord;
import com.algoverse.model.Room;
import com.algoverse.model.RoomPlayer;
import com.algoverse.model.SolveHistoryEntry;
import com.algoverse.model.User;
import com.algoverse.puzzle.PuzzleEngine;
import com.algoverse.puzzle.PuzzleRegistry;
import com.algoverse.puzzle.PuzzleResult;
import com.algoverse.store.GameStore;
import com.algoverse.util.JsonUtil;
import com.algoverse.util.SecurityUtil;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Real-time multiplayer room engine using Server-Sent Events (SSE),
 * non-friend admission checks, CustomQueue puzzle skip-and-return rotation,
 * live CustomMaxHeap leader extraction, and heavy-penalty withdrawal.
 */
public class RoomService {
    public static final class SseClient {
        public final String userId;
        private final OutputStream out;
        private final Runnable closer;
        public volatile boolean closed = false;

        public SseClient(String userId, OutputStream out, Runnable closer) {
            this.userId = userId;
            this.out = out;
            this.closer = closer;
        }

        public synchronized void sendEvent(String eventName, String jsonData) throws IOException {
            if (closed) throw new IOException("Closed");
            String frame = "event: " + eventName + "\ndata: " + jsonData + "\n\n";
            out.write(frame.getBytes(StandardCharsets.UTF_8));
            out.flush();
        }

        public synchronized void sendPing() throws IOException {
            if (closed) throw new IOException("Closed");
            out.write(": ping\n\n".getBytes(StandardCharsets.UTF_8));
            out.flush();
        }

        public void closeQuietly() {
            closed = true;
            try {
                closer.run();
            } catch (Exception ignored) {
            }
        }
    }

    private final GameStore store;
    private final PuzzleRegistry registry;
    private final PuzzleEngine engine;
    private final ProfileService profileService;
    private final GameService gameService;

    private final ConcurrentHashMap<String, CopyOnWriteArrayList<SseClient>> subscribers = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler;
    private final SecureRandom rng = new SecureRandom();
    private final AtomicLong chatSeq = new AtomicLong(1);

    public RoomService(GameStore store, PuzzleRegistry registry, PuzzleEngine engine,
                       ProfileService profileService, GameService gameService) {
        this.store = store;
        this.registry = registry;
        this.engine = engine;
        this.profileService = profileService;
        this.gameService = gameService;

        this.scheduler = Executors.newScheduledThreadPool(2, r -> {
            Thread t = new Thread(r, "algoverse-room-scheduler");
            t.setDaemon(true);
            return t;
        });
        this.scheduler.scheduleAtFixedRate(this::sendHeartbeats, 15, 15, TimeUnit.SECONDS);
        this.scheduler.scheduleAtFixedRate(this::checkExpirations, 2, 2, TimeUnit.SECONDS);
    }

    public void shutdown() {
        scheduler.shutdownNow();
        for (CopyOnWriteArrayList<SseClient> list : subscribers.values()) {
            for (SseClient c : list) {
                c.closeQuietly();
            }
        }
        subscribers.clear();
    }

    public void registerSubscriber(String codeRaw, SseClient client) {
        String code = normalizeCode(codeRaw);
        Room room;
        String jsonPayload;
        synchronized (store) {
            room = requireRoom(code);
            jsonPayload = JsonUtil.stringify(buildRoomDto(room, client.userId));
        }
        subscribers.computeIfAbsent(code, k -> new CopyOnWriteArrayList<>()).add(client);
        try {
            client.sendEvent("room_state", jsonPayload);
        } catch (IOException e) {
            removeSubscriber(code, client);
        }
    }

    public void removeSubscriber(String codeRaw, SseClient client) {
        String code = normalizeCode(codeRaw);
        CopyOnWriteArrayList<SseClient> list = subscribers.get(code);
        if (list != null) {
            list.remove(client);
        }
        client.closeQuietly();
    }

    public Map<String, Object> createRoom(User creator, Map<String, Object> req) {
        String name = JsonUtil.str(req, "name", creator.username + "'s Arena").trim();
        if (name.isEmpty()) name = creator.username + "'s Arena";
        if (name.length() > 40) name = name.substring(0, 40);

        String mode = JsonUtil.str(req, "puzzleSelectionMode", "RANDOM").trim().toUpperCase(Locale.ROOT);
        if (!"CUSTOM".equals(mode)) mode = "RANDOM";

        String diffFilter = JsonUtil.str(req, "difficultyFilter", "MIXED").trim().toUpperCase(Locale.ROOT);
        if (!"EASY".equals(diffFilter) && !"MEDIUM".equals(diffFilter) && !"HARD".equals(diffFilter)) {
            diffFilter = "MIXED";
        }

        int validityMin = Math.max(5, Math.min(60, JsonUtil.integer(req, "validityMinutes", 15)));
        int maxPlayers = Math.max(2, Math.min(8, JsonUtil.integer(req, "maxPlayers", 4)));
        int targetWinCount = Math.max(1, Math.min(10, JsonUtil.integer(req, "targetWinCount", 3)));
        boolean isPublic = JsonUtil.bool(req, "isPublic", true);
        boolean allowHints = JsonUtil.bool(req, "allowHints", true);

        CustomArrayList<Integer> chosenIds = new CustomArrayList<>();
        if ("CUSTOM".equals(mode)) {
            List<Integer> rawIds = JsonUtil.intList(req.get("puzzleIds"));
            for (int pid : rawIds) {
                if (pid >= 1 && pid <= 30 && !chosenIds.contains(pid)) {
                    chosenIds.add(pid);
                }
            }
            if (chosenIds.isEmpty()) {
                throw new ServiceException(400, "NO_PUZZLES", "Select at least 1 puzzle for a custom room.");
            }
            targetWinCount = Math.max(1, Math.min(targetWinCount, chosenIds.size()));
        } else {
            List<Integer> pool = new ArrayList<>();
            CustomArrayList<PuzzleMeta> all = registry.all();
            for (int i = 0; i < all.size(); i++) {
                PuzzleMeta m = all.get(i);
                if ("MIXED".equals(diffFilter) || m.difficulty.equals(diffFilter)) {
                    pool.add(m.id);
                }
            }
            // Fisher-Yates shuffle
            for (int i = pool.size() - 1; i > 0; i--) {
                int j = rng.nextInt(i + 1);
                int tmp = pool.get(i);
                pool.set(i, pool.get(j));
                pool.set(j, tmp);
            }
            targetWinCount = Math.max(1, Math.min(targetWinCount, pool.size()));
            for (int i = 0; i < targetWinCount; i++) {
                chosenIds.add(pool.get(i));
            }
        }

        synchronized (store) {
            String code = SecurityUtil.generateRoomCode();
            while (store.roomsByCode.containsKey(code)) {
                code = SecurityUtil.generateRoomCode();
            }
            long now = System.currentTimeMillis();
            Room room = new Room();
            room.code = code;
            room.name = name;
            room.creatorId = creator.id;
            room.creatorUsername = creator.username;
            room.status = "WAITING";
            room.createdAt = now;
            room.validityMinutes = validityMin;
            room.expiresAt = now + validityMin * 60_000L;
            room.puzzleSelectionMode = mode;
            room.difficultyFilter = diffFilter;
            room.targetWinCount = targetWinCount;
            room.maxPlayers = maxPlayers;
            room.isPublic = isPublic;
            room.allowHints = allowHints;
            room.puzzleIds = chosenIds;

            RoomPlayer host = new RoomPlayer();
            host.userId = creator.id;
            host.username = creator.username;
            host.avatarId = creator.avatarId;
            host.level = creator.getLevel();
            host.ready = true;
            host.joinedAt = now;
            room.players.add(host);
            room.addChat(sysMsg(creator.username + " opened room " + code + " (" + targetWinCount + " puzzles)."));

            store.roomsByCode.put(code, room);
            return buildRoomDto(room, creator.id);
        }
    }

    public List<Map<String, Object>> listOpenRandomRooms(User viewer) {
        synchronized (store) {
            long now = System.currentTimeMillis();
            List<Map<String, Object>> out = new ArrayList<>();
            CustomArrayList<Room> rooms = store.roomsByCode.values();
            for (int i = 0; i < rooms.size(); i++) {
                Room r = rooms.get(i);
                if (!"WAITING".equals(r.status) || !r.isPublic || now >= r.expiresAt) continue;
                if (r.players.size() >= r.maxPlayers) continue;
                if (r.creatorId.equals(viewer.id)) continue;
                if (store.friendGraph.hasEdge(viewer.id, r.creatorId)) continue; // non-friends only!

                Map<String, Object> m = new LinkedHashMap<>();
                m.put("code", r.code);
                m.put("name", r.name);
                m.put("creatorUsername", r.creatorUsername);
                m.put("playerCount", r.players.size());
                m.put("maxPlayers", r.maxPlayers);
                m.put("targetWinCount", r.targetWinCount);
                m.put("difficultyFilter", r.difficultyFilter);
                m.put("puzzleSelectionMode", r.puzzleSelectionMode);
                m.put("expiresAt", r.expiresAt);
                m.put("allowHints", r.allowHints);
                out.add(m);
            }
            return out;
        }
    }

    public Map<String, Object> getRoomState(User viewer, String codeRaw) {
        String code = normalizeCode(codeRaw);
        synchronized (store) {
            Room room = requireRoom(code);
            return buildRoomDto(room, viewer.id);
        }
    }

    public Map<String, Object> joinRoom(User user, String codeRaw) {
        String code = normalizeCode(codeRaw);
        Map<String, Object> dto;
        synchronized (store) {
            Room room = requireRoom(code);
            long now = System.currentTimeMillis();
            if (now >= room.expiresAt && "WAITING".equals(room.status)) {
                room.status = "EXPIRED";
                throw new ServiceException(400, "ROOM_EXPIRED", "This room's validity duration has expired.");
            }
            RoomPlayer existing = room.findPlayer(user.id);
            if (existing != null) {
                return buildRoomDto(room, user.id);
            }
            if (!"WAITING".equals(room.status)) {
                throw new ServiceException(400, "ROOM_LOCKED",
                        "This room has already started — no more players can join it.");
            }
            if (room.players.size() >= room.maxPlayers) {
                throw new ServiceException(400, "ROOM_FULL", "This room is already full.");
            }
            if (store.friendGraph.hasEdge(user.id, room.creatorId)) {
                throw new ServiceException(403, "FRIEND_BLOCKED",
                        "Random-match rooms can only be joined by non-friends. Enter a room code created by another player!");
            }

            RoomPlayer p = new RoomPlayer();
            p.userId = user.id;
            p.username = user.username;
            p.avatarId = user.avatarId;
            p.level = user.getLevel();
            p.ready = false;
            p.joinedAt = now;
            room.players.add(p);
            room.addChat(sysMsg(user.username + " joined the arena."));
            dto = buildRoomDto(room, user.id);
        }
        broadcastRoom(code);
        return dto;
    }

    public Map<String, Object> leaveRoom(User user, String codeRaw) {
        String code = normalizeCode(codeRaw);
        boolean empty = false;
        synchronized (store) {
            Room room = requireRoom(code);
            RoomPlayer p = room.findPlayer(user.id);
            if (p == null) {
                return Map.of("left", true);
            }
            if ("IN_PROGRESS".equals(room.status) && "PLAYING".equals(p.status)) {
                throw new ServiceException(400, "USE_WITHDRAW",
                        "Match is in progress! Use Skip & Withdraw to forfeit.");
            }
            room.players.removeValue(p);
            room.addChat(sysMsg(user.username + " left the room."));
            if (room.players.isEmpty()) {
                store.roomsByCode.remove(code);
                empty = true;
            } else if (room.creatorId.equals(user.id)) {
                RoomPlayer nextHost = room.players.get(0);
                room.creatorId = nextHost.userId;
                room.creatorUsername = nextHost.username;
                nextHost.ready = true;
                room.addChat(sysMsg(nextHost.username + " is now the room host."));
            }
        }
        if (!empty) {
            broadcastRoom(code);
        }
        return Map.of("left", true);
    }

    public Map<String, Object> toggleReady(User user, String codeRaw) {
        String code = normalizeCode(codeRaw);
        Map<String, Object> dto;
        synchronized (store) {
            Room room = requireRoom(code);
            if (!"WAITING".equals(room.status)) {
                throw new ServiceException(400, "INVALID_STATE", "Cannot change ready state after match started.");
            }
            RoomPlayer p = requirePlayer(room, user.id);
            p.ready = !p.ready;
            dto = buildRoomDto(room, user.id);
        }
        broadcastRoom(code);
        return dto;
    }

    public Map<String, Object> kickPlayer(User host, String codeRaw, String targetId) {
        String code = normalizeCode(codeRaw);
        Map<String, Object> dto;
        synchronized (store) {
            Room room = requireRoom(code);
            if (!room.creatorId.equals(host.id)) {
                throw new ServiceException(403, "FORBIDDEN", "Only the room host can remove players.");
            }
            if (!"WAITING".equals(room.status)) {
                throw new ServiceException(400, "INVALID_STATE", "Cannot remove players after match starts.");
            }
            RoomPlayer target = room.findPlayer(targetId);
            if (target == null || target.userId.equals(host.id)) {
                throw new ServiceException(404, "PLAYER_NOT_FOUND", "Target player not found.");
            }
            room.players.removeValue(target);
            room.addChat(sysMsg(target.username + " was removed by the host."));
            dto = buildRoomDto(room, host.id);
        }
        broadcastRoom(code);
        return dto;
    }

    public Map<String, Object> sendChat(User user, String codeRaw, String textRaw) {
        String code = normalizeCode(codeRaw);
        String text = textRaw == null ? "" : textRaw.trim();
        if (text.isEmpty()) {
            throw new ServiceException(400, "EMPTY_CHAT", "Message cannot be empty.");
        }
        if (text.length() > 200) text = text.substring(0, 200);
        Map<String, Object> dto;
        synchronized (store) {
            Room room = requireRoom(code);
            requirePlayer(room, user.id);
            room.addChat(new ChatMessage(
                    "MSG-" + chatSeq.getAndIncrement(),
                    user.id,
                    user.username,
                    text,
                    System.currentTimeMillis(),
                    false
            ));
            dto = buildRoomDto(room, user.id);
        }
        broadcastRoom(code);
        return dto;
    }

    public Map<String, Object> startRoom(User host, String codeRaw) {
        String code = normalizeCode(codeRaw);
        Map<String, Object> dto;
        synchronized (store) {
            Room room = requireRoom(code);
            if (!room.creatorId.equals(host.id)) {
                throw new ServiceException(403, "FORBIDDEN", "Only the host can start the room.");
            }
            if (!"WAITING".equals(room.status)) {
                throw new ServiceException(400, "ALREADY_STARTED", "Room has already started.");
            }
            if (room.players.size() < 2) {
                throw new ServiceException(400, "NOT_ENOUGH_PLAYERS",
                        "At least 2 players must join before starting a competitive match.");
            }
            long now = System.currentTimeMillis();
            if (now >= room.expiresAt) {
                room.status = "EXPIRED";
                throw new ServiceException(400, "ROOM_EXPIRED", "Room validity duration expired.");
            }

            // Check daily limits for all participants before charging
            for (int i = 0; i < room.players.size(); i++) {
                User pu = store.usersById.get(room.players.get(i).userId);
                if (pu != null) {
                    store.syncDailyLimit(pu);
                    if (pu.planTier.dailyLimit >= 0 && pu.attemptsUsedToday >= pu.planTier.dailyLimit) {
                        throw new ServiceException(403, "PLAYER_LIMIT_REACHED",
                                pu.username + " has 0 daily attempts remaining.");
                    }
                }
            }
            for (int i = 0; i < room.players.size(); i++) {
                User pu = store.usersById.get(room.players.get(i).userId);
                if (pu != null) {
                    pu.attemptsUsedToday++;
                }
            }

            room.status = "IN_PROGRESS";
            room.startedAt = now;
            room.countdownEndsAt = now + 3000L;
            room.expiresAt = Math.max(room.expiresAt, now + room.validityMinutes * 60_000L);

            for (int i = 0; i < room.players.size(); i++) {
                RoomPlayer rp = room.players.get(i);
                rp.status = "PLAYING";
                rp.pendingQueue.clear();
                for (int j = 0; j < room.puzzleIds.size(); j++) {
                    rp.pendingQueue.enqueue(room.puzzleIds.get(j));
                }
                initActivePuzzleForPlayer(rp, room.countdownEndsAt);
            }
            room.addChat(sysMsg("Match started! Room is now locked — 3s launch countdown!"));
            store.save();
            dto = buildRoomDto(room, host.id);
        }
        broadcastRoom(code);
        return dto;
    }

    public Map<String, Object> roomAction(User user, String codeRaw, Map<String, Object> payload) {
        String code = normalizeCode(codeRaw);
        synchronized (store) {
            Room room = requireRoom(code);
            if (!"IN_PROGRESS".equals(room.status)) {
                throw new ServiceException(400, "NOT_IN_PROGRESS", "Match is not currently active.");
            }
            RoomPlayer rp = requirePlayingPlayer(room, user.id);
            Integer pid = rp.getCurrentPuzzleId();
            if (pid == null) throw new ServiceException(400, "NO_ACTIVE_PUZZLE", "No active puzzle.");
            try {
                Map<String, Object> next = engine.handleAction(pid, rp.currentPuzzleActionState, payload);
                return GameService.sanitizeActionState(pid, next);
            } catch (IllegalArgumentException ex) {
                throw new ServiceException(400, "INVALID_ACTION", ex.getMessage());
            }
        }
    }

    public Map<String, Object> roomHint(User user, String codeRaw, boolean confirmPaid) {
        String code = normalizeCode(codeRaw);
        synchronized (store) {
            Room room = requireRoom(code);
            if (!"IN_PROGRESS".equals(room.status)) {
                throw new ServiceException(400, "NOT_IN_PROGRESS", "Match is not active.");
            }
            if (!room.allowHints) {
                throw new ServiceException(403, "HINTS_DISABLED", "Hints are disabled in this competitive room.");
            }
            RoomPlayer rp = requirePlayingPlayer(room, user.id);
            Integer pid = rp.getCurrentPuzzleId();
            if (pid == null) throw new ServiceException(400, "NO_ACTIVE_PUZZLE", "No active puzzle.");
            PuzzleMeta meta = gameService.requirePuzzle(pid);

            int nextIdx = rp.currentPuzzleFreeHints + rp.currentPuzzlePaidHints;
            if (nextIdx >= meta.hints.size()) {
                throw new ServiceException(400, "NO_MORE_HINTS", "All hints for this puzzle are already revealed.");
            }
            if (nextIdx >= 3) {
                int cost = (nextIdx == 3) ? 30 : 60;
                if (!confirmPaid) {
                    return Map.of(
                            "requiresPayment", true,
                            "cost", cost,
                            "hintIndex", nextIdx,
                            "isSolution", nextIdx == 4,
                            "credits", user.credits
                    );
                }
                if (user.credits < cost) {
                    throw new ServiceException(400, "INSUFFICIENT_CREDITS",
                            "Need " + cost + " CR for this hint (balance: " + user.credits + " CR).");
                }
                user.credits -= cost;
                rp.currentPuzzlePaidHints++;
                rp.paidHintsUsed++;
                if (nextIdx == 4) rp.currentPuzzleSolutionRevealed = true;
            } else {
                rp.currentPuzzleFreeHints++;
                rp.freeHintsUsed++;
            }
            rp.currentPuzzleRevealedHints.add(nextIdx);
            store.save();

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("requiresPayment", false);
            res.put("hintIndex", nextIdx);
            res.put("hintText", meta.hints.get(nextIdx));
            res.put("isSolution", nextIdx == 4);
            res.put("freeHintsRemaining", Math.max(0, 3 - rp.currentPuzzleFreeHints));
            res.put("credits", user.credits);
            res.put("revealedHints", GameService.getRevealedHintItems(meta, rp.currentPuzzleRevealedHints));
            return res;
        }
    }

    public Map<String, Object> roomSubmit(User user, String codeRaw, Map<String, Object> submission) {
        String code = normalizeCode(codeRaw);
        Map<String, Object> response = new LinkedHashMap<>();
        synchronized (store) {
            Room room = requireRoom(code);
            if (!"IN_PROGRESS".equals(room.status)) {
                throw new ServiceException(400, "NOT_IN_PROGRESS", "Match is not active.");
            }
            RoomPlayer rp = requirePlayingPlayer(room, user.id);
            Integer pid = rp.getCurrentPuzzleId();
            if (pid == null) throw new ServiceException(400, "NO_ACTIVE_PUZZLE", "No active puzzle.");
            PuzzleMeta meta = gameService.requirePuzzle(pid);

            PuzzleResult result = engine.validate(pid, submission, rp.currentPuzzleActionState);
            if (!result.correct) {
                response.put("correct", false);
                response.put("feedback", result.feedback);
                response.put("details", result.details);
                return response;
            }

            long now = System.currentTimeMillis();
            long elapsedMs = Math.max(500L, now - rp.currentPuzzleStartedAt);
            GameService.ScoreComputation comp = gameService.computeRelativeScore(
                    user, meta, elapsedMs, result.optimal,
                    rp.currentPuzzleFreeHints, rp.currentPuzzlePaidHints, rp.currentPuzzleSolutionRevealed);

            // Update personal puzzle record & history too
            PuzzleRecord rec = user.puzzleRecords.get(pid);
            if (rec == null) {
                rec = new PuzzleRecord(pid);
                user.puzzleRecords.put(pid, rec);
            }
            rec.attempts++;
            rec.solved = true;
            rec.lastScore = comp.score;
            rec.lastTimeMs = elapsedMs;
            rec.lastSolvedAt = now;
            if (comp.score > rec.bestScore) rec.bestScore = comp.score;
            if (elapsedMs < rec.bestTimeMs) rec.bestTimeMs = elapsedMs;
            int hUsed = rp.currentPuzzleFreeHints + rp.currentPuzzlePaidHints;
            if (rec.attempts == 1 || hUsed < rec.hintsUsedBest) rec.hintsUsedBest = hUsed;

            int xpStep = (int) Math.max(15, Math.round(comp.score * 0.20));
            user.xp += xpStep;
            ProfileService.updateDailyStreak(user);

            SolveHistoryEntry hist = new SolveHistoryEntry();
            hist.puzzleId = pid;
            hist.puzzleTitle = meta.title;
            hist.mode = "ROOM";
            hist.score = comp.score;
            hist.timeMs = elapsedMs;
            hist.attempts = rec.attempts;
            hist.hintsUsed = hUsed;
            hist.xpGained = xpStep;
            hist.timestamp = now;
            hist.wonRoom = false;
            user.history.add(hist);

            // Advance player inside room
            rp.pendingQueue.dequeue();
            rp.solvedIds.add(pid);
            rp.roomScore += comp.score;

            boolean finishedAll = rp.solvedIds.size() >= room.targetWinCount || rp.pendingQueue.isEmpty();
            if (finishedAll) {
                rp.status = "FINISHED";
                rp.finishedAt = now;
                rp.totalTimeMs = Math.max(1000L, now - room.countdownEndsAt);
                if (room.winnerId == null) {
                    room.winnerId = user.id;
                    room.winnerUsername = user.username;
                    room.winnerTimeMs = rp.totalTimeMs;
                    room.addChat(sysMsg("🏆 " + user.username + " finished first and claimed #1 Victory!"));
                } else {
                    room.addChat(sysMsg("✓ " + user.username + " completed all puzzles!"));
                }
                checkAllDone(room);
            } else {
                initActivePuzzleForPlayer(rp, now);
            }

            profileService.evaluateBadges(user);
            store.updateRankIndex(user);
            store.save();

            response.put("correct", true);
            response.put("feedback", result.feedback);
            response.put("puzzleScore", comp.score);
            response.put("xpGained", xpStep);
            response.put("finishedMatch", finishedAll);
            response.put("room", buildRoomDto(room, user.id));
        }
        broadcastRoom(code);
        return response;
    }

    public Map<String, Object> roomSkip(User user, String codeRaw) {
        String code = normalizeCode(codeRaw);
        Map<String, Object> dto;
        synchronized (store) {
            Room room = requireRoom(code);
            if (!"IN_PROGRESS".equals(room.status)) {
                throw new ServiceException(400, "NOT_IN_PROGRESS", "Match is not active.");
            }
            RoomPlayer rp = requirePlayingPlayer(room, user.id);
            Integer cur = rp.getCurrentPuzzleId();
            if (cur == null) {
                throw new ServiceException(400, "NO_ACTIVE_PUZZLE", "No active puzzle to skip.");
            }
            rp.skippedIds.put(cur, rp.skippedIds.getOrDefault(cur, 0) + 1);
            rp.pendingQueue.moveFrontToBack();
            initActivePuzzleForPlayer(rp, System.currentTimeMillis());
            room.addChat(sysMsg(user.username + " skipped Puzzle #" + cur + " to retry at the end."));
            dto = buildRoomDto(room, user.id);
        }
        broadcastRoom(code);
        return dto;
    }

    public Map<String, Object> roomWithdraw(User user, String codeRaw) {
        String code = normalizeCode(codeRaw);
        Map<String, Object> dto;
        synchronized (store) {
            Room room = requireRoom(code);
            if (!"IN_PROGRESS".equals(room.status)) {
                throw new ServiceException(400, "NOT_IN_PROGRESS", "Match is not active.");
            }
            RoomPlayer rp = requirePlayingPlayer(room, user.id);
            if (!rp.isCanWithdraw(room.status)) {
                throw new ServiceException(400, "CANNOT_WITHDRAW",
                        "Skip the difficult puzzle to try remaining puzzles first; if you still cannot finish it at the end, Withdraw unlocks.");
            }
            long xpLoss = Math.min(user.xp, 250L);
            int crLoss = Math.min(user.credits, 50);
            user.xp -= xpLoss;
            user.credits -= crLoss;
            user.currentStreak = 0;
            user.roomsWithdrawn++;
            user.roomsPlayed++;
            user.pushActivity("Withdrew from Room " + code + " (-" + xpLoss + " XP, -" + crLoss + " CR)");

            rp.status = "WITHDRAWN";
            rp.finishedAt = System.currentTimeMillis();
            rp.xpDelta = -(int) xpLoss;
            rp.creditsDelta = -crLoss;
            rp.roomScore = Math.max(0, rp.roomScore - 150);
            room.addChat(sysMsg("⚠️ " + user.username + " withdrew (-" + xpLoss + " XP, -" + crLoss + " CR)."));

            checkAllDone(room);
            store.updateRankIndex(user);
            store.save();
            dto = buildRoomDto(room, user.id);
        }
        broadcastRoom(code);
        return dto;
    }

    public Map<String, Object> rematchRoom(User user, String codeRaw) {
        String code = normalizeCode(codeRaw);
        synchronized (store) {
            Room old = requireRoom(code);
            Map<String, Object> req = new LinkedHashMap<>();
            req.put("name", old.name);
            req.put("puzzleSelectionMode", old.puzzleSelectionMode);
            req.put("difficultyFilter", old.difficultyFilter);
            req.put("targetWinCount", old.targetWinCount);
            req.put("maxPlayers", old.maxPlayers);
            req.put("validityMinutes", old.validityMinutes);
            req.put("isPublic", old.isPublic);
            req.put("allowHints", old.allowHints);
            if ("CUSTOM".equals(old.puzzleSelectionMode)) {
                req.put("puzzleIds", old.puzzleIds.toList());
            }
            return createRoom(user, req);
        }
    }

    // --- Internal Lifecycle & Standings ---

    private void initActivePuzzleForPlayer(RoomPlayer rp, long startedAt) {
        Integer pid = rp.getCurrentPuzzleId();
        rp.currentPuzzleFreeHints = 0;
        rp.currentPuzzlePaidHints = 0;
        rp.currentPuzzleRevealedHints = new ArrayList<>();
        rp.currentPuzzleSolutionRevealed = false;
        rp.currentPuzzleStartedAt = startedAt;
        rp.currentPuzzleActionState = pid == null ? new LinkedHashMap<>() : engine.startActionState(pid);
    }

    private void checkAllDone(Room room) {
        for (int i = 0; i < room.players.size(); i++) {
            if ("PLAYING".equals(room.players.get(i).status)) {
                return;
            }
        }
        finalizeCompletedRoom(room);
    }

    private void finalizeCompletedRoom(Room room) {
        if ("COMPLETED".equals(room.status)) {
            return;
        }
        long now = System.currentTimeMillis();
        room.status = "COMPLETED";
        room.completedAt = now;

        CustomArrayList<RoomPlayer> ranked = room.players.copy();
        SortingAlgorithms.mergeSort(ranked, (a, b) -> {
            int sa = "FINISHED".equals(a.status) ? 0 : ("PLAYING".equals(a.status) ? 1 : 2);
            int sb = "FINISHED".equals(b.status) ? 0 : ("PLAYING".equals(b.status) ? 1 : 2);
            if (sa != sb) return Integer.compare(sa, sb);
            if (sa == 0) {
                int tc = Long.compare(a.totalTimeMs, b.totalTimeMs);
                if (tc != 0) return tc;
            } else {
                int sc = Integer.compare(b.solvedIds.size(), a.solvedIds.size());
                if (sc != 0) return sc;
            }
            int rc = Integer.compare(b.roomScore, a.roomScore);
            if (rc != 0) return rc;
            return Long.compare(a.joinedAt, b.joinedAt);
        });

        for (int i = 0; i < ranked.size(); i++) {
            RoomPlayer rp = ranked.get(i);
            rp.placement = i + 1;
            if ("WITHDRAWN".equals(rp.status)) continue;

            User u = store.usersById.get(rp.userId);
            if (u == null) continue;
            u.roomsPlayed++;

            boolean finished = "FINISHED".equals(rp.status);
            int xpReward = 0, crReward = 0;
            if (finished) {
                if (rp.placement == 1) {
                    xpReward = 300;
                    crReward = 120;
                    u.roomsWon++;
                    if (room.winnerId == null) {
                        room.winnerId = u.id;
                        room.winnerUsername = u.username;
                        room.winnerTimeMs = rp.totalTimeMs;
                    }
                } else if (rp.placement == 2) {
                    xpReward = 150;
                    crReward = 60;
                } else if (rp.placement == 3) {
                    xpReward = 90;
                    crReward = 35;
                } else {
                    xpReward = 50;
                    crReward = 20;
                }
            } else if (rp.solvedIds.size() > 0) {
                // Time expired before full completion
                xpReward = 30 * rp.solvedIds.size();
                crReward = 10 * rp.solvedIds.size();
                if (i == 0 && room.winnerId == null) {
                    room.winnerId = u.id;
                    room.winnerUsername = u.username;
                    room.winnerTimeMs = Math.max(1000L, now - room.countdownEndsAt);
                    u.roomsWon++;
                }
            }
            u.xp += xpReward;
            u.credits += crReward;
            rp.xpDelta += xpReward;
            rp.creditsDelta += crReward;
            u.pushActivity("Finished #" + rp.placement + " in Room " + room.code + " (+" + xpReward + " XP)");
            profileService.evaluateBadges(u);
            store.updateRankIndex(u);
        }
        room.addChat(sysMsg("🏁 Match concluded! Winner: " + (room.winnerUsername != null ? room.winnerUsername : "No Winner")));
    }

    private Map<String, Object> buildRoomDto(Room room, String viewerId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", room.code);
        m.put("name", room.name);
        m.put("creatorId", room.creatorId);
        m.put("creatorUsername", room.creatorUsername);
        m.put("status", room.status);
        m.put("createdAt", room.createdAt);
        m.put("expiresAt", room.expiresAt);
        m.put("validityMinutes", room.validityMinutes);
        m.put("startedAt", room.startedAt);
        m.put("countdownEndsAt", room.countdownEndsAt);
        m.put("completedAt", room.completedAt);
        m.put("puzzleSelectionMode", room.puzzleSelectionMode);
        m.put("difficultyFilter", room.difficultyFilter);
        m.put("targetWinCount", room.targetWinCount);
        m.put("maxPlayers", room.maxPlayers);
        m.put("isPublic", room.isPublic);
        m.put("allowHints", room.allowHints);
        m.put("puzzleIds", room.puzzleIds.toList());
        m.put("winnerId", room.winnerId);
        m.put("winnerUsername", room.winnerUsername);
        m.put("winnerTimeMs", room.winnerTimeMs);

        // Live Leading Player via CustomMaxHeap
        RoomPlayer leader = null;
        if (!room.players.isEmpty()) {
            CustomMaxHeap<RoomPlayer> leadHeap = new CustomMaxHeap<>((a, b) -> {
                boolean fa = "FINISHED".equals(a.status), fb = "FINISHED".equals(b.status);
                boolean wa = "WITHDRAWN".equals(a.status), wb = "WITHDRAWN".equals(b.status);
                if (wa != wb) return wa ? -1 : 1;
                if (fa != fb) return fa ? 1 : -1;
                if (fa && fb) {
                    int tc = Long.compare(b.totalTimeMs, a.totalTimeMs);
                    if (tc != 0) return tc;
                }
                int sc = Integer.compare(a.solvedIds.size(), b.solvedIds.size());
                if (sc != 0) return sc;
                int rc = Integer.compare(a.roomScore, b.roomScore);
                if (rc != 0) return rc;
                return Long.compare(b.joinedAt, a.joinedAt);
            });
            for (int i = 0; i < room.players.size(); i++) {
                leadHeap.insert(room.players.get(i));
            }
            leader = leadHeap.peek();
        }
        if (leader != null) {
            m.put("leaderId", leader.userId);
            m.put("leaderUsername", leader.username);
            m.put("leaderSolvedCount", leader.solvedIds.size());
            m.put("leaderScore", leader.roomScore);
        } else {
            m.put("leaderId", null);
            m.put("leaderUsername", null);
        }

        List<Map<String, Object>> playerDtos = new ArrayList<>();
        for (int i = 0; i < room.players.size(); i++) {
            playerDtos.add(room.players.get(i).toPublicMap(room.targetWinCount, room.status));
        }
        m.put("players", playerDtos);

        RoomPlayer self = viewerId == null ? null : room.findPlayer(viewerId);
        if (self != null) {
            Map<String, Object> selfMap = self.toPublicMap(room.targetWinCount, room.status);
            Integer curPid = self.getCurrentPuzzleId();
            if (curPid != null && ("IN_PROGRESS".equals(room.status))) {
                PuzzleMeta meta = registry.get(curPid);
                if (meta != null) {
                    selfMap.put("activePuzzle", meta.toDetailMap(registry.getPuzzleData(curPid)));
                    selfMap.put("revealedHints", GameService.getRevealedHintItems(meta, self.currentPuzzleRevealedHints));
                }
                selfMap.put("freeHintsRemaining", Math.max(0, 3 - self.currentPuzzleFreeHints));
                selfMap.put("actionState", GameService.sanitizeActionState(curPid, self.currentPuzzleActionState));
            }
            m.put("self", selfMap);
        }

        List<Map<String, Object>> chatList = new ArrayList<>();
        for (ChatMessage cm : room.chat.toList()) {
            chatList.add(cm.toMap());
        }
        m.put("chat", chatList);
        return m;
    }

    private void broadcastRoom(String code) {
        CopyOnWriteArrayList<SseClient> clients = subscribers.get(code);
        if (clients == null || clients.isEmpty()) return;

        // Snapshot per-subscriber JSON inside store lock, write outside lock
        List<Map.Entry<SseClient, String>> frames = new ArrayList<>();
        synchronized (store) {
            Room room = store.roomsByCode.get(code);
            if (room == null) return;
            for (SseClient c : clients) {
                if (!c.closed) {
                    frames.add(Map.entry(c, JsonUtil.stringify(buildRoomDto(room, c.userId))));
                }
            }
        }
        for (Map.Entry<SseClient, String> entry : frames) {
            SseClient c = entry.getKey();
            try {
                c.sendEvent("room_state", entry.getValue());
            } catch (IOException e) {
                removeSubscriber(code, c);
            }
        }
    }

    private void sendHeartbeats() {
        for (Map.Entry<String, CopyOnWriteArrayList<SseClient>> e : subscribers.entrySet()) {
            String code = e.getKey();
            for (SseClient c : e.getValue()) {
                try {
                    c.sendPing();
                } catch (IOException ex) {
                    removeSubscriber(code, c);
                }
            }
        }
    }

    private void checkExpirations() {
        List<String> changedCodes = new ArrayList<>();
        long now = System.currentTimeMillis();
        synchronized (store) {
            CustomArrayList<Room> rooms = store.roomsByCode.values();
            for (int i = 0; i < rooms.size(); i++) {
                Room r = rooms.get(i);
                if ("WAITING".equals(r.status) && now >= r.expiresAt) {
                    r.status = "EXPIRED";
                    r.addChat(sysMsg("Room validity duration expired."));
                    changedCodes.add(r.code);
                } else if ("IN_PROGRESS".equals(r.status) && now >= r.expiresAt) {
                    finalizeCompletedRoom(r);
                    changedCodes.add(r.code);
                    store.save();
                }
            }
        }
        for (String code : changedCodes) {
            broadcastRoom(code);
        }
    }

    private ChatMessage sysMsg(String text) {
        return new ChatMessage("SYS-" + chatSeq.getAndIncrement(), "SYSTEM", "Arena System", text,
                System.currentTimeMillis(), true);
    }

    private static String normalizeCode(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }

    private Room requireRoom(String code) {
        Room r = store.roomsByCode.get(code);
        if (r == null) {
            throw new ServiceException(404, "ROOM_NOT_FOUND", "Room '" + code + "' does not exist or has closed.");
        }
        return r;
    }

    private RoomPlayer requirePlayer(Room room, String userId) {
        RoomPlayer rp = room.findPlayer(userId);
        if (rp == null) {
            throw new ServiceException(403, "NOT_IN_ROOM", "You are not a member of this room.");
        }
        return rp;
    }

    private RoomPlayer requirePlayingPlayer(Room room, String userId) {
        RoomPlayer rp = requirePlayer(room, userId);
        if (!"PLAYING".equals(rp.status)) {
            throw new ServiceException(400, "PLAYER_NOT_PLAYING", "You have already finished or withdrawn from this match.");
        }
        return rp;
    }
}
