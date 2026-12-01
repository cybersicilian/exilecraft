package com.cybersicilian.exile_legends.raids;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** MineTorio's biters as the polluter raid (#1146): the shipped force file, by act and by air. Written, not run yet. */
class RaidForceTest {
    private static RaidForce biters() throws java.io.IOException {
        JsonObject o = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/data/exile_legends/legends/raid_forces/biters.json"))).getAsJsonObject();
        return RaidForce.parse("exile_legends:biters", o);
    }

    @Test
    void bitersComeForTheSmokeFromActThree() throws java.io.IOException {
        RaidForce f = biters();
        assertEquals(List.of("minetorio"), f.requires());
        assertEquals(RaidTarget.POLLUTER, f.target());
        assertFalse(f.draws(1, 2), "no biters before Act 3");
        assertFalse(f.draws(0, 7), "clean air draws the generic band");
        assertTrue(f.draws(f.minPollution(), 3));
        assertEquals(Optional.of("minetorio:small_biter"), f.leader(3));
        assertEquals(Optional.of("minetorio:big_biter"), f.leader(6));
        assertEquals(Optional.of("minetorio:behemoth_biter"), f.leader(9));
    }

    @Test
    void anEscapedBiterLeaderFoundsANest() throws java.io.IOException {
        assertEquals(Optional.of(new RaidForce.Lair("minetorio:biter_spawner", "minecraft:coarse_dirt")), biters().lair());
        JsonObject noCore = JsonParser.parseString("""
                {"leader": [{"entity": "a:b"}], "roles": {"melee": [{"entity": "a:b"}]}, "lair": {"ground": "a:c"}}
                """).getAsJsonObject();
        assertThrows(IllegalArgumentException.class, () -> RaidForce.parse("x", noCore));
    }

    @Test
    void eachKindWaitsForItsAct() throws java.io.IOException {
        RaidForce f = biters();
        Random rng = new Random(3);
        for (int i = 0; i < 50; i++) {
            // Spitters come at Act 4 and burrowers at 5; at Act 3 those slots send small biters instead.
            assertEquals(Optional.of("minetorio:small_biter"), f.raider(RaidDirector.Role.RANGED, 3, rng));
            assertEquals(Optional.of("minetorio:small_biter"), f.raider(RaidDirector.Role.SAPPER, 3, rng));
            assertTrue(f.raider(RaidDirector.Role.RANGED, 4, rng).orElseThrow().contains("spitter"));
            assertEquals(Optional.of("minetorio:burrower"), f.raider(RaidDirector.Role.SAPPER, 5, rng));
            assertFalse(f.raider(RaidDirector.Role.MELEE, 6, rng).orElseThrow().contains("behemoth"));
        }
        assertTrue(f.roles().values().stream().flatMap(List::stream)
                .noneMatch(m -> m.entity().contains("worm") || m.entity().contains("flyer")), "worms and flyers stay home");
    }

    @Test
    void theHighestLineAForceClearsWins() {
        String low = "{\"min_pollution\": 0.1, \"leader\": [{\"entity\": \"a:l\"}], \"roles\": {\"melee\": [{\"entity\": \"a:m\"}]}}";
        String high = low.replace("0.1", "0.6");
        RaidForce a = RaidForce.parse("a:low", JsonParser.parseString(low).getAsJsonObject());
        RaidForce b = RaidForce.parse("a:high", JsonParser.parseString(high).getAsJsonObject());
        assertEquals("a:low", RaidForce.choose(List.of(a, b), 0.3, 0).orElseThrow().id());
        assertEquals("a:high", RaidForce.choose(List.of(a, b), 0.7, 0).orElseThrow().id());
        assertEquals(Optional.empty(), RaidForce.choose(List.of(a, b), 0.05, 0));
        assertThrows(IllegalArgumentException.class, () -> RaidForce.parse("a:b",
                JsonParser.parseString("{\"leader\": [{\"entity\": \"a:l\"}], \"roles\": {\"ranged\": [{\"entity\": \"a:r\"}]}}").getAsJsonObject()));
    }
}
