package com.cybersicilian.exile_legends.raids;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_legends.raids.invasion.InvasionDefinition;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Biters played for horror (2026-11-30): night waves, eruptions, the dread fog and the hive's hunt. */
class BitersHorrorTest {
    private static JsonObject file(String path) throws java.io.IOException {
        return JsonParser.parseString(Files.readString(Path.of("src/main/resources/data/exile_legends/legends/" + path)))
                .getAsJsonObject();
    }

    // --- night ---

    @Test
    void smogNightComesOnlyInTheDark() throws java.io.IOException {
        InvasionDefinition smog = InvasionDefinition.parse("exile_legends:smog_night", file("invasions/smog_night.json"));
        assertTrue(smog.darkOnly());
        assertTrue(smog.stopsAtDawn(), "the wave on the field at first light is its last");
        InvasionDefinition plain = InvasionDefinition.parse("a:b", JsonParser.parseString(
                "{\"waves\": [{\"groups\": [{\"entity\": \"a:c\"}]}]}").getAsJsonObject());
        assertFalse(plain.stopsAtDawn(), "other invasions fight on to the second dawn");
    }

    // --- eruptions ---

    @Test
    void theBitersBurrowersEruptOnlyOverHeavySmokeOnceTheyCome() throws java.io.IOException {
        RaidForce f = RaidForce.parse("exile_legends:biters", file("raid_forces/biters.json"));
        Eruption e = f.eruption().orElseThrow();
        assertEquals(0.4, e.minPollution());
        assertEquals(0, f.erupting(6, 0.9, 4), "no burrowers before Act 5");
        assertEquals(0, f.erupting(6, 0.3, 7), "below the line they march in");
        assertEquals(2, f.erupting(6, 0.4, 5), "a third of the band");
        assertEquals(1, f.erupting(1, 1, 7), "at least one");
        for (int i = 0; i < 30; i++) {
            assertEquals(Optional.of("minetorio:burrower"), f.raider(RaidDirector.Role.SAPPER, 5, new Random(i)));
        }
    }

    @Test
    void smogNightsBurrowersAreErupters() throws java.io.IOException {
        InvasionDefinition smog = InvasionDefinition.parse("exile_legends:smog_night", file("invasions/smog_night.json"));
        assertTrue(smog.eruption().isPresent());
        assertTrue(smog.waves().stream().flatMap(w -> w.groups().stream())
                .filter(g -> g.entity().equals("minetorio:burrower"))
                .allMatch(g -> g.role() == RaidRole.ERUPTER));
        assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b", JsonParser.parseString(
                "{\"waves\": [{\"groups\": [{\"entity\": \"a:c\", \"role\": \"erupter\"}]}]}").getAsJsonObject()),
                "erupters need an eruption");
    }

    @Test
    void anEruptionComesUpInsideTheTownNearTheGoal() {
        Random rng = new Random(11);
        for (int i = 0; i < 200; i++) {
            int[] s = Eruption.spot(40, 0, 0, 0, 96, rng, (x, z) -> true).orElseThrow();
            double fromGoal = Math.hypot(s[0] - 40, s[1]);
            assertTrue(fromGoal >= Eruption.RING_MIN - 1 && fromGoal <= Eruption.RING_MAX + 1, "near the goal, not on it");
            assertTrue(Math.hypot(s[0], s[1]) <= 96, "inside the town's ground");
        }
    }

    @Test
    void neverOutsideTheTownEvenWhenTheGoalIsAtItsEdge() {
        Random rng = new Random(5);
        for (int i = 0; i < 200; i++) {
            Eruption.spot(90, 0, 0, 0, 96, rng, (x, z) -> true)
                    .ifPresent(s -> assertTrue(Math.hypot(s[0], s[1]) <= 96));
        }
    }

    @Test
    void concreteStopsAnEruption() {
        Random rng = new Random(3);
        // Concrete east of x = 40: the eruption comes up west of it, or not at all.
        for (int i = 0; i < 200; i++) {
            Eruption.spot(40, 0, 0, 0, 96, rng, (x, z) -> x < 40).ifPresent(s -> assertTrue(s[0] < 40));
        }
        assertEquals(Optional.empty(), Eruption.spot(40, 0, 0, 0, 96, rng, (x, z) -> false), "a town floored in concrete");
    }

    @Test
    void anEruptionOnlyTriesItsDraws() {
        Set<String> tried = new java.util.HashSet<>();
        Eruption.spot(0, 0, 0, 0, 96, new Random(1), (x, z) -> tried.add(x + "," + z) && false);
        assertTrue(tried.size() <= Eruption.TRIES);
    }

    @Test
    void eruptionCountsAndBadFiles() {
        Eruption e = new Eruption(0.4, 0.34, 30, 3);
        assertEquals(0, e.count(0));
        assertEquals(1, e.count(2));
        assertEquals(3, e.count(9));
        assertEquals(0, new Eruption(0.4, 0, 30, 3).count(9), "share 0: none");
        assertThrows(IllegalArgumentException.class, () -> Eruption.parse("x",
                JsonParser.parseString("{\"eruption\": {\"warning_seconds\": 0}}").getAsJsonObject()));
        assertEquals(Optional.empty(), Eruption.parse("x", new JsonObject()));
    }

    // --- dread ---

    @Test
    void thePackThickensTheFogAStrayDoesNot() {
        assertEquals(0, Dread.fog(2));
        assertTrue(Dread.fog(Dread.PACK) > 0);
        assertEquals(1, Dread.fog(Dread.SWARM));
        assertEquals(1, Dread.fog(50));
        assertTrue(Dread.fog(5) < Dread.fog(6));
    }

    @Test
    void theFogClosesInButNeverOpensPastItsOwn() {
        assertEquals(192F, Dread.farPlane(192F, 0));
        assertEquals(Dread.CLOSEST, Dread.farPlane(192F, 1));
        float half = Dread.farPlane(192F, 0.5);
        assertTrue(half < 192F && half > Dread.CLOSEST);
        assertEquals(10F, Dread.farPlane(10F, 1), "already closer: left alone");
    }

    @Test
    void theFogEasesInAndOut() {
        double s = 0;
        int ticks = 0;
        while (s < 1) {
            s = Dread.ease(s, 1);
            ticks++;
        }
        assertEquals(40, ticks, "about two seconds");
        assertEquals(0.975, Dread.ease(1, 0), 1e-9);
    }

    @Test
    void heardBeforeSeen() {
        assertFalse(Dread.chitters(10), "in sight already");
        assertTrue(Dread.chitters(40));
        assertFalse(Dread.chitters(200), "too far to hear");
    }

    @Test
    void theHiveHearsYouTheLongerYouStay() {
        assertEquals(0, Dread.huntRange(60, false), "the grace");
        assertEquals(Dread.HUNT_NEAR, Dread.huntRange(Dread.GRACE_SECONDS, false));
        assertTrue(Dread.huntRange(Dread.GRACE_SECONDS + 300, false) > Dread.HUNT_NEAR);
        assertEquals(Dread.HUNT_FAR, Dread.huntRange(100_000, false));
        assertEquals(Dread.HUNT_FAR / 2, Dread.huntRange(100_000, true), "crouching: heard at half");
    }
}
