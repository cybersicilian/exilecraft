package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PartyHealthTableTest {
    @Test
    void eliteAndBossHealthScaleForOneToFourCharactersInRange() {
        PartyHealthTable.Config cfg = PartyHealthTable.DEFAULTS;
        double baseElite = 100.0;
        double baseBoss = 1000.0;

        assertEquals(100.0, cfg.eliteHealth(baseElite, 1), 1e-6);
        assertEquals(145.0, cfg.eliteHealth(baseElite, 2), 1e-6);
        assertEquals(190.0, cfg.eliteHealth(baseElite, 3), 1e-6);
        assertEquals(235.0, cfg.eliteHealth(baseElite, 4), 1e-6);
        // Clamped above maxPlayers and below 1
        assertEquals(235.0, cfg.eliteHealth(baseElite, 6), 1e-6);
        assertEquals(100.0, cfg.eliteHealth(baseElite, 0), 1e-6);

        assertEquals(1000.0, cfg.bossHealth(baseBoss, 1), 1e-6);
        assertEquals(1750.0, cfg.bossHealth(baseBoss, 2), 1e-6);
        assertEquals(2500.0, cfg.bossHealth(baseBoss, 3), 1e-6);
        assertEquals(3250.0, cfg.bossHealth(baseBoss, 4), 1e-6);
    }
}
