package com.cybersicilian.exile_legends.raids;

import java.util.Locale;

/**
 * What a leader who got away brings back: one answer to how its last band died. Each is a thing the band does
 * (walk through fire, climb, raise shields, shoot back, dig in), not a number on a sheet.
 */
public enum Trick {
    NONE, FIRE_WARD, CLIMBERS, SHIELDS, RANGED, SAPPERS;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Trick byId(String id) {
        try {
            return valueOf(id.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException e) {
            return NONE;
        }
    }
}
