package com.algoverse.service;

import com.algoverse.model.User;
import com.algoverse.store.GameStore;
import com.algoverse.util.SecurityUtil;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Handles permanent user registration, PBKDF2 password verification, login, and session tokens.
 */
public class AuthService {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{3,20}$");

    private final GameStore store;
    private final ProfileService profileService;

    public AuthService(GameStore store, ProfileService profileService) {
        this.store = store;
        this.profileService = profileService;
    }

    public Map<String, Object> register(String usernameRaw, String password) {
        if (usernameRaw == null || password == null) {
            throw new ServiceException(400, "INVALID_INPUT", "Username and password are required.");
        }
        String username = usernameRaw.trim();
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new ServiceException(400, "INVALID_USERNAME",
                    "Username must be 3-20 characters (letters, digits, '_' or '-').");
        }
        if (password.length() < 6 || password.length() > 128) {
            throw new ServiceException(400, "INVALID_PASSWORD",
                    "Password must be between 6 and 128 characters.");
        }

        synchronized (store) {
            String lower = username.toLowerCase(Locale.ROOT);
            if (store.userIdByLowerName.containsKey(lower)) {
                throw new ServiceException(409, "USERNAME_TAKEN", "That username is already registered.");
            }
            String id = "AV-" + store.nextUserSeq.getAndIncrement();
            while (store.usersById.containsKey(id)) {
                id = "AV-" + store.nextUserSeq.getAndIncrement();
            }

            User u = new User();
            u.id = id;
            u.username = username;
            u.passwordSalt = SecurityUtil.generateSalt();
            u.passwordHash = SecurityUtil.hashPassword(password, u.passwordSalt);
            long now = System.currentTimeMillis();
            u.createdAt = now;
            u.lastSeenAt = now;
            u.lastAttemptDate = LocalDate.now().toString();
            u.pushActivity("Registered permanent AlgoVerse account (" + id + ")");

            store.indexUser(u);
            String token = SecurityUtil.generateToken();
            store.sessions.put(token, u.id);
            store.save();

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("token", token);
            res.put("user", profileService.toPrivateDto(u));
            return res;
        }
    }

    public Map<String, Object> login(String usernameOrIdRaw, String password) {
        if (usernameOrIdRaw == null || password == null) {
            throw new ServiceException(400, "INVALID_INPUT", "Username/ID and password are required.");
        }
        synchronized (store) {
            User u = store.findByIdOrUsername(usernameOrIdRaw);
            if (u == null || !SecurityUtil.verifyPassword(password, u.passwordSalt, u.passwordHash)) {
                throw new ServiceException(401, "INVALID_CREDENTIALS", "Invalid username/ID or password.");
            }
            u.lastSeenAt = System.currentTimeMillis();
            store.syncDailyLimit(u);
            String token = SecurityUtil.generateToken();
            store.sessions.put(token, u.id);
            store.save();

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("token", token);
            res.put("user", profileService.toPrivateDto(u));
            return res;
        }
    }

    public void logout(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        synchronized (store) {
            if (store.sessions.remove(token) != null) {
                store.save();
            }
        }
    }

    public User authenticate(String token) {
        if (token == null || token.isBlank()) {
            throw new ServiceException(401, "UNAUTHORIZED", "Authentication required.");
        }
        synchronized (store) {
            String uid = store.sessions.get(token);
            if (uid == null) {
                throw new ServiceException(401, "UNAUTHORIZED", "Session expired or invalid. Please sign in.");
            }
            User u = store.usersById.get(uid);
            if (u == null) {
                store.sessions.remove(token);
                throw new ServiceException(401, "UNAUTHORIZED", "Account no longer exists.");
            }
            long now = System.currentTimeMillis();
            if (now - u.lastSeenAt > 30_000L) {
                u.lastSeenAt = now;
            }
            store.syncDailyLimit(u);
            return u;
        }
    }
}
