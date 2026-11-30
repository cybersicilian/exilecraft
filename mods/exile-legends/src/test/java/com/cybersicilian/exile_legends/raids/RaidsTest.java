package com.cybersicilian.exile_legends.raids;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RaidsTest {
    private static ThreatPressure.TownThreat town(int tier, int pop) {
        return new ThreatPressure.TownThreat(UUID.randomUUID(), "T", tier, pop, 50);
    }

    @Test
    void smokeDrawsRaiders() {
        ThreatPressure.TownThreat clean = town(0, 4);
        ThreatPressure.TownThreat smoky = new ThreatPressure.TownThreat(clean.id(), "T", 0, 4, 50, 1);
        assertEquals(0, ThreatPressure.POLLUTION.pressure(clean), 1e-9);
        double base = RaidDirector.pressure(clean);
        assertTrue(base + ThreatPressure.POLLUTION.pressure(smoky) >= RaidDirector.THRESHOLD,
                "a heavily polluted hamlet draws a band");
    }

    @Test
    void cumulativePollutionRaisesTheBand() {
        // A village of 10 in clean air today, after a long factory past: evolution adds pressure and raiders.
        ThreatPressure.TownThreat fresh = town(1, 10);
        ThreatPressure.TownThreat evolved = new ThreatPressure.TownThreat(fresh.id(), "T", 1, 10, 50, 0, 1);
        assertEquals(0, ThreatPressure.EVOLUTION.pressure(fresh), 1e-9);
        assertEquals(30, ThreatPressure.EVOLUTION.pressure(evolved), 1e-9);
        double before = RaidDirector.pressure(fresh), after = before + ThreatPressure.EVOLUTION.pressure(evolved);
        assertTrue(RaidDirector.bandSize(after) > RaidDirector.bandSize(before), "a bigger band");
        assertTrue(RaidDirector.chance(after) > RaidDirector.chance(before), "a likelier raid");
        assertEquals(15, ThreatPressure.EVOLUTION.pressure(
                new ThreatPressure.TownThreat(fresh.id(), "T", 1, 10, 50, 0, 0.5)), 1e-9);
    }

    @Test
    void biggerTownsDrawMorePressure() {
        assertTrue(RaidDirector.pressure(town(0, 4)) < RaidDirector.THRESHOLD, "hamlets are left alone");
        assertTrue(RaidDirector.pressure(town(1, 10)) >= RaidDirector.THRESHOLD);
        assertTrue(RaidDirector.pressure(town(3, 35)) > RaidDirector.pressure(town(2, 20)));
        assertTrue(RaidDirector.chance(100) <= RaidDirector.MAX_CHANCE);
    }

    @Test
    void oneRaidAtATimeAndTownsCoolDown() {
        ThreatPressure.TownThreat t = town(3, 35);
        Random rng = new Random(5);
        assertEquals(Optional.empty(), RaidDirector.choose(List.of(t), Map.of(), 10, true, rng));
        Map<UUID, Long> last = new HashMap<>(Map.of(t.id(), 8L));
        for (int i = 0; i < 50; i++) {
            assertEquals(Optional.empty(), RaidDirector.choose(List.of(t), last, 10, false, rng));
        }
        boolean hit = false;
        for (int i = 0; i < 50 && !hit; i++) hit = RaidDirector.choose(List.of(t), last, 20, false, rng).isPresent();
        assertTrue(hit);
    }

    @Test
    void bandSizeAndTricks() {
        assertEquals(3, RaidDirector.bandSize(RaidDirector.THRESHOLD));
        assertEquals(10, RaidDirector.bandSize(500));
        List<RaidDirector.Role> ranged = RaidDirector.band(9, Trick.RANGED);
        assertEquals(3, ranged.stream().filter(r -> r == RaidDirector.Role.RANGED).count());
        assertEquals(2, RaidDirector.band(9, Trick.SAPPERS).stream().filter(r -> r == RaidDirector.Role.SAPPER).count());
        assertTrue(RaidDirector.band(6, Trick.FIRE_WARD).stream().allMatch(r -> r == RaidDirector.Role.MELEE));
    }

    @Test
    void escapedLeaderLearnsFromHowItsBandDied() {
        RaidLeader l = new RaidLeader(UUID.randomUUID(), "Varn Ashgrip", UUID.randomUUID(), "Copper Ridge");
        l.lost(DeathCause.PROJECTILE);
        l.lost(DeathCause.FIRE);
        l.lost(DeathCause.FIRE);
        l.escape(400, -20);
        assertEquals(Trick.FIRE_WARD, l.trick);
        assertEquals(RaidLeader.Status.ESCAPED, l.status);
        assertTrue(l.losses.isEmpty());
        l.ride();
        l.escape(0, 0);
        assertEquals(Trick.SAPPERS, l.trick, "a band that never reached anyone learns to dig");
        assertEquals(Trick.CLIMBERS, DeathCause.FALL.lesson());
        assertEquals(Trick.RANGED, DeathCause.MELEE.lesson());
        assertEquals(Trick.SHIELDS, DeathCause.PROJECTILE.lesson());
    }

    @Test
    void raidEnds() {
        assertEquals(RaidDirector.End.LEADER_SLAIN, RaidDirector.check(false, false, 5, 6, false));
        assertEquals(RaidDirector.End.LEADER_ESCAPED, RaidDirector.check(true, true, 1, 6, false));
        assertEquals(RaidDirector.End.NONE, RaidDirector.check(true, true, 2, 6, false));
        assertEquals(RaidDirector.End.LEADER_ESCAPED, RaidDirector.check(true, true, 6, 6, true));
    }

    @Test
    void lairIsThreeToSixHundredBlocksOut() {
        Random rng = new Random(9);
        for (int i = 0; i < 100; i++) {
            int[] p = RaidDirector.lair(1000, -500, rng);
            double d = Math.hypot(p[0] - 1000, p[1] + 500);
            assertTrue(d >= RaidDirector.LAIR_MIN - 1 && d <= RaidDirector.LAIR_MAX + 1, "distance " + d);
        }
        assertEquals("the Nameless", RaidDirector.name(List.of(), List.of("x"), rng));
    }

    @Test
    void pressureIsPluggable() {
        ThreatPressure.TownThreat hamlet = town(0, 2);
        double before = RaidDirector.pressure(hamlet);
        UUID smoky = hamlet.id();
        RaidDirector.addSource(t -> t.id().equals(smoky) ? 40 : 0);
        assertEquals(before + 40, RaidDirector.pressure(hamlet), 1e-9);
    }
}
