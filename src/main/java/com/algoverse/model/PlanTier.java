package com.algoverse.model;

/**
 * Subscription/upgrade tiers controlling daily puzzle attempt limits.
 * All upgrades use local simulated Cosmic Credits (no real billing).
 */
public enum PlanTier {
    CADET("Orbital Cadet", 10, 0, "Standard 10 daily puzzle runs."),
    EXPLORER("Starlight Explorer", 25, 80, "Expanded 25 daily puzzle runs."),
    VOYAGER("Nebula Voyager", 60, 180, "High-capacity 60 daily puzzle runs."),
    QUANTUM("Quantum Unlimited", -1, 350, "Unlimited daily puzzle runs.");

    public final String displayName;
    public final int dailyLimit; // -1 means unlimited
    public final int creditCost;
    public final String description;

    PlanTier(String displayName, int dailyLimit, int creditCost, String description) {
        this.displayName = displayName;
        this.dailyLimit = dailyLimit;
        this.creditCost = creditCost;
        this.description = description;
    }

    public static PlanTier fromString(String name) {
        if (name == null) {
            return CADET;
        }
        for (PlanTier t : values()) {
            if (t.name().equalsIgnoreCase(name.trim())) {
                return t;
            }
        }
        return CADET;
    }
}
