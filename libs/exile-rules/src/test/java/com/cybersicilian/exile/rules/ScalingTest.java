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
    void healthCeilingCoversScaledBossesThatVanillaWouldClamp() {
        double regent = 1400;
        double orreryForFour = 480 * Scaling.partyHealthFactor(4, cfg);
        assertTrue(regent > Scaling.VANILLA_MAX_HEALTH && orreryForFour > Scaling.VANILLA_MAX_HEALTH);
        // A whole server in one fight, on the biggest base health, under an invasion leader's x3: still inside.
        double worst = regent * 3 * Scaling.partyHealthFactor(32, cfg);
        assertTrue(worst < Scaling.MAX_HEALTH_CEILING, "ceiling " + Scaling.MAX_HEALTH_CEILING + " under " + worst);
        // Health is a float: the ceiling must be a value a float holds exactly.
        assertEquals(Scaling.MAX_HEALTH_CEILING, (double) (float) Scaling.MAX_HEALTH_CEILING);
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
        assertEquals(18, Inventory.slotsForAct(0));
        assertEquals(27, Inventory.slotsForAct(3));
        assertEquals(54, Inventory.slotsForAct(9));
    }

    @Test
    void partyMobsGrowWithPlayersNear() {
        assertEquals(1.0, Scaling.partyMobHealth(1), 1e-9);
        assertEquals(1.75, Scaling.partyMobHealth(4), 1e-9);
        assertEquals(1.75, Scaling.partyMobHealth(9), 1e-9, "capped at four");
        assertEquals(0, Scaling.partyMobJoiners(1, 0.0));
        assertEquals(1, Scaling.partyMobJoiners(2, 0.34));
        assertEquals(0, Scaling.partyMobJoiners(2, 0.36));
        assertEquals(1, Scaling.partyMobJoiners(4, 0.99), "1.05 extra: one always");
        assertEquals(2, Scaling.partyMobJoiners(4, 0.01));
    }
}
