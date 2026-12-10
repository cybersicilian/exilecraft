package com.cybersicilian.exile_command.role.growth;

/**
 * What the world's history says of a place before its chunks generate: the Annal planet plan and its pre-history run
 * (#3163; the region graph of U7, the region histories of U6 and U8), read at worldgen through the Minecraft adapter
 * (#3194). A region whose history ends with its people still living there is a <b>seat</b>: people chose the spot long
 * ago, so a settlement there needs one fewer of the builder's needs ({@link SiteScore#needsFor}). A region whose site
 * fell to ruin shelters a new settlement as a ruin structure nearby does. Without a history installed (no adapter,
 * a GameTest, a world made before Annal) every place reads {@link Mark#NONE} and the needs alone decide.
 *
 * <p>The adapter installs one with {@link #install} once the plan for the world's seed is read; it must be a pure
 * function of the seed and the position (worldgen asks from many threads, in any order). Roads between seats are the
 * region graph's edges between living regions, laid by the same adapter (#3197).
 */
@FunctionalInterface
public interface SiteHistory {
    /** What history left at a place. */
    enum Mark {
        /** Nobody settled here, or history is not known. */
        NONE,
        /** A site was here and fell to ruin: shelter for whoever comes next. */
        RUIN,
        /** People still live here when the game begins: a seat. */
        LIVING
    }

    /** What history left at block ({@code x}, {@code z}) of the world with this seed. */
    Mark at(long seed, int x, int z);

    /** No history: every place is {@link Mark#NONE}. */
    SiteHistory NONE = (seed, x, z) -> Mark.NONE;

    /** The history worldgen reads now. */
    static SiteHistory current() {
        return Installed.history;
    }

    /** Sets the history worldgen reads ({@code null} goes back to {@link #NONE}). */
    static void install(SiteHistory history) {
        Installed.history = history == null ? NONE : history;
    }

    /** Where the installed history is kept. */
    final class Installed {
        private static volatile SiteHistory history = NONE;

        private Installed() {
        }
    }
}
