package com.algoverse;

import com.algoverse.dsa.CustomAVLTree;
import com.algoverse.dsa.CustomArrayList;
import com.algoverse.dsa.CustomDisjointSet;
import com.algoverse.dsa.CustomGraph;
import com.algoverse.dsa.CustomHashMap;
import com.algoverse.dsa.CustomLinkedList;
import com.algoverse.dsa.CustomMaxHeap;
import com.algoverse.dsa.CustomMinHeap;
import com.algoverse.dsa.CustomQueue;
import com.algoverse.dsa.CustomStack;
import com.algoverse.dsa.CustomTrie;
import com.algoverse.dsa.SortingAlgorithms;
import com.algoverse.model.User;
import com.algoverse.puzzle.PuzzleEngine;
import com.algoverse.puzzle.PuzzleRegistry;
import com.algoverse.puzzle.PuzzleResult;
import com.algoverse.service.AuthService;
import com.algoverse.service.FriendService;
import com.algoverse.service.GameService;
import com.algoverse.service.ProfileService;
import com.algoverse.service.RoomService;
import com.algoverse.service.ServiceException;
import com.algoverse.store.CloudStoreSync;
import com.algoverse.store.GameStore;
import com.algoverse.util.JsonUtil;
import com.algoverse.util.SecurityUtil;
import com.algoverse.web.ApiServer;
import com.sun.net.httpserver.HttpServer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Self-contained automated verification suite covering all 12 custom DSA structures,
 * JsonUtil/SecurityUtil, all 30 Levitin puzzles (valid + invalid), persistence, limits, hints,
 * avatar validation, friends, relative scoring, multiplayer skip/withdraw, and live HTTP+SSE API.
 */
public class AlgoVerseTest {

