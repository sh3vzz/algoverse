package com.algoverse.store;

import com.algoverse.dsa.CustomAVLTree;
import com.algoverse.dsa.CustomArrayList;
import com.algoverse.dsa.CustomGraph;
import com.algoverse.dsa.CustomHashMap;
import com.algoverse.dsa.CustomTrie;
import com.algoverse.model.Room;
import com.algoverse.model.User;
import com.algoverse.util.JsonUtil;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe in-memory + atomic JSON-persisted game store powered by custom DSA structures:
 * {@link CustomHashMap}, {@link CustomTrie}, {@link CustomGraph}, and {@link CustomAVLTree}.
 */
public class GameStore {
    public static final class ScoreKey implements Comparable<ScoreKey> {
        public final int totalScore;
        public final long xp;
        public final String userId;

        public ScoreKey(int totalScore, long xp, String userId) {
            this.totalScore = totalScore;
            this.xp = xp;
            this.userId = userId;
        }

        @Override
        public int compareTo(ScoreKey o) {
            if (this.totalScore != o.totalScore) {
                return Integer.compare(this.totalScore, o.totalScore);
            }
            if (this.xp != o.xp) {
                return Long.compare(this.xp, o.xp);
            }
            return o.userId.compareTo(this.userId); // ascending userId ranks earlier -> higher in descending order
        }
    }

    private final Path dataDir;
    private final Path storeFile;
    private final CloudStoreSync cloudSync;

    public final CustomHashMap<String, User> usersById = new CustomHashMap<>();
    public final CustomHashMap<String, String> userIdByLowerName = new CustomHashMap<>();
    public final CustomHashMap<String, String> sessions = new CustomHashMap<>();
    public final CustomHashMap<String, Room> roomsByCode = new CustomHashMap<>();
    public final CustomTrie userTrie = new CustomTrie();
    public final CustomGraph<String> friendGraph = new CustomGraph<>(false);
    public final CustomAVLTree<ScoreKey, String> globalRankTree = new CustomAVLTree<>();
    private final CustomHashMap<String, ScoreKey> userScoreKeyCache = new CustomHashMap<>();

    public final AtomicInteger nextUserSeq = new AtomicInteger(10001);

    public GameStore() {
        this(resolveDefaultDataDir(), CloudStoreSync.fromEnv());
    }

    public GameStore(Path dataDir) {
        this(dataDir, CloudStoreSync.disabled());
    }

    public GameStore(Path dataDir, CloudStoreSync cloudSync) {
        this.dataDir = dataDir;
        this.storeFile = dataDir.resolve("store.json");
        this.cloudSync = cloudSync == null ? CloudStoreSync.disabled() : cloudSync;
        load();
    }

    private static Path resolveDefaultDataDir() {
        String env = System.getenv("DATA_DIR");
        return (env != null && !env.isBlank()) ? Paths.get(env.trim()) : Paths.get("data");
    }

    public boolean isCloudSyncEnabled() {
        return cloudSync.isEnabled();
    }

    public String getCloudSyncProvider() {
        return cloudSync.providerName();
    }

    public void flushCloudSync() {
        cloudSync.flushAndClose();
    }

    public synchronized void load() {
        try {
            Files.createDirectories(dataDir);
            String json = null;
            boolean loadedFromCloud = false;

            if (cloudSync.isEnabled()) {
                try {
                    String remote = cloudSync.loadJson();
                    if (remote != null && !remote.isBlank()) {
                        json = remote;
                        loadedFromCloud = true;
                        writeLocalAtomically(remote);
                    }
                } catch (Exception ce) {
                    System.err.println("[GameStore] Warning: cloud load failed (" + cloudSync.providerName()
                            + "), falling back to local store.json: " + ce.getMessage());
                }
            }

            if (json == null) {
                if (!Files.exists(storeFile)) {
                    return;
                }
                json = Files.readString(storeFile, StandardCharsets.UTF_8);
                if (json.isBlank()) {
                    return;
                }
                if (cloudSync.isEnabled() && !loadedFromCloud) {
                    cloudSync.scheduleSave(json);
                }
            }

            Map<String, Object> root = JsonUtil.parseObject(json);
            usersById.clear();
            userIdByLowerName.clear();
            sessions.clear();
            userTrie.clear();
            friendGraph.clear();
            globalRankTree.clear();
            userScoreKeyCache.clear();

            int seq = JsonUtil.integer(root, "nextUserSeq", 10001);
            nextUserSeq.set(Math.max(10001, seq));

            List<Object> usersList = JsonUtil.asList(root.get("users"));
            for (Object uo : usersList) {
                Map<String, Object> um = JsonUtil.asMap(uo);
                User u = User.fromStorageMap(um);
                indexUser(u);
            }

            List<Object> edges = JsonUtil.asList(root.get("friendEdges"));
            for (Object eo : edges) {
                List<Object> pair = JsonUtil.asList(eo);
                if (pair.size() == 2) {
                    String a = String.valueOf(pair.get(0));
                    String b = String.valueOf(pair.get(1));
                    if (usersById.containsKey(a) && usersById.containsKey(b)) {
                        friendGraph.addEdge(a, b);
                    }
                }
            }

            Map<String, Object> sess = JsonUtil.asMap(root.get("sessions"));
            for (Map.Entry<String, Object> e : sess.entrySet()) {
                String uid = String.valueOf(e.getValue());
                if (usersById.containsKey(uid)) {
                    sessions.put(e.getKey(), uid);
                }
            }
        } catch (Exception e) {
            System.err.println("[GameStore] Warning: failed to load store.json: " + e.getMessage());
        }
    }

