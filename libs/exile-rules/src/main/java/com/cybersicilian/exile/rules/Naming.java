package com.cybersicilian.exile.rules;

import java.util.Optional;

/**
 * Names typed for an item from the hand (a name tag, #897): the anvil's limit of 50 characters, no control characters,
 * and no XP cost (the pack has no XP). A blank name clears the item's name.
 */
public final class Naming {
    private Naming() {}

    /** Vanilla's anvil limit. */
    public static final int MAX_LENGTH = 50;

    /** The name to set, or empty to clear it: control characters dropped, trimmed, cut to {@link #MAX_LENGTH}. */
    public static Optional<String> clean(String raw) {
        if (raw == null) return Optional.empty();
        StringBuilder out = new StringBuilder(Math.min(raw.length(), MAX_LENGTH));
        raw.codePoints().filter(c -> c >= 0x20 && c != 0x7f && c != 0xa7).forEach(out::appendCodePoint);
        String name = out.toString().strip();
        if (name.length() > MAX_LENGTH) name = name.substring(0, MAX_LENGTH).strip();
        return name.isEmpty() ? Optional.empty() : Optional.of(name);
    }
}
