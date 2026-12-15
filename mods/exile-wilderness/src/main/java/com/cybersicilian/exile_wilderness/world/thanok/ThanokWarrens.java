package com.cybersicilian.exile_wilderness.world.thanok;

import static com.cybersicilian.exile_wilderness.world.thanok.ThanokPlan.*;

import com.cybersicilian.exile_wilderness.world.capital.Capitals;
import com.cybersicilian.exile_wilderness.world.thanok.MinesOfThanok.Mason;

/**
 * The Warrens (docs/places/mines-of-thanok.md § The parts): the Runehands' pen against the cavern's west wall, planned
 * and furnished by the capitals' planner from the style {@code thanok_warrens} (rooms are data:
 * {@code exile/quarters/thanok_warrens.json}): cramped gang cells each with its shackle post, the shared kitchen in
 * the middle, the overseers' posts by the gates, and the shrine the overseers have not found. Its people are Exile
 * Legends' bondsmen and overseers, stood by the planner as a capital's residents are.
 */
final class ThanokWarrens {
    static final String STYLE = "thanok_warrens";

    private ThanokWarrens() {
    }

    static void build(Mason m) {
        Capitals.lay(m.level(), m.box(), m.world(WARRENS_X, FLOOR, 0), STYLE, m.seed() ^ 0x57A22E45L);
    }
}
