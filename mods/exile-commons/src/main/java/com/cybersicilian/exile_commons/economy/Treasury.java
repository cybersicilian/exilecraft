package com.cybersicilian.exile_commons.economy;

/**
 * Anything that holds coins: a town's market, a realm's coffer. Coins can't be made, so every rule that moves
 * coins takes them from one treasury and adds them to another.
 */
public interface Treasury {
    /** Copper held. */
    long treasury();

    /** Adds (or, with a negative amount, takes) copper; never goes below zero. */
    void addTreasury(long copper);
}
