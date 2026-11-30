package com.cybersicilian.exile.rules.wiring;

import java.util.Locale;
import java.util.Optional;

/**
 * The pack's four wire colours (design document, Wiring instead of redstone): wires of different colours share a
 * block and never connect, so one tile can hold four separate circuits. The energy wires (Exile Core wiring, #1230) use
 * them today; the signal wiring will use the same four.
 */
public enum WireColour {
    RED, BLUE, GREEN, YELLOW;

    /** Lower-case id, used in registry names ({@code exile_core:red_wire}) and data. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The registry path of this colour's wire, e.g. {@code red_wire}. */
    public String wirePath() {
        return id() + "_wire";
    }

    /** Whether a wire of this colour joins a wire of {@code other}: only the same colour. */
    public boolean joins(WireColour other) {
        return this == other;
    }

    public static Optional<WireColour> byId(String id) {
        for (WireColour c : values()) {
            if (c.id().equals(id)) return Optional.of(c);
        }
        return Optional.empty();
    }
}
