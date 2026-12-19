package com.algoverse.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Per-user audio, 3D camera sensitivity, graphics, theme/colorMode, and gameplay settings.
 * Default for every new user is NASA-punk light theme ("aether" + "light").
 */
public class UserSettings {
    public double masterVolume = 0.80;
    public double musicVolume = 0.45;
    public double sfxVolume = 0.75;
    public boolean muted = false;
    public boolean musicEnabled = true;
    public boolean sfxEnabled = true;

    public double sensitivity = 1.00;
    public boolean invertOrbit = false;
    public double zoomSensitivity = 1.00;

    public String graphicsQuality = "HIGH"; // LOW, MEDIUM, HIGH, ULTRA
    public double particleDensity = 1.00;
    public boolean glowEnabled = true;
    public boolean cardTiltEnabled = true;
    public boolean reducedMotion = false;
    public boolean showFps = false;

    public String theme = "aether";     // aether, helios, cryo, hyperion, sakura, obsidian
    public String colorMode = "light";  // light (default) or dark

    public int hintNudgeSeconds = 0;    // 0 = auto by difficulty (60/90/120s)
    public boolean showStrategyTags = true;
    public boolean highContrast = false;
    public boolean compactHud = false;

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("masterVolume", masterVolume);
        m.put("musicVolume", musicVolume);
        m.put("sfxVolume", sfxVolume);
        m.put("muted", muted);
        m.put("musicEnabled", musicEnabled);
        m.put("sfxEnabled", sfxEnabled);
        m.put("sensitivity", sensitivity);
        m.put("invertOrbit", invertOrbit);
        m.put("zoomSensitivity", zoomSensitivity);
        m.put("graphicsQuality", graphicsQuality);
        m.put("particleDensity", particleDensity);
        m.put("glowEnabled", glowEnabled);
        m.put("cardTiltEnabled", cardTiltEnabled);
        m.put("reducedMotion", reducedMotion);
        m.put("showFps", showFps);
        m.put("theme", theme);
        m.put("colorMode", colorMode);
        m.put("hintNudgeSeconds", hintNudgeSeconds);
        m.put("showStrategyTags", showStrategyTags);
        m.put("highContrast", highContrast);
        m.put("compactHud", compactHud);
        return m;
    }

    public static UserSettings fromMap(Map<String, Object> m) {
        UserSettings s = new UserSettings();
        if (m == null) {
            return s;
        }
        s.masterVolume = clamp(getDbl(m, "masterVolume", s.masterVolume), 0.0, 1.0);
        s.musicVolume = clamp(getDbl(m, "musicVolume", s.musicVolume), 0.0, 1.0);
        s.sfxVolume = clamp(getDbl(m, "sfxVolume", s.sfxVolume), 0.0, 1.0);
        s.muted = getBool(m, "muted", s.muted);
        s.musicEnabled = getBool(m, "musicEnabled", s.musicEnabled);
        s.sfxEnabled = getBool(m, "sfxEnabled", s.sfxEnabled);

        s.sensitivity = clamp(getDbl(m, "sensitivity", s.sensitivity), 0.25, 2.5);
        s.invertOrbit = getBool(m, "invertOrbit", s.invertOrbit);
        s.zoomSensitivity = clamp(getDbl(m, "zoomSensitivity", s.zoomSensitivity), 0.25, 2.5);

        s.graphicsQuality = validQuality(getStr(m, "graphicsQuality", s.graphicsQuality));
        s.particleDensity = clamp(getDbl(m, "particleDensity", s.particleDensity), 0.2, 1.5);
        s.glowEnabled = getBool(m, "glowEnabled", s.glowEnabled);
        s.cardTiltEnabled = getBool(m, "cardTiltEnabled", s.cardTiltEnabled);
        s.reducedMotion = getBool(m, "reducedMotion", s.reducedMotion);
        s.showFps = getBool(m, "showFps", s.showFps);

        s.theme = validTheme(getStr(m, "theme", s.theme));
        s.colorMode = validColorMode(getStr(m, "colorMode", s.colorMode));

        s.hintNudgeSeconds = Math.max(0, Math.min(300, getInt(m, "hintNudgeSeconds", s.hintNudgeSeconds)));
        s.showStrategyTags = getBool(m, "showStrategyTags", s.showStrategyTags);
        s.highContrast = getBool(m, "highContrast", s.highContrast);
        s.compactHud = getBool(m, "compactHud", s.compactHud);
        return s;
    }

    public static String validQuality(String q) {
        if (q == null) return "HIGH";
        String up = q.trim().toUpperCase();
        return switch (up) {
            case "LOW", "MEDIUM", "HIGH", "ULTRA" -> up;
            default -> "HIGH";
        };
    }

    public static String validTheme(String t) {
        if (t == null) return "aether";
        String lo = t.trim().toLowerCase();
        return switch (lo) {
            case "aether", "helios", "cryo", "hyperion", "sakura", "obsidian" -> lo;
            default -> "aether";
        };
    }

    public static String validColorMode(String c) {
        if (c == null) return "light";
        return "dark".equalsIgnoreCase(c.trim()) ? "dark" : "light";
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static double getDbl(Map<String, Object> m, String k, double def) {
        Object v = m.get(k);
        return v instanceof Number n ? n.doubleValue() : def;
    }

    private static int getInt(Map<String, Object> m, String k, int def) {
        Object v = m.get(k);
        return v instanceof Number n ? n.intValue() : def;
    }

    private static boolean getBool(Map<String, Object> m, String k, boolean def) {
        Object v = m.get(k);
        return v instanceof Boolean b ? b : def;
    }

    private static String getStr(Map<String, Object> m, String k, String def) {
        Object v = m.get(k);
        return v != null ? String.valueOf(v) : def;
    }
}