    public synchronized void save() {
        try {
            Files.createDirectories(dataDir);
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("nextUserSeq", nextUserSeq.get());

            List<Object> usersList = new ArrayList<>();
            CustomArrayList<User> allUsers = usersById.values();
            for (int i = 0; i < allUsers.size(); i++) {
                usersList.add(allUsers.get(i).toStorageMap());
            }
            root.put("users", usersList);

            List<Object> edges = new ArrayList<>();
            CustomArrayList<String> verts = friendGraph.vertices();
            CustomHashMap<String, Boolean> seenEdge = new CustomHashMap<>();
            for (int i = 0; i < verts.size(); i++) {
                String u = verts.get(i);
                CustomArrayList<String> nbrs = friendGraph.neighbors(u);
                for (int j = 0; j < nbrs.size(); j++) {
                    String v = nbrs.get(j);
                    String key = u.compareTo(v) < 0 ? u + "|" + v : v + "|" + u;
                    if (!seenEdge.containsKey(key)) {
                        seenEdge.put(key, Boolean.TRUE);
                        edges.add(List.of(u, v));
                    }
                }
            }
            root.put("friendEdges", edges);

            Map<String, Object> sess = new LinkedHashMap<>();
            CustomArrayList<String> tokKeys = sessions.keys();
            for (int i = 0; i < tokKeys.size(); i++) {
                String tok = tokKeys.get(i);
                sess.put(tok, sessions.get(tok));
            }
            root.put("sessions", sess);

            String json = JsonUtil.stringify(root);
            writeLocalAtomically(json);
            if (cloudSync.isEnabled()) {
                cloudSync.scheduleSave(json);
            }
        } catch (IOException e) {
            System.err.println("[GameStore] Failed to save store.json: " + e.getMessage());
        }
    }

    private void writeLocalAtomically(String json) throws IOException {
        Files.createDirectories(dataDir);
        Path tmp = dataDir.resolve("store.json.tmp");
        Path bak = dataDir.resolve("store.json.bak");
        Files.writeString(tmp, json, StandardCharsets.UTF_8);
        if (Files.exists(storeFile)) {
            try {
                Files.copy(storeFile, bak, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
            }
        }
        try {
            Files.move(tmp, storeFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(tmp, storeFile, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public synchronized void indexUser(User u) {
        usersById.put(u.id, u);
        userIdByLowerName.put(u.username.toLowerCase(Locale.ROOT), u.id);
        userTrie.insert(u.username, u.id);
        userTrie.insert(u.id, u.id);
        friendGraph.addVertex(u.id);
        updateRankIndex(u);
    }

    public synchronized void updateRankIndex(User u) {
        ScoreKey prev = userScoreKeyCache.get(u.id);
        if (prev != null) {
            globalRankTree.delete(prev);
        }
        if (u.hasPlayedAnyPuzzle()) {
            ScoreKey next = new ScoreKey(u.getTotalScore(), u.xp, u.id);
            userScoreKeyCache.put(u.id, next);
            globalRankTree.insert(next, u.id);
        } else {
            userScoreKeyCache.remove(u.id);
        }
    }

    public synchronized int getGlobalRank(User u) {
        if (!u.hasPlayedAnyPuzzle()) {
            return 0;
        }
        ScoreKey key = userScoreKeyCache.get(u.id);
        if (key == null) {
            updateRankIndex(u);
            key = userScoreKeyCache.get(u.id);
        }
        return key == null ? 0 : globalRankTree.countGreaterThan(key) + 1;
    }

    public synchronized User findByIdOrUsername(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        String trimmed = query.trim();
        User direct = usersById.get(trimmed.toUpperCase(Locale.ROOT));
        if (direct != null) {
            return direct;
        }
        direct = usersById.get(trimmed);
        if (direct != null) {
            return direct;
        }
        String uid = userIdByLowerName.get(trimmed.toLowerCase(Locale.ROOT));
        return uid == null ? null : usersById.get(uid);
    }

    public synchronized void syncDailyLimit(User u) {
        String today = LocalDate.now().toString();
        if (!today.equals(u.lastAttemptDate)) {
            u.attemptsUsedToday = 0;
            u.lastAttemptDate = today;
        }
    }
}
