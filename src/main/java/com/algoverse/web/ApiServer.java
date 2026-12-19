package com.algoverse.web;

import com.algoverse.model.User;
import com.algoverse.service.AuthService;
import com.algoverse.service.FriendService;
import com.algoverse.service.GameService;
import com.algoverse.service.ProfileService;
import com.algoverse.service.RoomService;
import com.algoverse.service.ServiceException;
import com.algoverse.util.JsonUtil;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pure-JDK {@link HttpServer} serving AlgoVerse static assets, REST JSON APIs,
 * and real-time Server-Sent Events (SSE) multiplayer streams on a single port.
 */
public class ApiServer {
    private static final int MAX_BODY_BYTES = 512 * 1024; // 512 KB

    private final HttpServer server;
    private final ExecutorService executor;
    private final AuthService authService;
    private final ProfileService profileService;
    private final FriendService friendService;
    private final GameService gameService;
    private final RoomService roomService;
    private final Path webRoot;

    public ApiServer(
            int port,
            AuthService authService,
            ProfileService profileService,
            FriendService friendService,
            GameService gameService,
            RoomService roomService
    ) throws IOException {
        this.authService = authService;
        this.profileService = profileService;
        this.friendService = friendService;
        this.gameService = gameService;
        this.roomService = roomService;
        this.webRoot = Paths.get("src", "main", "resources", "web").toAbsolutePath().normalize();

        this.server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        AtomicInteger threadSeq = new AtomicInteger(1);
        this.executor = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "algoverse-http-" + threadSeq.getAndIncrement());
            t.setDaemon(true);
            return t;
        });
        this.server.setExecutor(this.executor);
        this.server.createContext("/api", this::handleApi);
        this.server.createContext("/", this::handleStatic);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        roomService.shutdown();
        server.stop(0);
        executor.shutdownNow();
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    private void handleApi(HttpExchange ex) throws IOException {
        addCorsHeaders(ex.getResponseHeaders());
        String method = ex.getRequestMethod().toUpperCase();
        if ("OPTIONS".equals(method)) {
            ex.sendResponseHeaders(204, -1);
            ex.close();
            return;
        }

        String path = ex.getRequestURI().getPath();
        String query = ex.getRequestURI().getRawQuery();

        try {
            // --- Public Health & Auth Routes ---
            if (("GET".equals(method) || "HEAD".equals(method)) && "/api/health".equals(path)) {
                if ("HEAD".equals(method)) {
                    ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
                    ex.getResponseHeaders().set("Cache-Control", "no-store");
                    ex.sendResponseHeaders(200, -1);
                    ex.close();
                    return;
                }
                sendJson(ex, 200, Map.of(
                        "status", "ok",
                        "service", "AlgoVerse",
                        "timestamp", System.currentTimeMillis()));
                return;
            }
            if ("POST".equals(method) && "/api/auth/register".equals(path)) {
                Map<String, Object> body = readJsonBody(ex);
                sendJson(ex, 201, authService.register(
                        JsonUtil.str(body, "username", null),
                        JsonUtil.str(body, "password", null)));
                return;
            }
            if ("POST".equals(method) && "/api/auth/login".equals(path)) {
                Map<String, Object> body = readJsonBody(ex);
                sendJson(ex, 200, authService.login(
                        JsonUtil.str(body, "username", JsonUtil.str(body, "identifier", null)),
                        JsonUtil.str(body, "password", null)));
                return;
            }
            if ("POST".equals(method) && "/api/auth/logout".equals(path)) {
                authService.logout(extractToken(ex));
                sendJson(ex, 200, Map.of("loggedOut", true));
                return;
            }
            if ("GET".equals(method) && "/api/plans".equals(path)) {
                sendJson(ex, 200, Map.of("plans", profileService.listPlans()));
                return;
            }
            if ("GET".equals(method) && "/api/dsa/metrics".equals(path)) {
                sendJson(ex, 200, gameService.getDsaMetrics());
                return;
            }

            // --- Authenticated Routes ---
            User user = authService.authenticate(extractToken(ex));

            if ("GET".equals(method) && "/api/auth/me".equals(path)) {
                sendJson(ex, 200, Map.of("user", profileService.toPrivateDto(user)));
                return;
            }
            if ("PUT".equals(method) && "/api/profile".equals(path)) {
                Map<String, Object> body = readJsonBody(ex);
                Integer pinned = body.containsKey("pinnedPuzzleId") ? JsonUtil.integer(body, "pinnedPuzzleId", 0) : null;
                sendJson(ex, 200, Map.of("user", profileService.updateProfile(
                        user,
                        body.containsKey("bio") ? JsonUtil.str(body, "bio", "") : null,
                        body.containsKey("avatarId") ? JsonUtil.str(body, "avatarId", "") : null,
                        pinned)));
                return;
            }
            if ("PUT".equals(method) && "/api/settings".equals(path)) {
                Map<String, Object> body = readJsonBody(ex);
                Map<String, Object> sMap = body.containsKey("settings") ? JsonUtil.asMap(body.get("settings")) : body;
                sendJson(ex, 200, Map.of("user", profileService.updateSettings(user, sMap)));
                return;
            }
            if ("POST".equals(method) && "/api/linked-accounts".equals(path)) {
                Map<String, Object> body = readJsonBody(ex);
                sendJson(ex, 200, Map.of("user", profileService.linkAccount(
                        user,
                        JsonUtil.str(body, "provider", null),
                        JsonUtil.str(body, "handle", null),
                        JsonUtil.str(body, "displayUrl", ""),
                        JsonUtil.bool(body, "isPublic", true))));
                return;
            }
            if ("DELETE".equals(method) && path.startsWith("/api/linked-accounts/")) {
                String provider = urlDecode(path.substring("/api/linked-accounts/".length()));
                sendJson(ex, 200, Map.of("user", profileService.unlinkAccount(user, provider)));
                return;
            }
            if ("POST".equals(method) && "/api/plans/purchase".equals(path)) {
                Map<String, Object> body = readJsonBody(ex);
                sendJson(ex, 200, Map.of("user", profileService.purchasePlan(
                        user, JsonUtil.str(body, "planTier", ""))));
                return;
            }
            if ("POST".equals(method) && "/api/credits/demo-topup".equals(path)) {
                Map<String, Object> body = readJsonBody(ex);
                sendJson(ex, 200, Map.of("user", profileService.demoTopUpCredits(
                        user, JsonUtil.integer(body, "amount", 250))));
                return;
            }

            // --- Users & Friends ---
            if ("GET".equals(method) && "/api/users/search".equals(path)) {
                String q = queryParam(query, "q");
                sendJson(ex, 200, Map.of("users", friendService.searchProfiles(user, q)));
                return;
            }
            if ("GET".equals(method) && path.startsWith("/api/users/")) {
                String target = urlDecode(path.substring("/api/users/".length()));
                sendJson(ex, 200, Map.of("profile", friendService.getPublicProfile(user, target)));
                return;
            }
            if ("GET".equals(method) && "/api/friends".equals(path)) {
                sendJson(ex, 200, friendService.listFriends(user));
                return;
            }
            if ("POST".equals(method) && "/api/friends/request".equals(path)) {
                Map<String, Object> body = readJsonBody(ex);
                sendJson(ex, 200, friendService.sendRequest(user, JsonUtil.str(body, "target", "")));
                return;
            }
            if ("POST".equals(method) && "/api/friends/respond".equals(path)) {
                Map<String, Object> body = readJsonBody(ex);
                sendJson(ex, 200, friendService.respondRequest(
                        user, JsonUtil.str(body, "requesterId", ""), JsonUtil.bool(body, "accept", false)));
                return;
            }
            if ("POST".equals(method) && "/api/friends/cancel".equals(path)) {
                Map<String, Object> body = readJsonBody(ex);
                sendJson(ex, 200, friendService.cancelRequest(user, JsonUtil.str(body, "targetId", "")));
                return;
            }
            if ("DELETE".equals(method) && path.startsWith("/api/friends/")) {
                String friendId = urlDecode(path.substring("/api/friends/".length()));
                sendJson(ex, 200, friendService.removeFriend(user, friendId));
                return;
            }

            // --- Puzzles & Leaderboards ---
            if ("GET".equals(method) && "/api/puzzles".equals(path)) {
                sendJson(ex, 200, Map.of("puzzles", gameService.listPuzzlesForUser(user)));
                return;
            }
            if (path.startsWith("/api/puzzles/")) {
                String rest = path.substring("/api/puzzles/".length());
                String[] parts = rest.split("/");
                int pid = parsePuzzleId(parts[0]);
                if (parts.length == 1 && "GET".equals(method)) {
                    sendJson(ex, 200, Map.of("puzzle", gameService.getPuzzleDetailForUser(user, pid)));
                    return;
                }
                if (parts.length == 2) {
                    String sub = parts[1];
                    if ("start".equals(sub) && "POST".equals(method)) {
                        Map<String, Object> body = readJsonBody(ex);
                        sendJson(ex, 200, gameService.startSolo(user, pid, JsonUtil.str(body, "mode", "new")));
                        return;
                    }
                    if ("save".equals(sub) && "POST".equals(method)) {
                        Map<String, Object> body = readJsonBody(ex);
                        sendJson(ex, 200, gameService.saveSolo(
                                user, pid,
                                JsonUtil.asMap(body.get("state")),
                                JsonUtil.lng(body, "elapsedMs", 0L),
                                JsonUtil.integer(body, "moves", 0)));
                        return;
                    }
                    if ("action".equals(sub) && "POST".equals(method)) {
                        Map<String, Object> body = readJsonBody(ex);
                        sendJson(ex, 200, gameService.actionSolo(user, pid, body));
                        return;
                    }
                    if ("hint".equals(sub) && "POST".equals(method)) {
                        Map<String, Object> body = readJsonBody(ex);
                        sendJson(ex, 200, gameService.requestHintSolo(user, pid, JsonUtil.bool(body, "confirmPaid", false)));
                        return;
                    }
                    if ("submit".equals(sub) && "POST".equals(method)) {
                        Map<String, Object> body = readJsonBody(ex);
                        Map<String, Object> submission = body.containsKey("submission")
                                ? JsonUtil.asMap(body.get("submission")) : body;
                        sendJson(ex, 200, gameService.submitSolo(
                                user, pid, submission, JsonUtil.lng(body, "elapsedMs", 0L)));
                        return;
                    }
                    if ("solution".equals(sub) && "GET".equals(method)) {
                        sendJson(ex, 200, gameService.getSolution(user, pid));
                        return;
                    }
                }
            }

            if ("GET".equals(method) && "/api/scoreboard".equals(path)) {
                sendJson(ex, 200, gameService.getScoreboard(user));
                return;
            }
            if ("GET".equals(method) && path.startsWith("/api/leaderboard/puzzle/")) {
                int pid = parsePuzzleId(path.substring("/api/leaderboard/puzzle/".length()));
                sendJson(ex, 200, gameService.getPuzzleLeaderboard(pid));
                return;
            }

            // --- Multiplayer Rooms ---
            if ("GET".equals(method) && "/api/rooms/open".equals(path)) {
                sendJson(ex, 200, Map.of("rooms", roomService.listOpenRandomRooms(user)));
                return;
            }
            if ("POST".equals(method) && "/api/rooms".equals(path)) {
                Map<String, Object> body = readJsonBody(ex);
                sendJson(ex, 201, Map.of("room", roomService.createRoom(user, body)));
                return;
            }
            if (path.startsWith("/api/rooms/")) {
                String rest = path.substring("/api/rooms/".length());
                String[] parts = rest.split("/");
                String code = urlDecode(parts[0]);
                if (parts.length == 1 && "GET".equals(method)) {
                    sendJson(ex, 200, Map.of("room", roomService.getRoomState(user, code)));
                    return;
                }
                if (parts.length == 2) {
                    String action = parts[1];
                    if ("events".equals(action) && "GET".equals(method)) {
                        handleSse(ex, user, code);
                        return;
                    }
                    if ("join".equals(action) && "POST".equals(method)) {
                        sendJson(ex, 200, Map.of("room", roomService.joinRoom(user, code)));
                        return;
                    }
                    if ("leave".equals(action) && "POST".equals(method)) {
                        sendJson(ex, 200, roomService.leaveRoom(user, code));
                        return;
                    }
                    if ("ready".equals(action) && "POST".equals(method)) {
                        sendJson(ex, 200, Map.of("room", roomService.toggleReady(user, code)));
                        return;
                    }
                    if ("kick".equals(action) && "POST".equals(method)) {
                        Map<String, Object> body = readJsonBody(ex);
                        sendJson(ex, 200, Map.of("room", roomService.kickPlayer(
                                user, code, JsonUtil.str(body, "targetId", ""))));
                        return;
                    }
                    if ("chat".equals(action) && "POST".equals(method)) {
                        Map<String, Object> body = readJsonBody(ex);
                        sendJson(ex, 200, Map.of("room", roomService.sendChat(
                                user, code, JsonUtil.str(body, "text", ""))));
                        return;
                    }
                    if ("start".equals(action) && "POST".equals(method)) {
                        sendJson(ex, 200, Map.of("room", roomService.startRoom(user, code)));
                        return;
                    }
                    if ("action".equals(action) && "POST".equals(method)) {
                        Map<String, Object> body = readJsonBody(ex);
                        sendJson(ex, 200, roomService.roomAction(user, code, body));
                        return;
                    }
                    if ("hint".equals(action) && "POST".equals(method)) {
                        Map<String, Object> body = readJsonBody(ex);
                        sendJson(ex, 200, roomService.roomHint(user, code, JsonUtil.bool(body, "confirmPaid", false)));
                        return;
                    }
                    if ("submit".equals(action) && "POST".equals(method)) {
                        Map<String, Object> body = readJsonBody(ex);
                        Map<String, Object> submission = body.containsKey("submission")
                                ? JsonUtil.asMap(body.get("submission")) : body;
                        sendJson(ex, 200, roomService.roomSubmit(user, code, submission));
                        return;
                    }
                    if ("skip".equals(action) && "POST".equals(method)) {
                        sendJson(ex, 200, Map.of("room", roomService.roomSkip(user, code)));
                        return;
                    }
                    if ("withdraw".equals(action) && "POST".equals(method)) {
                        sendJson(ex, 200, Map.of("room", roomService.roomWithdraw(user, code)));
                        return;
                    }
                    if ("rematch".equals(action) && "POST".equals(method)) {
                        sendJson(ex, 200, Map.of("room", roomService.rematchRoom(user, code)));
                        return;
                    }
                }
            }

            sendJson(ex, 404, Map.of("error", "API endpoint not found: " + method + " " + path, "code", "NOT_FOUND"));
        } catch (ServiceException se) {
            sendJson(ex, se.status, Map.of("error", se.getMessage(), "code", se.code));
        } catch (IllegalArgumentException iae) {
            sendJson(ex, 400, Map.of("error", iae.getMessage(), "code", "BAD_REQUEST"));
        } catch (Exception e) {
            e.printStackTrace();
            sendJson(ex, 500, Map.of("error", "Internal server error: " + e.getMessage(), "code", "INTERNAL_ERROR"));
        }
    }

    private void handleSse(HttpExchange ex, User user, String code) throws IOException {
        Headers h = ex.getResponseHeaders();
        addCorsHeaders(h);
        h.set("Content-Type", "text/event-stream; charset=utf-8");
        h.set("Cache-Control", "no-cache, no-transform");
        h.set("Connection", "keep-alive");
        h.set("X-Accel-Buffering", "no");
        ex.sendResponseHeaders(200, 0); // chunked streaming

        OutputStream out = ex.getResponseBody();
        CountDownLatch latch = new CountDownLatch(1);
        RoomService.SseClient client = new RoomService.SseClient(user.id, out, () -> {
            latch.countDown();
            try {
                ex.close();
            } catch (Exception ignored) {
            }
        });
        try {
            roomService.registerSubscriber(code, client);
            latch.await();
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        } finally {
            roomService.removeSubscriber(code, client);
        }
    }

    private void handleStatic(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod().toUpperCase();
        if (!"GET".equals(method) && !"HEAD".equals(method)) {
            ex.sendResponseHeaders(405, -1);
            ex.close();
            return;
        }
        String reqPath = ex.getRequestURI().getPath();
        if (reqPath == null || "/".equals(reqPath) || reqPath.isEmpty()) {
            reqPath = "/index.html";
        }
        if ("/favicon.ico".equals(reqPath)) {
            byte[] svg = ("<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 32 32'>"
                    + "<circle cx='16' cy='16' r='14' fill='#0891b2'/>"
                    + "<polygon points='16,4 27,22 5,22' fill='none' stroke='#fff' stroke-width='2.5'/>"
                    + "</svg>").getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", "image/svg+xml");
            ex.sendResponseHeaders(200, svg.length);
            if ("GET".equals(method)) {
                try (OutputStream os = ex.getResponseBody()) {
                    os.write(svg);
                }
            }
            ex.close();
            return;
        }

        String rel = reqPath.startsWith("/") ? reqPath.substring(1) : reqPath;
        if (rel.contains("..") || rel.contains("\\")) {
            ex.sendResponseHeaders(403, -1);
            ex.close();
            return;
        }

        byte[] content = null;
        Path fsFile = webRoot.resolve(rel).normalize();
        if (fsFile.startsWith(webRoot) && Files.isRegularFile(fsFile)) {
            content = Files.readAllBytes(fsFile);
        } else {
            try (InputStream is = ApiServer.class.getResourceAsStream("/web/" + rel)) {
                if (is != null) {
                    content = is.readAllBytes();
                }
            }
        }

        if (content == null) {
            byte[] nf = "Not Found".getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
            ex.sendResponseHeaders(404, nf.length);
            if ("GET".equals(method)) {
                try (OutputStream os = ex.getResponseBody()) {
                    os.write(nf);
                }
            }
            ex.close();
            return;
        }

        ex.getResponseHeaders().set("Content-Type", mimeTypeFor(rel));
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        ex.sendResponseHeaders(200, "HEAD".equals(method) ? -1 : content.length);
        if ("GET".equals(method)) {
            try (OutputStream os = ex.getResponseBody()) {
                os.write(content);
            }
        }
        ex.close();
    }

    private static String mimeTypeFor(String path) {
        if (path.endsWith(".html")) return "text/html; charset=utf-8";
        if (path.endsWith(".css")) return "text/css; charset=utf-8";
        if (path.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (path.endsWith(".json")) return "application/json; charset=utf-8";
        if (path.endsWith(".svg")) return "image/svg+xml";
        if (path.endsWith(".png")) return "image/png";
        return "application/octet-stream";
    }

    private static void addCorsHeaders(Headers h) {
        h.set("Access-Control-Allow-Origin", "*");
        h.set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        h.set("Access-Control-Allow-Headers", "Authorization, Content-Type");
    }

    private static Map<String, Object> readJsonBody(HttpExchange ex) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        try (InputStream is = ex.getRequestBody()) {
            byte[] chunk = new byte[4096];
            int total = 0;
            int read;
            while ((read = is.read(chunk)) != -1) {
                total += read;
                if (total > MAX_BODY_BYTES) {
                    throw new ServiceException(413, "PAYLOAD_TOO_LARGE", "Request body exceeds 512 KB limit.");
                }
                buf.write(chunk, 0, read);
            }
        }
        String raw = buf.toString(StandardCharsets.UTF_8);
        if (raw.isBlank()) {
            return new LinkedHashMap<>();
        }
        return JsonUtil.parseObject(raw);
    }

    private static void sendJson(HttpExchange ex, int status, Object payload) throws IOException {
        byte[] bytes = JsonUtil.stringify(payload).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
        ex.close();
    }

    private static String extractToken(HttpExchange ex) {
        String auth = ex.getRequestHeaders().getFirst("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            return auth.substring(7).trim();
        }
        String q = ex.getRequestURI().getRawQuery();
        return queryParam(q, "token");
    }

    private static String queryParam(String rawQuery, String key) {
        if (rawQuery == null || rawQuery.isEmpty()) return "";
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0 && urlDecode(pair.substring(0, eq)).equals(key)) {
                return urlDecode(pair.substring(eq + 1));
            }
        }
        return "";
    }

    private static String urlDecode(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }

    private static int parsePuzzleId(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException(400, "INVALID_PUZZLE_ID", "Invalid puzzle ID: " + s);
        }
    }
}