    public static void main(String[] args) throws Exception {
        testAllDsaStructures();
        testUtilRoundTrips();
        testAll30Puzzles();

        Path tempDir = Files.createTempDirectory("algoverse-test-");
        try {
            testServicesAndPersistence(tempDir);
            testCloudStoreSync(tempDir);
            testLiveHttpAndSse(tempDir);
        } finally {
            deleteRecursive(tempDir);
        }
        System.out.println("ALL TESTS PASSED");
    }

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("ASSERTION FAILED: " + msg);
    }

    private static void testAllDsaStructures() {
        // 1. CustomArrayList
        CustomArrayList<Integer> list = new CustomArrayList<>(2);
        list.add(10); list.add(30); list.add(1, 20);
        check(list.size() == 3 && list.get(1) == 20, "CustomArrayList add/get");
        check(list.removeValue(Integer.valueOf(20)) && list.size() == 2, "CustomArrayList removeValue");

        // 2. CustomLinkedList
        CustomLinkedList<String> ll = new CustomLinkedList<>();
        ll.addLast("b"); ll.addFirst("a"); ll.addLast("c");
        check("a".equals(ll.removeFirst()) && "c".equals(ll.removeLast()) && "b".equals(ll.peekFirst()), "CustomLinkedList");

        // 3. CustomStack
        CustomStack<Integer> stack = new CustomStack<>();
        stack.push(1); stack.push(2);
        check(stack.peek() == 2 && stack.pop() == 2 && stack.pop() == 1 && stack.isEmpty(), "CustomStack");

        // 4. CustomQueue + moveFrontToBack
        CustomQueue<Integer> q = new CustomQueue<>();
        q.enqueue(1); q.enqueue(2); q.enqueue(3);
        check(q.moveFrontToBack() == 1 && q.peek() == 2, "CustomQueue moveFrontToBack");
        check(q.dequeue() == 2 && q.dequeue() == 3 && q.dequeue() == 1 && q.isEmpty(), "CustomQueue FIFO");

        // 5. CustomHashMap resize & remove
        CustomHashMap<String, Integer> map = new CustomHashMap<>();
        for (int i = 0; i < 64; i++) map.put("k" + i, i);
        check(map.size() == 64 && map.get("k42") == 42, "CustomHashMap resize/get");
        check(map.remove("k42") == 42 && !map.containsKey("k42") && map.size() == 63, "CustomHashMap remove");

        // 6. CustomMaxHeap & 7. CustomMinHeap
        CustomMaxHeap<Integer> maxH = new CustomMaxHeap<>(Integer::compare);
        CustomMinHeap<Integer> minH = new CustomMinHeap<>(Integer::compare);
        for (int v : new int[]{5, 1, 9, 3, 7}) {
            maxH.insert(v);
            minH.insert(v);
        }
        CustomArrayList<Integer> top3 = maxH.topK(3);
        check(top3.size() == 3 && top3.get(0) == 9 && top3.get(1) == 7 && top3.get(2) == 5, "CustomMaxHeap topK");
        check(minH.extractMin() == 1 && minH.extractMin() == 3, "CustomMinHeap extractMin");

        // 8. CustomTrie
        CustomTrie trie = new CustomTrie();
        trie.insert("euler_alpha", "U1");
        trie.insert("euler_beta", "U2");
        trie.insert("gauss", "U3");
        CustomArrayList<String> hits = trie.searchPrefix("eul", 10);
        check(hits.size() == 2 && hits.contains("U1") && hits.contains("U2"), "CustomTrie searchPrefix");
        trie.remove("euler_alpha", "U1");
        check(trie.searchPrefix("eul", 10).size() == 1, "CustomTrie remove");

        // 9. CustomGraph
        CustomGraph<String> g = new CustomGraph<>(false);
        g.addEdge("A", "B"); g.addEdge("B", "C"); g.addEdge("A", "D");
        CustomHashMap<String, Integer> d = g.bfsDistances("A");
        check(d.get("C") == 2 && g.bfsShortestPath("A", "C").size() == 3, "CustomGraph BFS");

        // 10. CustomDisjointSet
        CustomDisjointSet dsu = new CustomDisjointSet(5);
        check(dsu.componentCount() == 5, "DSU init");
        dsu.union(0, 1); dsu.union(1, 2);
        check(dsu.connected(0, 2) && dsu.componentCount() == 3, "DSU union/connected");

        // 11. CustomAVLTree
        CustomAVLTree<Integer, String> avl = new CustomAVLTree<>();
        for (int i = 1; i <= 31; i++) avl.insert(i, "V" + i);
        check(avl.size() == 31 && avl.height() <= 6, "CustomAVLTree balanced height: " + avl.height());
        check(avl.countGreaterThan(25) == 6, "CustomAVLTree countGreaterThan");
        avl.delete(16);
        check(avl.size() == 30 && avl.get(16) == null, "CustomAVLTree delete");

        // 12. SortingAlgorithms
        CustomArrayList<Integer> s1 = new CustomArrayList<>();
        CustomArrayList<Integer> s2 = new CustomArrayList<>();
        for (int v : new int[]{9, 2, 7, 1, 5, 8, 3}) { s1.add(v); s2.add(v); }
        SortingAlgorithms.mergeSort(s1, Comparator.naturalOrder());
        SortingAlgorithms.quickSort(s2, Comparator.naturalOrder());
        check(s1.toList().equals(List.of(1, 2, 3, 5, 7, 8, 9)), "mergeSort");
        check(s2.toList().equals(List.of(1, 2, 3, 5, 7, 8, 9)), "quickSort");
        check(SortingAlgorithms.binarySearch(s1, 7, Comparator.naturalOrder()) == 4, "binarySearch");
    }

    private static void testUtilRoundTrips() {
        String rawJson = JsonUtil.stringify(Map.of(
                "name", "Aether \"Pilot\"",
                "nums", List.of(1, 2, 3),
                "ok", true
        ));
        Map<String, Object> parsed = JsonUtil.parseObject(rawJson);
        check("Aether \"Pilot\"".equals(JsonUtil.str(parsed, "name", "")), "JsonUtil string escape");
        check(JsonUtil.bool(parsed, "ok", false), "JsonUtil bool");
        check(JsonUtil.intList(parsed.get("nums")).equals(List.of(1, 2, 3)), "JsonUtil list");

        String salt = SecurityUtil.generateSalt();
        String hash = SecurityUtil.hashPassword("Orbit#123", salt);
        check(SecurityUtil.verifyPassword("Orbit#123", salt, hash), "SecurityUtil valid password");
        check(!SecurityUtil.verifyPassword("Wrong", salt, hash), "SecurityUtil reject wrong password");
    }

    @SuppressWarnings("unchecked")
    private static void testAll30Puzzles() {
        PuzzleRegistry reg = new PuzzleRegistry();
        check(reg.count() == 30, "Registry must contain 30 puzzles");
        PuzzleEngine engine = new PuzzleEngine();

        Map<Integer, Map<String, Object>> validSubs = new java.util.HashMap<>();
        validSubs.put(1, Map.of("moves", List.of("GOAT", "NONE", "WOLF", "GOAT", "CABBAGE", "NONE", "GOAT")));
        validSubs.put(2, Map.of("partA", 11, "partB", 19));
        validSubs.put(3, Map.of("ops", List.of("diag", "alt", "alt", "alt", "alt", "alt"), "allValuesChoice", "ALL_GT_1", "methodChoice", "ALTITUDE"));
        validSubs.put(4, Map.of("sampleMoves", List.of("BB", "B", "S", "B"), "totalTrips", 100, "formulaChoice", "4N"));
        validSubs.put(5, Map.of("possible", false, "swappedPair", List.of(5, 15)));
        validSubs.put(6, Map.of("period", 8, "finger", "INDEX"));
        validSubs.put(7, Map.of("trips", List.of(List.of(0, 1), List.of(0), List.of(2, 3), List.of(1), List.of(0, 1))));
        validSubs.put(8, Map.of("sandboxMerges", List.of(List.of(0,1),List.of(1,2),List.of(2,3),List.of(3,4),List.of(4,5),List.of(5,6),List.of(6,7)), "answer", 499, "invariantChoice", "MINUS_ONE"));
        validSubs.put(9, Map.of("pairSum", 20, "sum", 1000));
        // #10 validated below with action flow
        // #11 validated below with action flow
        validSubs.put(12, Map.of("possible", false, "reasonChoice", "FORCED_STAIRCASE"));
        validSubs.put(13, Map.of("grid", List.of(
                List.of(1,1,1,1,1), List.of(1,2,3,4,5), List.of(1,3,0,4,9), List.of(1,4,4,8,17)
        ), "answer", 17));
        validSubs.put(14, Map.of("hCuts", List.of(0, 2, 4, 6), "vCuts", List.of(0, 2, 4, 6), "minPieces", 25));
        validSubs.put(15, Map.of("partA", false, "partB", false, "partC", true, "reasonB", "NOT_DIV_3",
                "blockTiles", List.of(List.of(List.of(0,0),List.of(0,1),List.of(1,0)), List.of(List.of(0,2),List.of(1,1),List.of(1,2)))));
        validSubs.put(16, Map.of("rounds", List.of(
                List.of(Map.of("id",0,"side",0), Map.of("id",1,"side",0)),
                List.of(Map.of("id",0,"side",1), Map.of("id",2,"side",0)),
                List.of(Map.of("id",1,"side",1), Map.of("id",2,"side",1))
        ), "timeN1", 2, "formulaChoice", "N"));
        validSubs.put(17, Map.of("formula8N1", 8, "formula8Choice", "(2N+1)^2", "formula4Choice", "(N+1)^2", "test8N5", 121, "test4N5", 36));
        validSubs.put(18, Map.of("possible", false, "movesNeeded", 63, "reasonChoice", "SAME_COLOR_ODD_MOVES"));
        validSubs.put(19, Map.of("pages", 562));
        validSubs.put(20, Map.of("pathCols", engine.solve(20).get("pathCols")));
        validSubs.put(21, Map.of("ops", List.of(Map.of("op", "lborder", "k", 3), Map.of("op", "quarter")), "impossible", List.of(2, 3, 5)));
        validSubs.put(22, Map.of("order", engine.solve(22).get("order"), "alwaysPossible", true));
        validSubs.put(23, Map.of("swaps", engine.solve(23).get("swaps")));
        validSubs.put(24, Map.of("knightN2", 1, "knightGt2", 2, "bishopChoice", "N", "king", 4, "rookChoice", "N",
                "rookBoard", List.of(List.of(0,1,2,3),List.of(1,2,3,0),List.of(2,3,0,1),List.of(3,0,1,2))));
        validSubs.put(25, Map.of("maxAlive", 6, "startYear", 1916, "endYear", 1934, "tieRule", "DEATH_FIRST"));
        validSubs.put(26, Map.of("rank", 598));
        validSubs.put(27, Map.of("cycle", engine.solve(27).get("cycle")));
        Map<String, Object> sol28 = engine.solve(28);
        validSubs.put(28, Map.of("pathA", sol28.get("pathA"), "pathB", sol28.get("pathB"), "cPossible", false, "cOddCount", 4));
        validSubs.put(29, Map.of("magicSum", 15, "centerValue", 5, "squares", engine.solve(29).get("squares")));
        validSubs.put(30, Map.of("cuts", engine.solve(30).get("cuts"), "formulaChoice", "CEIL_LOG2_N"));

        // Action test #2 Gloves
        Map<String, Object> act2 = engine.startActionState(2);
        act2 = engine.handleAction(2, act2, Map.of("action", "draw"));
        check(((List<?>) act2.get("drawn")).size() == 1, "Puzzle #2 draw action");

        // Action test #10 Eight Coins (adversarial 3 vs 3, then 1 vs 1)
        Map<String, Object> act10 = engine.startActionState(10);
        act10 = engine.handleAction(10, act10, Map.of("action", "weigh", "left", List.of(1, 2, 3), "right", List.of(4, 5, 6)));
        List<Integer> cands10 = JsonUtil.intList(act10.get("candidates"));
        check(cands10.size() <= 3, "Puzzle #10 3v3 leaves <=3");
        int accused10;
        if (cands10.size() == 2) {
            act10 = engine.handleAction(10, act10, Map.of("action", "weigh", "left", List.of(cands10.get(0)), "right", List.of(cands10.get(1))));
        } else {
            act10 = engine.handleAction(10, act10, Map.of("action", "weigh", "left", List.of(cands10.get(0)), "right", List.of(cands10.get(1))));
        }
        List<Integer> final10 = JsonUtil.intList(act10.get("candidates"));
        check(final10.size() == 1, "Puzzle #10 isolated to 1 in 2 weighings");
        accused10 = final10.get(0);
        PuzzleResult r10 = engine.validate(10, Map.of("minWeighings", 2, "accusedCoin", accused10), act10);
        check(r10.correct, "Puzzle #10 pass: " + r10.feedback);
        check(!engine.validate(10, Map.of("minWeighings", 3, "accusedCoin", accused10), act10).correct, "Puzzle #10 fail");

        // Action test #11 Fake coin stack (1..10 distinct counts in 1 weighing)
        Map<String, Object> act11 = engine.startActionState(11);
        act11 = engine.handleAction(11, act11, Map.of("action", "weigh", "counts", List.of(1,2,3,4,5,6,7,8,9,10)));
        List<Integer> cands11 = JsonUtil.intList(act11.get("candidates"));
        check(cands11.size() == 1, "Puzzle #11 isolates stack in 1 weighing");
        int accused11 = cands11.get(0);
        PuzzleResult r11 = engine.validate(11, Map.of("minWeighings", 1, "accusedStack", accused11), act11);
        check(r11.correct, "Puzzle #11 pass: " + r11.feedback);
        check(!engine.validate(11, Map.of("minWeighings", 2, "accusedStack", accused11), act11).correct, "Puzzle #11 fail");

        // Remaining 28 puzzles (pass + bogus fail check)
        for (int id = 1; id <= 30; id++) {
            if (id == 10 || id == 11) continue;
            Map<String, Object> passSub = JsonUtil.parseObject(JsonUtil.stringify(validSubs.get(id)));
            PuzzleResult ok = engine.validate(id, passSub, Map.of());
            check(ok.correct, "Puzzle #" + id + " valid failed: " + ok.feedback);

            PuzzleResult bad = engine.validate(id, Map.of("bogus", 999), Map.of());
            check(!bad.correct, "Puzzle #" + id + " bogus should fail");
        }
    }

    private static void testServicesAndPersistence(Path tempDir) {
        PuzzleRegistry reg = new PuzzleRegistry();
        PuzzleEngine eng = new PuzzleEngine();
        GameStore store = new GameStore(tempDir);
        ProfileService prof = new ProfileService(store, reg);
        AuthService auth = new AuthService(store, prof);
        FriendService friend = new FriendService(store, prof);
        GameService game = new GameService(store, reg, eng, prof);
        RoomService roomSvc = new RoomService(store, reg, eng, prof, game);

        try {
            Map<String, Object> regA = auth.register("alice_pilot", "secret12");
            Map<String, Object> regB = auth.register("bob_pilot", "secret12");
            Map<String, Object> regC = auth.register("charlie_pilot", "secret12");
            User alice = auth.authenticate(String.valueOf(regA.get("token")));
            User bob = auth.authenticate(String.valueOf(regB.get("token")));
            User charlie = auth.authenticate(String.valueOf(regC.get("token")));

            // Avatar validation
            prof.updateProfile(alice, "Test bio", "orb-2", 1);
            boolean threwAvatar = false;
            try { prof.updateProfile(alice, null, "astro-1", null); } catch (ServiceException se) { threwAvatar = se.status == 400; }
            check(threwAvatar, "Invalid avatar astro-1 rejected with 400");

            // Linked account + Saved game + Daily limit
            prof.linkAccount(alice, "github", "@alice", "https://github.com/alice", true);
            game.startSolo(alice, 1, "new");
            game.saveSolo(alice, 1, Map.of("moves", List.of("GOAT")), 4500L, 1);

            // Hints: 3 free, 4th costs 30 CR, 5th costs 60 CR
            check(!Boolean.TRUE.equals(game.requestHintSolo(alice, 1, false).get("requiresPayment")), "Hint 1 free");
            check(!Boolean.TRUE.equals(game.requestHintSolo(alice, 1, false).get("requiresPayment")), "Hint 2 free");
            check(!Boolean.TRUE.equals(game.requestHintSolo(alice, 1, false).get("requiresPayment")), "Hint 3 free");
            check(Boolean.TRUE.equals(game.requestHintSolo(alice, 1, false).get("requiresPayment")), "Hint 4 asks payment");
            game.requestHintSolo(alice, 1, true);
            check(alice.credits == 120, "Paid hint #4 deducted 30 CR from 150 CR");
            check(Boolean.TRUE.equals(game.requestHintSolo(alice, 1, false).get("requiresPayment")), "Hint 5 asks payment");
            game.requestHintSolo(alice, 1, true);
            check(alice.credits == 60, "Paid hint #5 deducted 60 CR");

            // Fast vs slow relative scoring on Puzzle #6
            game.startSolo(bob, 6, "new");
            bob.activeSoloRun.startedAt -= 90_000L;
            Map<String, Object> slowSub = game.submitSolo(bob, 6, Map.of("period", 8, "finger", "INDEX"), 90_000L);
            game.startSolo(charlie, 6, "new");
            Map<String, Object> fastSub = game.submitSolo(charlie, 6, Map.of("period", 8, "finger", "INDEX"), 1_000L);
            check(((Number) fastSub.get("score")).intValue() > ((Number) slowSub.get("score")).intValue(),
                    "Faster solver gets higher relative score");

            // Global leaderboard excludes alice if alice hasn't solved or? Alice started #1 so attempts > 0!
            // Register david with 0 plays and check global leaderboard excludes david
            auth.register("david_idle", "secret12");
            Map<String, Object> sb = game.getScoreboard(alice);
            List<?> globalRows = (List<?>) sb.get("global");
            boolean davidFound = globalRows.stream().anyMatch(r -> "david_idle".equals(((Map<?, ?>) r).get("username")));
            check(!davidFound, "Global leaderboard excludes users with 0 plays");

            // Daily limit 10 attempts -> 11th throws 403 LIMIT_REACHED, then plan upgrade unlocks
            for (int i = 0; i < 8; i++) game.startSolo(charlie, 9, "new"); // already had 1 start on #6, +8 on #9 = 9; 10th:
            game.startSolo(charlie, 9, "new");
            boolean limitHit = false;
            try { game.startSolo(charlie, 9, "new"); } catch (ServiceException se) { limitHit = se.status == 403 && "LIMIT_REACHED".equals(se.code); }
            check(limitHit, "11th daily attempt throws LIMIT_REACHED");
            prof.demoTopUpCredits(charlie, 250);
            prof.purchasePlan(charlie, "EXPLORER");
            game.startSolo(charlie, 9, "new"); // now succeeds!

            // Friends & distance-2 BFS suggestions: A-B, B-C => A gets C suggested!
            friend.sendRequest(alice, bob.username);
            friend.respondRequest(bob, alice.id, true);
            friend.sendRequest(bob, charlie.username);
            friend.respondRequest(charlie, bob.id, true);
            List<?> suggestionsA = (List<?>) friend.listFriends(alice).get("suggestions");
            check(suggestionsA.stream().anyMatch(u -> charlie.id.equals(((Map<?, ?>) u).get("id"))),
                    "Friend-of-friend suggestion via BFS distance 2");

            // Multiplayer: friend bob blocked from joining alice's room; non-friend charlie joins; start locks
            Map<String, Object> rm = roomSvc.createRoom(alice, Map.of(
                    "name", "Test Duel", "puzzleSelectionMode", "CUSTOM", "puzzleIds", List.of(6, 9), "targetWinCount", 2
            ));
            String code = String.valueOf(rm.get("code"));
            boolean friendBlocked = false;
            try { roomSvc.joinRoom(bob, code); } catch (ServiceException se) { friendBlocked = se.status == 403; }
            check(friendBlocked, "Friends cannot join random competitive room");

            roomSvc.joinRoom(charlie, code);
            roomSvc.startRoom(alice, code);
            boolean lockedOut = false;
            try { roomSvc.joinRoom(auth.authenticate(String.valueOf(auth.login("david_idle", "secret12").get("token"))), code); }
            catch (ServiceException se) { lockedOut = se.status == 400 && "ROOM_LOCKED".equals(se.code); }
            check(lockedOut, "Joining blocked after room starts");

            // Withdraw blocked before skip, succeeds after skip with -250 XP & -50 CR
            boolean withdrawEarly = false;
            try { roomSvc.roomWithdraw(charlie, code); } catch (ServiceException se) { withdrawEarly = se.status == 400; }
            check(withdrawEarly, "Withdraw blocked before skip");
            roomSvc.roomSkip(charlie, code); // queue rotates [6, 9] -> [9, 6]; withdraw still locked until reaching end
            roomSvc.roomSubmit(charlie, code, Map.of("pairSum", 20, "sum", 1000)); // solves #9, now skipped #6 returns at end!
            long xpBefore = charlie.xp;
            int crBefore = charlie.credits;
            roomSvc.roomWithdraw(charlie, code);
            check(charlie.xp == Math.max(0, xpBefore - 250) && charlie.credits == Math.max(0, crBefore - 50),
                    "Withdraw penalty deducted properly");

            // Alice wins remaining puzzles -> room COMPLETED
            roomSvc.roomSubmit(alice, code, Map.of("period", 8, "finger", "INDEX"));
            Map<String, Object> finRes = roomSvc.roomSubmit(alice, code, Map.of("pairSum", 20, "sum", 1000));
            check("COMPLETED".equals(((Map<?, ?>) finRes.get("room")).get("status")), "Room reaches COMPLETED");

            // Persistence reload verification
            GameStore reloaded = new GameStore(tempDir);
            User reloadedAlice = reloaded.findByIdOrUsername("alice_pilot");
            check(reloadedAlice != null && reloadedAlice.savedGames.containsKey(1)
                    && reloadedAlice.linkedAccounts.containsKey("github")
                    && reloaded.friendGraph.hasEdge(alice.id, bob.id), "Store persistence round-trip");
        } finally {
            roomSvc.shutdown();
        }
    }

    private static void testLiveHttpAndSse(Path tempDir) throws Exception {
        PuzzleRegistry reg = new PuzzleRegistry();
        PuzzleEngine eng = new PuzzleEngine();
        GameStore store = new GameStore(tempDir);
        ProfileService prof = new ProfileService(store, reg);
        AuthService auth = new AuthService(store, prof);
        FriendService friend = new FriendService(store, prof);
        GameService game = new GameService(store, reg, eng, prof);
        RoomService roomSvc = new RoomService(store, reg, eng, prof, game);

        ApiServer server = new ApiServer(0, auth, prof, friend, game, roomSvc);
        server.start();
        try {
            String base = "http://127.0.0.1:" + server.getPort();
            HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

            HttpResponse<String> home = http.send(HttpRequest.newBuilder(URI.create(base + "/")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            check(home.statusCode() == 200 && home.body().contains("ALGOVerse"), "GET / returns index.html");

            HttpResponse<String> health = http.send(HttpRequest.newBuilder(URI.create(base + "/api/health")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            check(health.statusCode() == 200 && "ok".equals(JsonUtil.str(JsonUtil.parseObject(health.body()), "status", "")),
                    "GET /api/health returns 200 ok");

            HttpResponse<Void> healthHead = http.send(
                    HttpRequest.newBuilder(URI.create(base + "/api/health"))
                            .method("HEAD", HttpRequest.BodyPublishers.noBody()).build(),
                    HttpResponse.BodyHandlers.discarding());
            check(healthHead.statusCode() == 200, "HEAD /api/health returns 200");

            HttpResponse<String> regRes = http.send(HttpRequest.newBuilder(URI.create(base + "/api/auth/register"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"http_pilot\",\"password\":\"pass1234\"}"))
                    .build(), HttpResponse.BodyHandlers.ofString());
            check(regRes.statusCode() == 201, "POST /api/auth/register -> 201");
            String token = JsonUtil.str(JsonUtil.parseObject(regRes.body()), "token", "");
            check(!token.isEmpty(), "Token returned");

            HttpResponse<String> pzRes = http.send(HttpRequest.newBuilder(URI.create(base + "/api/puzzles"))
                    .header("Authorization", "Bearer " + token)
                    .GET().build(), HttpResponse.BodyHandlers.ofString());
            check(pzRes.statusCode() == 200 && ((List<?>) JsonUtil.parseObject(pzRes.body()).get("puzzles")).size() == 30,
                    "GET /api/puzzles returns 30 puzzles");

            String settingsBody = "{\"settings\":{\"theme\":\"helios\",\"colorMode\":\"dark\",\"masterVolume\":0.35,"
                    + "\"musicVolume\":0.2,\"sfxVolume\":0.5,\"musicEnabled\":false,\"sfxEnabled\":false,\"muted\":true}}";
            HttpResponse<String> setRes = http.send(HttpRequest.newBuilder(URI.create(base + "/api/settings"))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString(settingsBody))
                    .build(), HttpResponse.BodyHandlers.ofString());
            check(setRes.statusCode() == 200, "PUT /api/settings -> 200");

            HttpResponse<String> meRes = http.send(HttpRequest.newBuilder(URI.create(base + "/api/auth/me"))
                    .header("Authorization", "Bearer " + token)
                    .GET().build(), HttpResponse.BodyHandlers.ofString());
            check(meRes.statusCode() == 200, "GET /api/auth/me -> 200");
            Map<String, Object> savedSettings = JsonUtil.asMap(
                    JsonUtil.asMap(JsonUtil.parseObject(meRes.body()).get("user")).get("settings"));
            check("helios".equals(JsonUtil.str(savedSettings, "theme", ""))
                    && "dark".equals(JsonUtil.str(savedSettings, "colorMode", ""))
                    && Math.abs(((Number) savedSettings.get("masterVolume")).doubleValue() - 0.35) < 0.001
                    && Math.abs(((Number) savedSettings.get("musicVolume")).doubleValue() - 0.2) < 0.001
                    && Math.abs(((Number) savedSettings.get("sfxVolume")).doubleValue() - 0.5) < 0.001
                    && Boolean.FALSE.equals(savedSettings.get("musicEnabled"))
                    && Boolean.FALSE.equals(savedSettings.get("sfxEnabled"))
                    && Boolean.TRUE.equals(savedSettings.get("muted")),
                    "PUT /api/settings persisted theme, colorMode and audio settings");

            HttpResponse<String> crRoom = http.send(HttpRequest.newBuilder(URI.create(base + "/api/rooms"))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"SSE Room\",\"targetWinCount\":1}"))
                    .build(), HttpResponse.BodyHandlers.ofString());
            check(crRoom.statusCode() == 201, "POST /api/rooms -> 201");
            String code = JsonUtil.str(JsonUtil.asMap(JsonUtil.parseObject(crRoom.body()).get("room")), "code", "");

            HttpRequest sseReq = HttpRequest.newBuilder(URI.create(base + "/api/rooms/" + code + "/events?token=" + token))
                    .timeout(Duration.ofSeconds(5))
                    .GET().build();
            HttpResponse<java.io.InputStream> sseRes = http.send(sseReq, HttpResponse.BodyHandlers.ofInputStream());
            check(sseRes.statusCode() == 200, "SSE status 200");
            try (BufferedReader br = new BufferedReader(new InputStreamReader(sseRes.body(), StandardCharsets.UTF_8))) {
                String line1 = br.readLine();
                String line2 = br.readLine();
                check("event: room_state".equals(line1) && line2 != null && line2.startsWith("data: "),
                        "SSE emitted initial room_state frame");
            }
        } finally {
            server.stop();
        }
    }

    private static void testCloudStoreSync(Path tempDir) throws Exception {
        java.util.concurrent.atomic.AtomicReference<String> upstashBlob = new java.util.concurrent.atomic.AtomicReference<>(null);
        java.util.concurrent.atomic.AtomicReference<String> firebaseBlob = new java.util.concurrent.atomic.AtomicReference<>(null);

        HttpServer mock = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mock.createContext("/upstash", ex -> {
            String auth = ex.getRequestHeaders().getFirst("Authorization");
            if (!"Bearer test-tok".equals(auth)) {
                ex.sendResponseHeaders(401, -1);
                ex.close();
                return;
            }
            String raw = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            List<Object> cmd = JsonUtil.asList(JsonUtil.parseObject("{\"cmd\":" + raw + "}").get("cmd"));
            String op = String.valueOf(cmd.get(0));
            String respJson;
            if ("SET".equals(op)) {
                upstashBlob.set(String.valueOf(cmd.get(2)));
                respJson = JsonUtil.stringify(Map.of("result", "OK"));
            } else {
                String val = upstashBlob.get();
                respJson = val == null ? "{\"result\":null}" : JsonUtil.stringify(Map.of("result", val));
            }
            byte[] out = respJson.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", "application/json");
            ex.sendResponseHeaders(200, out.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(out);
            }
            ex.close();
        });
        mock.createContext("/firebase", ex -> {
            String respJson;
            if ("PUT".equalsIgnoreCase(ex.getRequestMethod())) {
                String raw = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                firebaseBlob.set(raw);
                respJson = raw;
            } else {
                String val = firebaseBlob.get();
                respJson = val == null ? "null" : val;
            }
            byte[] out = respJson.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", "application/json");
            ex.sendResponseHeaders(200, out.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(out);
            }
            ex.close();
        });
        mock.start();
        try {
            String base = "http://127.0.0.1:" + mock.getAddress().getPort();
            PuzzleRegistry reg = new PuzzleRegistry();

            // 1. Upstash round-trip across two isolated local directories
            Path uDir1 = tempDir.resolve("cloud-upstash-1");
            Path uDir2 = tempDir.resolve("cloud-upstash-2");
            CloudStoreSync up1 = CloudStoreSync.forUpstash(base + "/upstash", "test-tok", "test:key");
            GameStore gs1 = new GameStore(uDir1, up1);
            ProfileService p1 = new ProfileService(gs1, reg);
            AuthService a1 = new AuthService(gs1, p1);
            Map<String, Object> r1 = a1.register("cloud_upstash", "pass1234");
            User u1 = a1.authenticate(String.valueOf(r1.get("token")));
            u1.xp = 420;
            p1.updateProfile(u1, "Upstash bio", "orb-3", 2);
            gs1.flushCloudSync();

            CloudStoreSync up2 = CloudStoreSync.forUpstash(base + "/upstash", "test-tok", "test:key");
            GameStore gs2 = new GameStore(uDir2, up2);
            User restoredUp = gs2.findByIdOrUsername("cloud_upstash");
            check(restoredUp != null && restoredUp.xp == 420 && "Upstash bio".equals(restoredUp.bio),
                    "Upstash CloudStoreSync restored user into empty directory");
            gs2.flushCloudSync();

            // 2. Firebase round-trip across two isolated local directories
            Path fDir1 = tempDir.resolve("cloud-fb-1");
            Path fDir2 = tempDir.resolve("cloud-fb-2");
            CloudStoreSync fb1 = CloudStoreSync.forFirebase(base + "/firebase", "fb-secret", "store_key");
            GameStore gf1 = new GameStore(fDir1, fb1);
            ProfileService pf1 = new ProfileService(gf1, reg);
            AuthService af1 = new AuthService(gf1, pf1);
            Map<String, Object> rf1 = af1.register("cloud_firebase", "pass1234");
            User uf1 = af1.authenticate(String.valueOf(rf1.get("token")));
            uf1.xp = 777;
            pf1.updateProfile(uf1, "Firebase bio", "orb-4", 5);
            gf1.flushCloudSync();

            CloudStoreSync fb2 = CloudStoreSync.forFirebase(base + "/firebase", "fb-secret", "store_key");
            GameStore gf2 = new GameStore(fDir2, fb2);
            User restoredFb = gf2.findByIdOrUsername("cloud_firebase");
            check(restoredFb != null && restoredFb.xp == 777 && "Firebase bio".equals(restoredFb.bio),
                    "Firebase CloudStoreSync restored user into empty directory");
            gf2.flushCloudSync();
        } finally {
            mock.stop(0);
        }
    }

    private static void deleteRecursive(Path path) throws IOException {
        if (!Files.exists(path)) return;
        try (var s = Files.walk(path)) {
            s.sorted((a, b) -> b.compareTo(a)).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (IOException ignored) {}
            });
        }
    }
}
