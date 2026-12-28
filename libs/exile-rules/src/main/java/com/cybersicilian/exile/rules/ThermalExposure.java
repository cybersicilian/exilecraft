package com.cybersicilian.exile.rules;

/** A neutral range separates freezing and melting, so small temperature swings cannot churn a pool. */
public enum ThermalExposure {
    NONE, FREEZE, THAW, STRONG_HEAT;

    public enum Material {
        WATER, WATER_CAULDRON, ICE, SNOW_LAYER, SNOW_BLOCK, POWDER_SNOW, POWDER_CAULDRON, PACKED_ICE
    }

    public static ThermalExposure of(boolean enclosed, RoomClimate.Reading air) {
        if (!enclosed) return NONE;
        return switch (air.warmth()) {
            case FREEZING -> FREEZE;
            case HOT -> air.tempC() >= 40 ? STRONG_HEAT : THAW;
            default -> NONE;
        };
    }

    /** Consecutive one-minute samples. Zero means this material stays as it is. */
    public int minutes(Material material) {
        return switch (material) {
            case WATER, WATER_CAULDRON -> this == FREEZE ? 3 : 0;
            case SNOW_LAYER -> hot() ? 1 : 0;
            case POWDER_SNOW, POWDER_CAULDRON -> hot() ? 2 : 0;
            case ICE, SNOW_BLOCK -> this == STRONG_HEAT ? 2 : this == THAW ? 3 : 0;
            case PACKED_ICE -> this == STRONG_HEAT ? 6 : 0;
        };
    }

    private boolean hot() { return this == THAW || this == STRONG_HEAT; }
}
