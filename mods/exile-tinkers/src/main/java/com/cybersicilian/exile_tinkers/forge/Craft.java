package com.cybersicilian.exile_tinkers.forge;

import java.util.Locale;
import java.util.Optional;

/**
 * How a part was made, for its tooltip ("Fine, whittled by Ian") and the skill it trains. New ones go last:
 * the network codec sends the ordinal.
 */
public enum Craft {
    FORGED, WHITTLED, CARVED, KNAPPED, CUT,
    /** Pressed from a blank by a Create press ({@link PressedParts}, #303): a fixed grade, no maker. */
    PRESSED;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Craft> byId(String id) {
        for (Craft c : values()) {
            if (c.id().equals(id)) {
                return Optional.of(c);
            }
        }
        return Optional.empty();
    }
}
