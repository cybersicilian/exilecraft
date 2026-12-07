package com.cybersicilian.exile_commons.town;

import java.util.Set;

/**
 * Work a town keeps people at whatever the market pays: the watch. A person on a duty is left out of the daily job
 * choice, and the town drafts or stands down guards to keep {@link #guardsWanted} on watch. Which ids are duties
 * comes from Commons' workplaces data ({@code "duty": true}). No Minecraft types.
 */
public final class Duties {
    public static final String GUARD = "guard";
    /** Duty ids; replaced on data reload. */
    public static volatile Set<String> ids = Set.of(GUARD);
    /** One guard for every this many people. */
    public static final int PEOPLE_PER_GUARD = 8;
    /** Guards each guardhouse adds. */
    public static final int GUARDS_PER_GUARDHOUSE = 2;

    private Duties() {
    }

    public static boolean is(String profession) {
        return profession != null && ids.contains(profession);
    }

    /** Smallest town that keeps a watch. */
    public static final int WATCH_FROM = 4;

    /** A hamlet of four keeps one guard, a town of sixteen two, and each guardhouse adds two. */
    public static int guardsWanted(int population, int guardhouses) {
        int watch = population < WATCH_FROM ? 0 : Math.max(1, population / PEOPLE_PER_GUARD);
        return watch + GUARDS_PER_GUARDHOUSE * Math.max(0, guardhouses);
    }

    /** At most one in this many townsfolk is drafted to stand the posts a commander set (#1923). */
    public static final int MOST_POSTED = 3;

    /**
     * Guards wanted with {@code posts} guard posts set from a Command Post (#1923): every post wants a guard, so the
     * books draft for them, but never more than one in {@link #MOST_POSTED} of the people. Standing posts costs the
     * town hands at its stations: the trade between work and watch.
     */
    public static int guardsWanted(int population, int guardhouses, int posts) {
        int base = guardsWanted(population, guardhouses);
        return Math.max(base, Math.min(Math.max(0, posts), population / MOST_POSTED));
    }
}
