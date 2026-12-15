package com.cybersicilian.exile.rules.chemistry;

import java.util.List;

/**
 * Corrosion as a trait read from makeup (#982; Materials tab rule 3, "chemistry sets the traits"). A metal whose
 * makeup is mostly iron rusts: a tool or a piece of armour made mostly of it wears twice as fast while it is used
 * wet, unless it was oiled. Chromium or nickel in the iron (stainless) keeps the rust off; copper with tin or zinc
 * (bronze, brass) resists in its own right; copper alone patinas, which costs it nothing. Tin is a plating (material-roles C16): as makeup
 * by itself it gives nothing, and it protects only as a coat, which nothing wears yet. Nothing is assigned by hand: the kind follows from the element list, main element first ({@link Makeup#elements}). Pure.
 */
public final class Corrosion {
    private Corrosion() {}

    /** What the wet does to a metal. */
    public enum Kind {
        /** Mostly iron: wears faster used wet, unless oiled. */
        RUSTS,
        /** Copper alone: it greens over, and the patina costs nothing. */
        PATINAS,
        /** Keeps the wet off by its makeup (stainless, bronze, brass). */
        RESISTS,
        /** Not a metal the wet cares about (gold, cobalt, wood, bone). */
        INERT
    }

    /** How long an oiling lasts, in ticks: a day. */
    public static final int OIL_TICKS = 24000;
    /** How many times as fast a rusting piece wears while it is used wet. */
    public static final int WET_WEAR = 2;

    /** The kind of a makeup's element list, main element first. */
    public static Kind of(List<String> elements) {
        if (elements == null || elements.isEmpty()) return Kind.INERT;
        return switch (elements.get(0)) {
            case "Fe" -> elements.contains("Cr") || elements.contains("Ni") ? Kind.RESISTS : Kind.RUSTS;
            case "Cu" -> elements.contains("Sn") || elements.contains("Zn") ? Kind.RESISTS : Kind.PATINAS;
            default -> Kind.INERT;
        };
    }

    /**
     * The kind of a piece built from several parts: it rusts when more than half of its metal parts rust (parts that
     * are {@link Kind#INERT} are not metal the wet cares about and don't vote); else it takes its first metal part's
     * kind, a rusting minority counting as resisted.
     */
    public static Kind ofParts(List<Kind> parts) {
        int metal = 0, rust = 0;
        Kind first = Kind.INERT;
        for (Kind k : parts) {
            if (k == null || k == Kind.INERT) continue;
            metal++;
            if (k == Kind.RUSTS) rust++;
            else if (first == Kind.INERT) first = k;
        }
        if (metal == 0) return Kind.INERT;
        if (rust * 2 > metal) return Kind.RUSTS;
        return first == Kind.INERT ? Kind.RESISTS : first;
    }

    /** Whether an oiling done until {@code oiledUntil} still holds at {@code now} (game ticks). */
    public static boolean oiled(long oiledUntil, long now) { return now < oiledUntil; }

    /** The wear a use of {@code amount} costs a piece of this kind. */
    public static int wear(Kind kind, boolean wet, boolean oiled, int amount) {
        return kind == Kind.RUSTS && wet && !oiled && amount > 0 ? amount * WET_WEAR : amount;
    }
}
