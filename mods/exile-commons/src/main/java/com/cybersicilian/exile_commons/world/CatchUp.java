package com.cybersicilian.exile_commons.world;

/**
 * The one catch-up a world runs when it links to its sim database (#2364): the database kept the world's clock running
 * at 20 ticks a real second while the server was off, so the overworld's day time moves on to the database's, never
 * back. Plain arithmetic, apart from {@link EconomyLink}, so a unit test holds it to the forward-only rule.
 */
final class CatchUp {
    private CatchUp() {
    }

    /**
     * The overworld day time to set on link: the database's when it is ahead, else the game's own. A database behind the
     * game (restored from an older copy, or knowing no time yet, 0) never moves the game back.
     */
    static long dayTime(long game, long db) {
        return Math.max(game, db);
    }
}
