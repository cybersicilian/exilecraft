package com.cybersicilian.exile_legends.folk;

import java.util.UUID;

/**
 * Something a townsperson remembers: a liked dish, a friend's death, a gift. Its weight (-20 to 20) feeds mood
 * and fades to nothing over {@code fadeDays}.
 *
 * @param about the person or player it concerns, or null
 * @param detail free text for the line they say ("Mara", "a copper ingot"), may be ""
 */
public record Memory(String kind, int weight, long day, int fadeDays, UUID about, String detail) {
    public static final int MAX_WEIGHT = 20;

    public Memory {
        weight = Math.max(-MAX_WEIGHT, Math.min(MAX_WEIGHT, weight));
        fadeDays = Math.max(1, fadeDays);
        detail = detail == null ? "" : detail;
    }

    public Memory(String kind, int weight, long day, int fadeDays) {
        this(kind, weight, day, fadeDays, null, "");
    }

    /** What it weighs today: full on the day, falling straight to zero at {@code day + fadeDays}. */
    public double strength(long today) {
        long age = Math.max(0, today - day);
        if (age >= fadeDays) return 0;
        return weight * (1.0 - (double) age / fadeDays);
    }

    public boolean faded(long today) {
        return today - day >= fadeDays;
    }

    public boolean sameAs(Memory o) {
        return kind.equals(o.kind) && java.util.Objects.equals(about, o.about);
    }
}
