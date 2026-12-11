package com.cybersicilian.exile_legends.raids.invasion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.defence.RaidRole;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Invasion leaders as barred minibosses (#1166): the file's leader block and the rules its verbs follow. */
class InvasionLeaderTest {
    private static final String WAVES = "\"waves\": [{\"groups\": [{\"entity\": \"x\", \"count\": 2}]},"
            + " {\"groups\": [{\"entity\": \"y\", \"points\": 3}]}]";

    private static JsonObject json(String s) {
        return JsonParser.parseString(s).getAsJsonObject();
    }

    private static InvasionDefinition shipped(String path) throws IOException {
        return InvasionDefinition.parse("exile_legends:" + path, json(Files.readString(
                Path.of("src/main/resources/data/exile_legends/legends/invasions/" + path + ".json"))));
    }

    @Test
    void aLeaderComesWithTheLastWaveAndCountsTowardTheBar() {
        InvasionDefinition d = InvasionDefinition.parse("a:b", json("{\"name\": \"The Test\", \"leader\": {\"entity\": \"z\"}, " + WAVES + "}"));
        InvasionDefinition.Leader l = d.leader().orElseThrow();
        assertEquals(1, l.wave(), "the last wave by default");
        assertEquals("The Test", l.name(), "named after its invasion by default");
        assertEquals(1.0, l.health());
        assertEquals(10, l.points());
        assertEquals(InvasionDefinition.Verb.NONE, l.verb());
        assertEquals(2, d.wavePoints(0));
        assertEquals(13, d.wavePoints(1), "the leader's points ride with its wave");
        assertEquals(15, d.points());
        InvasionDefinition first = InvasionDefinition.parse("a:b", json("{\"leader\": {\"entity\": \"z\", \"wave\": 1, \"points\": 4}, " + WAVES + "}"));
        assertEquals(6, first.wavePoints(0));
        assertEquals(Optional.empty(), InvasionDefinition.parse("a:b", json("{" + WAVES + "}")).leader());
    }

    @Test
    void refusesABrokenLeader() {
        for (String bad : new String[]{"{\"name\": \"no entity\"}", "{\"entity\": \"z\", \"wave\": 3}", "{\"entity\": \"z\", \"wave\": 0}",
                "{\"entity\": \"z\", \"health\": 0.5}", "{\"entity\": \"z\", \"verb\": \"teleports\"}",
                "{\"entity\": \"z\", \"verb\": \"stack_fed\"}", "{\"entity\": \"z\", \"drop\": {\"count\": 2}}"}) {
            assertThrows(IllegalArgumentException.class, () -> InvasionDefinition.parse("a:b", json("{\"leader\": " + bad + ", " + WAVES + "}")), bad);
        }
    }

    /** Smog Night's verb: fed while the stack's air is at or over the line; any other leader is never fed. */
    @Test
    void aStackFedLeaderIsFedOnlyWhileTheStackSmokes() {
        assertTrue(InvasionPlan.fed(InvasionDefinition.Verb.STACK_FED, 0.25, 0.25));
        assertFalse(InvasionPlan.fed(InvasionDefinition.Verb.STACK_FED, 0.24, 0.25), "cleaned below the line, it starves");
        assertFalse(InvasionPlan.fed(InvasionDefinition.Verb.NONE, 1.0, 0.25));
        assertEquals(0.5F, InvasionPlan.FED_SHARE);
        assertTrue(InvasionPlan.LEADER_LEASH > InvasionSpawner.MUSTER, "a leader musters inside its own leash");
    }

    @Test
    void smogNightIsLedByTheStackfed() throws IOException {
        InvasionDefinition d = shipped("smog_night");
        InvasionDefinition.Leader l = d.leader().orElseThrow();
        assertEquals("minetorio:behemoth_biter", l.entity());
        assertEquals(InvasionDefinition.Verb.STACK_FED, l.verb());
        assertEquals(d.minPollution(), l.feedsAbove(), "fed over the line that drew the invasion");
        assertEquals(d.waves().size() - 1, l.wave());
        assertTrue(l.health() > 1, "a miniboss, not one more behemoth");
        assertEquals(Optional.of(new InvasionDefinition.Drop("immersive_weathering:soot", 8)), l.drop());
    }

    /** The Gleaning's elder (#1166): a thief that blinks away with the stack at the edge; its tell shows before then. */
    @Test
    void theGleaningIsLedByAnElderWhoBlinks() throws IOException {
        InvasionDefinition d = shipped("gleaning");
        InvasionDefinition.Leader l = d.leader().orElseThrow();
        assertEquals("endermanoverhaul:end_enderman", l.entity());
        assertEquals(InvasionDefinition.Verb.BLINK, l.verb());
        assertEquals(com.cybersicilian.exile_legends.raids.RaidTarget.STORES, d.target(), "it marches on the stores");
        assertTrue(InvasionPlan.BLINK_TELL > 0 && InvasionPlan.BLINK_TELL < 1, "the tell comes before the blink");
    }

    /** A crater leader's trick (#1166): one crater always gives the same trick, and craters spread over the table. */
    @Test
    void aCraterAlwaysGivesItsOwnTrick() {
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (long crater = 0; crater < 64; crater++) {
            int t = InvasionPlan.craterTrick(4, crater * 31L + (crater << 32));
            assertTrue(t >= 0 && t < 4);
            assertEquals(t, InvasionPlan.craterTrick(4, crater * 31L + (crater << 32)), "the same crater, the same trick");
            seen.add(t);
        }
        assertEquals(4, seen.size(), "every trick has its craters");
        assertThrows(IllegalArgumentException.class, () -> InvasionPlan.craterTrick(0, 1));
        assertEquals(InvasionDefinition.Verb.CRATER, InvasionDefinition.parse("a:b",
                json("{\"variant\": \"starborn\", \"leader\": {\"entity\": \"z\", \"verb\": \"crater\"}, " + WAVES + "}")).leader().orElseThrow().verb());
    }

    @Test
    void theCinderHostIsLedByTheWildfire() throws IOException {
        InvasionDefinition d = shipped("cinder_host");
        assertEquals("boss/slag_regent", d.unlock(), "Act 5, after the Slag Regent");
        assertEquals(java.util.List.of("friendsandfoes"), d.requires());
        InvasionDefinition.Leader l = d.leader().orElseThrow();
        assertEquals("friendsandfoes:wildfire", l.entity());
        assertEquals(InvasionDefinition.Verb.NONE, l.verb(), "its own shields are its fight");
        assertEquals(d.waves().size() - 1, l.wave());
        assertTrue(d.waves().stream().flatMap(w -> w.groups().stream())
                .allMatch(g -> g.entity().equals("minecraft:blaze") || g.entity().equals("minecraft:piglin_brute")));
        assertTrue(d.waves().stream().flatMap(w -> w.groups().stream()).filter(g -> g.role() == RaidRole.BREACHER)
                .allMatch(g -> g.entity().equals("minecraft:piglin_brute")), "brutes breach");
    }
}
