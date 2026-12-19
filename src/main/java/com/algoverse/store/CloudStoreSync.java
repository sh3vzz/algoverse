package com.algoverse.store;

import com.algoverse.util.JsonUtil;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Zero-dependency cloud persistence adapter using JDK 17 {@link HttpClient}.
 * Supports free Upstash Redis REST or Firebase Realtime Database REST so user
 * accounts, XP, friends, and leaderboards survive container restarts on free cloud hosts.
 */
public class CloudStoreSync {
    public enum Provider {
        LOCAL_ONLY,
        UPSTASH_REDIS,
        FIREBASE_RTDB
    }

    private final Provider provider;
    private final String endpointUrl;
    private final String authToken;
    private final String storeKey;
    private final HttpClient http;
    private final ExecutorService executor;
    private final AtomicReference<String> pendingPayload = new AtomicReference<>();
    private final AtomicBoolean drainScheduled = new AtomicBoolean(false);
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private CloudStoreSync(Provider provider, String endpointUrl, String authToken, String storeKey) {
        this.provider = provider;
        this.endpointUrl = trimTrailingSlash(cleanEnv(endpointUrl));
        this.authToken = cleanEnv(authToken);
        this.storeKey = cleanEnv(storeKey);

        if (provider == Provider.LOCAL_ONLY) {
            this.http = null;
            this.executor = null;
        } else {
            this.http = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(6))
                    .build();
            this.executor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "algoverse-cloud-sync");
                t.setDaemon(true);
                return t;
            });
        }
    }

    public static CloudStoreSync disabled() {
        return new CloudStoreSync(Provider.LOCAL_ONLY, "", "", "");
    }

    public static CloudStoreSync forUpstash(String restUrl, String restToken, String key) {
        String k = (key == null || key.isBlank()) ? "algoverse:store:v1" : key.trim();
        return new CloudStoreSync(Provider.UPSTASH_REDIS, restUrl, restToken, k);
    }

    public static CloudStoreSync forFirebase(String dbUrl, String authSecret, String key) {
        String k = (key == null || key.isBlank()) ? "algoverse_store" : key.trim();
        return new CloudStoreSync(Provider.FIREBASE_RTDB, dbUrl, authSecret, k);
    }

    public static CloudStoreSync fromEnv() {
        String upstashUrl = System.getenv("UPSTASH_REDIS_REST_URL");
        String upstashToken = System.getenv("UPSTASH_REDIS_REST_TOKEN");
        String customKey = System.getenv("CLOUD_STORE_KEY");
        if (isNonBlank(upstashUrl) && isNonBlank(upstashToken)) {
            return forUpstash(upstashUrl, upstashToken, customKey);
        }

        String firebaseUrl = System.getenv("FIREBASE_DB_URL");
        String firebaseSecret = System.getenv("FIREBASE_AUTH_SECRET");
        if (isNonBlank(firebaseUrl)) {
            return forFirebase(firebaseUrl, firebaseSecret, customKey);
        }

        return disabled();
    }

    public boolean isEnabled() {
        return provider != Provider.LOCAL_ONLY;
    }

    public String providerName() {
        return provider.name();
    }

    /** Loads the full serialized store JSON string from the cloud, or null if absent. */
    public String loadJson() throws Exception {
        if (!isEnabled()) return null;

        if (provider == Provider.UPSTASH_REDIS) {
            String body = JsonUtil.stringify(List.of("GET", storeKey));
            HttpRequest req = HttpRequest.newBuilder(URI.create(endpointUrl))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + authToken)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (res.statusCode() < 200 || res.statusCode() >= 300) {
                throw new IllegalStateException("Upstash GET failed with HTTP " + res.statusCode());
            }
            Map<String, Object> parsed = JsonUtil.parseObject(res.body());
            Object result = parsed.get("result");
            if (result == null) return null;
            String raw = String.valueOf(result);
            return raw.isBlank() ? null : raw;
        }

        // FIREBASE_RTDB
        HttpRequest req = HttpRequest.newBuilder(URI.create(firebaseEndpoint()))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            throw new IllegalStateException("Firebase GET failed with HTTP " + res.statusCode());
        }
        String text = res.body() == null ? "" : res.body().trim();
        if (text.isEmpty() || "null".equals(text)) return null;
        Map<String, Object> parsed = JsonUtil.parseObject(text);
        String payload = JsonUtil.str(parsed, "payload", null);
        return (payload == null || payload.isBlank()) ? null : payload;
    }

    /** Uploads the serialized store JSON synchronously. */
    public void saveJsonSync(String json) throws Exception {
        if (!isEnabled() || json == null) return;

        if (provider == Provider.UPSTASH_REDIS) {
            String body = JsonUtil.stringify(List.of("SET", storeKey, json));
            HttpRequest req = HttpRequest.newBuilder(URI.create(endpointUrl))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + authToken)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (res.statusCode() < 200 || res.statusCode() >= 300) {
                throw new IllegalStateException("Upstash SET failed with HTTP " + res.statusCode());
            }
            return;
        }

        // FIREBASE_RTDB
        String body = JsonUtil.stringify(Map.of("payload", json));
        HttpRequest req = HttpRequest.newBuilder(URI.create(firebaseEndpoint()))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            throw new IllegalStateException("Firebase PUT failed with HTTP " + res.statusCode());
        }
    }

    /** Schedules a coalesced async upload so rapid saves never stall request threads. */
    public void scheduleSave(String json) {
        if (!isEnabled() || closed.get() || json == null) return;
        pendingPayload.set(json);
        if (drainScheduled.compareAndSet(false, true)) {
            executor.submit(this::drainPending);
        }
    }

    /** Flushes any pending snapshot synchronously (without closing the executor). */
    public void flush() {
        if (!isEnabled()) return;
        String snap = pendingPayload.getAndSet(null);
        if (snap != null) {
            try {
                saveJsonSync(snap);
            } catch (Exception e) {
                System.err.println("[CloudStoreSync] Warning: flush failed (" + provider + "): " + e.getMessage());
            }
        }
    }

    /** Flushes pending data and shuts down the background uploader. */
    public void flushAndClose() {
        if (!isEnabled()) return;
        closed.set(true);
        flush();
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
        }
    }

    private void drainPending() {
        try {
            while (true) {
                String snap = pendingPayload.getAndSet(null);
                if (snap == null) {
                    break;
                }
                try {
                    saveJsonSync(snap);
                } catch (Exception e) {
                    System.err.println("[CloudStoreSync] Warning: async save failed (" + provider + "): " + e.getMessage());
                }
            }
        } finally {
            drainScheduled.set(false);
            // Catch a race where a new payload arrived just before drainScheduled was cleared
            if (pendingPayload.get() != null && !closed.get() && drainScheduled.compareAndSet(false, true)) {
                executor.submit(this::drainPending);
            }
        }
    }

    private String firebaseEndpoint() {
        String encodedKey = URLEncoder.encode(storeKey, StandardCharsets.UTF_8);
        String base = endpointUrl + "/" + encodedKey + ".json";
        if (isNonBlank(authToken)) {
            return base + "?auth=" + URLEncoder.encode(authToken, StandardCharsets.UTF_8);
        }
        return base;
    }

    private static String cleanEnv(String s) {
        if (s == null) return "";
        String t = s.trim();
        if (t.length() >= 2) {
            char first = t.charAt(0), last = t.charAt(t.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                t = t.substring(1, t.length() - 1).trim();
            }
        }
        return t;
    }

    private static String trimTrailingSlash(String s) {
        while (s.endsWith("/")) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    private static boolean isNonBlank(String s) {
        return s != null && !s.isBlank();
    }
}
