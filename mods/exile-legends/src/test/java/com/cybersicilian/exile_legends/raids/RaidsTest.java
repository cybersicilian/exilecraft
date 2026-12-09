package com.cybersicilian.exile_legends.raids;

import com.cybersicilian.exile.rules.defence.RaidRole;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.story.Blow;
import com.cybersicilian.exile.rules.story.Pacing;
import com.cybersicilian.exile.rules.story.Tension;
import com.cybersicilian.exile_legends.chronicle.ChronicleText;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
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
    void oneRaidAtATimeAndTownsRest() {
        ThreatPressure.TownThreat t = town(3, 35);
        Pacing pace = Pacing.defaults();
        Random rng = new Random(5);
        Tension rested = seen(pace, pace.fresh(), 5);
        assertEquals(Optional.empty(), RaidDirector.choose(List.of(t), pace, id -> rested, true, rng));
        Tension flooded = pace.blow(rested, Blow.DISASTER, "flood");
        for (int i = 0; i < 50; i++) {
            assertEquals(Optional.empty(), RaidDirector.choose(List.of(t), pace, id -> flooded, false, rng),
                    "a town rests after anything loud, not only after a raid");
        }
        Tension after = seen(pace, flooded, 5);
        boolean hit = false;
        for (int i = 0; i < 50 && !hit; i++) hit = RaidDirector.choose(List.of(t), pace, id -> after, false, rng).isPresent();
        assertTrue(hit);
    }

    @Test
    void aLongQuietRaisesTheChanceToItsCap() {
        ThreatPressure.TownThreat t = town(1, 10); // just over the threshold
        Pacing pace = Pacing.defaults();
        Tension rested = seen(pace, pace.fresh(), 5), quiet = seen(pace, rested, 30);
        assertTrue(raids(t, pace, quiet) > raids(t, pace, rested) * 1.3, "a long quiet ends by itself");
        ThreatPressure.TownThreat city = town(3, 60);
        assertEquals(RaidDirector.MAX_CHANCE, RaidDirector.chance(RaidDirector.pressure(city)), 1e-9);
        assertEquals(raids(city, pace, rested), raids(city, pace, quiet), "never past the cap");
    }

    private static int raids(ThreatPressure.TownThreat t, Pacing pace, Tension tension) {
        Random rng = new Random(7);
        int n = 0;
        for (int i = 0; i < 20_000; i++) if (RaidDirector.choose(List.of(t), pace, id -> tension, false, rng).isPresent()) n++;
        return n;
    }

    private static Tension seen(Pacing pace, Tension t, int days) {
        for (int i = 0; i < days; i++) t = pace.seen(t, t.lastDay() == Tension.NO_DAY ? 0 : t.lastDay() + 1);
        return t;
    }

    private static ThreatPressure.TownThreat holding(double riches) {
        return new ThreatPressure.TownThreat(UUID.randomUUID(), "T", 1, 10, 50, 0, 0, riches);
    }

    @Test
    void richesDrawRaidersUpToFullSmokesWeight() {
        ThreatPressure.TownThreat spends = holding(0), hoards = holding(20_000);
        assertEquals(0, ThreatPressure.WEALTH.pressure(spends), 1e-9, "at target with an empty treasury: nothing");
        double spent = RaidDirector.pressure(spends), hoarded = RaidDirector.pressure(hoards);
        assertTrue(RaidDirector.chance(hoarded) > RaidDirector.chance(spent), "a hoard draws a likelier raid");
        assertTrue(RaidDirector.bandSize(hoarded) > RaidDirector.bandSize(spent), "and a bigger band");
        assertEquals(ThreatPressure.WEALTH_CAP, ThreatPressure.WEALTH.pressure(holding(ThreatPressure.RICHES_AT_CAP)), 1e-9);
        assertEquals(ThreatPressure.WEALTH_CAP, ThreatPressure.WEALTH.pressure(holding(50_000_000)), 1e-9);
        assertEquals(21, ThreatPressure.WEALTH.pressure(holding(10_000)), 0.5, "a sapphire is about half of it");
    }

    @Test
    void aSackedTownsPressureHalvesAndHeals() {
        Pacing pace = Pacing.defaults();
        ThreatPressure.TownThreat t = town(2, 20);
        double whole = RaidDirector.pressure(t);
        Tension rested = seen(pace, pace.fresh(), 5), sacked = pace.hurt(rested, 1);
        assertEquals(whole / 2, RaidDirector.pressure(t, pace, sacked), 1e-9);
        assertTrue(RaidDirector.bandSize(RaidDirector.pressure(t, pace, sacked)) < RaidDirector.bandSize(whole));
        assertTrue(raids(t, pace, sacked) < raids(t, pace, rested), "a likelier night of peace");
        assertEquals(0, raids(town(1, 10), pace, sacked), "eased below the threshold: nobody comes to a sacked village");
        assertTrue(RaidDirector.pressure(t, pace, seen(pace, sacked, 13)) < whole);
        assertEquals(whole, RaidDirector.pressure(t, pace, seen(pace, sacked, 14)), 1e-9);
        Tension relieved = pace.relieved(sacked);
        assertTrue(RaidDirector.pressure(t, pace, seen(pace, relieved, 6)) < whole);
        assertEquals(whole, RaidDirector.pressure(t, pace, seen(pace, relieved, 7)), 1e-9, "helping is the way back");
    }

    @Test
    void theRaidsLineSaysWhatDrewIt() throws IOException {
        List<ThreatPressure> all = List.of(ThreatPressure.SIZE, ThreatPressure.WEALTH, ThreatPressure.POLLUTION,
                ThreatPressure.EVOLUTION);
        assertEquals(Optional.of(RaidCause.SIZE), RaidDirector.cause(town(1, 10), all));
        assertEquals(Optional.of(RaidCause.RICHES), RaidDirector.cause(holding(60_000), all));
        assertEquals(Optional.of(RaidCause.SMOKE), RaidDirector.cause(
                new ThreatPressure.TownThreat(UUID.randomUUID(), "T", 0, 4, 50, 1), all));
        assertEquals(Optional.of(RaidCause.OLD_SMOKE), RaidDirector.cause(
                new ThreatPressure.TownThreat(UUID.randomUUID(), "T", 0, 4, 50, 0, 1), all));
        assertEquals(Optional.empty(), RaidDirector.cause(new ThreatPressure.TownThreat(UUID.randomUUID(), "T", 0, 0, 50), all));

        Map<String, String> templates = new HashMap<>();
        try (Reader in = new InputStreamReader(RaidsTest.class.getResourceAsStream(
                "/data/exile_legends/legends/chronicle/raids.json"), StandardCharsets.UTF_8)) {
            JsonParser.parseReader(in).getAsJsonObject().entrySet()
                    .forEach(e -> templates.put(e.getKey(), e.getValue().getAsString()));
        }
        RaidLeader l = new RaidLeader(UUID.randomUUID(), "Varn Ashgrip", UUID.randomUUID(), "Copper Ridge");
        for (boolean returning : new boolean[] {false, true}) {
            for (Optional<RaidCause> cause : List.of(Optional.<RaidCause>empty(), Optional.of(RaidCause.RICHES))) {
                RaidLine line = RaidLine.begun(l, "Copper Ridge", 5, returning, cause);
                String text = ChronicleText.fill(templates.get(line.kind()), line.args());
                assertFalse(text.contains("{"), text);
                assertEquals(cause.isPresent(), text.contains("drawn by its riches"), text);
            }
        }
    }

    @Test
    void bandSizeAndTricks() {
        assertEquals(3, RaidDirector.bandSize(RaidDirector.THRESHOLD));
        assertEquals(10, RaidDirector.bandSize(500));
        List<RaidRole> ranged = RaidDirector.band(9, Trick.RANGED);
        assertEquals(3, ranged.stream().filter(r -> r == RaidRole.RANGED).count());
        assertEquals(2, RaidDirector.band(9, Trick.SAPPERS).stream().filter(r -> r == RaidRole.SAPPER).count());
        assertTrue(RaidDirector.band(6, Trick.FIRE_WARD).stream().allMatch(r -> r == RaidRole.FIGHTER));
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
