package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ScalingTest {
    private final RulesConfig cfg = RulesConfig.DEFAULTS;

    @Test
    void monsterCurveMatchesTheSpec() {
        assertEquals(1.0, Scaling.monsterMultiplier(1, cfg));
        assertEquals(6.9, Scaling.monsterMultiplier(45, cfg), 0.2);
        assertEquals(78.0, Scaling.monsterMultiplier(100, cfg), 1.0);
    }

    @Test
    void rarityGates() {
        assertEquals(Scaling.Rarity.COMMON, Scaling.maxRarity(4));
        assertEquals(Scaling.Rarity.UNCOMMON, Scaling.maxRarity(5));
        assertEquals(Scaling.Rarity.EPIC, Scaling.maxRarity(40));
        assertEquals(Scaling.Rarity.ANCIENT, Scaling.maxRarity(100));
    }

    @Test
    void bossHealthScalesWithPlayers() {
        assertEquals(1000, Scaling.bossHealth(1000, 4, cfg), 1e-9);
        double solo = Scaling.bossHealth(1000, 1, cfg);
        assertEquals(1000 / 3.25, solo, 1e-9);
    }

    @Test
    void partyFactorIsOneSoloAndGrowsPerPlayer() {
        assertEquals(1.0, Scaling.partyHealthFactor(0, cfg), 1e-9);
        assertEquals(1.0, Scaling.partyHealthFactor(1, cfg), 1e-9);
        assertEquals(3.25, Scaling.partyHealthFactor(4, cfg), 1e-9);
        // The same curve as a boss tuned for four: solo is a quarter-ish of the four-player health.
        assertEquals(Scaling.bossHealth(1000, 1, cfg) * Scaling.partyHealthFactor(4, cfg), 1000, 1e-9);
    }

    @Test
    void actBandsCoverOneToHundred() {
        assertEquals(0, Scaling.actForLevel(1));
        assertEquals(4, Scaling.actForLevel(30));
        assertEquals(10, Scaling.actForLevel(90));
        assertEquals(10, Scaling.actForLevel(100));
        assertEquals(11, Scaling.ACT_BANDS.length);
    }

    @Test
    void coinsSplitAndRejoin() {
        Coins.Purse p = Coins.split(1_234_567);
        assertEquals(new Coins.Purse(1, 23, 45, 67), p);
        assertEquals(1_234_567, p.totalCopper());
        assertEquals("copper", Coins.topCoinForAct(0));
        assertEquals("silver", Coins.topCoinForAct(4));
        assertEquals("diamond", Coins.topCoinForAct(10));
        assertEquals(18, Inventory.slotsForAct(0));
        assertEquals(27, Inventory.slotsForAct(3));
        assertEquals(54, Inventory.slotsForAct(9));
    }
}
