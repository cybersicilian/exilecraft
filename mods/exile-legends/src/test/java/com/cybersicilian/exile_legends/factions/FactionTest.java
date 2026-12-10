package com.cybersicilian.exile_legends.factions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The shipped faction files parse, and Ian's calls hold: three open sides, the Hush, Gleaning and Cinder Host locked. */
class FactionTest {
    private static final Path DIR = Path.of("src/main/resources/data/exile_legends/legends/factions");

    private static Map<String, Faction> shipped() throws IOException {
        Map<String, Faction> out = new HashMap<>();
        try (Stream<Path> files = Files.list(DIR)) {
            for (Path p : files.toList()) {
                String name = p.getFileName().toString().replace(".json", "");
                out.put(name, Faction.parse("exile_legends:" + name, JsonParser.parseString(Files.readString(p)).getAsJsonObject()));
            }
        }
        return out;
    }

    @Test
    void theShippedFactionsParseWithIansCalls() throws IOException {
        Map<String, Faction> f = shipped();
        for (String locked : new String[] {"hush", "gleaning", "cinder_host"}) assertTrue(f.get(locked).locked(), locked);
        for (String open : new String[] {"deep_ones", "umvuthana", "kobolds"}) {
            assertFalse(f.get(open).locked(), open);
            assertFalse(f.get(open).wants().isEmpty(), open);
        }
        assertEquals(0, f.get("deep_ones").start());
        assertTrue(f.get("umvuthana").start() < -25, "the Umvuthana start hostile");
        assertEquals("mowziesmobs:umvuthi", f.get("umvuthana").liftedBy());
        assertTrue(f.get("hollowed").invasions().contains("exile_legends:hollowed_muster"));
        assertTrue(f.get("kobolds").forces().contains("exile_legends:kobolds"), "a friendly town is spared the kobold bands");
        assertTrue(f.get("deep_ones").invasions().contains("exile_legends:drowned_muster"), "a friendly town is spared the Drowned Muster");
    }

    @Test
    void noEntityBelongsToTwoFactions() throws IOException {
        Map<String, String> seen = new HashMap<>();
        for (Faction f : shipped().values()) {
            for (String m : f.members()) {
                String other = seen.put(m, f.id());
                assertTrue(other == null, m + " is in " + other + " and " + f.id());
            }
        }
    }

    @Test
    void theEnvoysAreMembersLivingAsTheirTownsfolkFiles() throws IOException {
        Map<String, Faction> f = shipped();
        assertEquals("alexscaves:deep_one", f.get("deep_ones").envoy().orElseThrow().entity());
        Faction.Envoy crane = f.get("umvuthana").envoy().orElseThrow();
        assertEquals("mowziesmobs:umvuthana_crane", crane.entity());
        assertEquals("medic", crane.role(), "the crane is the town's second medic");
        Faction.Envoy delver = f.get("kobolds").envoy().orElseThrow();
        assertEquals("mobs_of_mythology:kobold", delver.entity());
        assertTrue(delver.delves(), "the kobold envoy digs the town's node (#1283)");
        for (Faction x : f.values()) {
            if (x.envoy().isEmpty()) continue;
            Faction.Envoy e = x.envoy().get();
            assertFalse(x.locked(), x.id());
            assertTrue(e.role().isEmpty() || java.util.Set.of("mender", "hauler", "guard", "medic").contains(e.role()), e.role());
            String[] rl = e.resident().split(":");
            Path file = Path.of("src/main/resources/data/" + rl[0] + "/exile/townsfolk/" + rl[1] + ".json");
            assertTrue(Files.exists(file), "no townsfolk file for " + e.resident());
            JsonObject o = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            JsonObject arrival = o.getAsJsonObject("arrival");
            assertEquals("faction", arrival.get("kind").getAsString(), e.resident());
            assertEquals(x.id(), arrival.get("flag").getAsString(), e.resident() + " should wait on its own faction");
            assertEquals(e.delves(), o.getAsJsonArray("wares").isEmpty(),
                    e.resident() + (e.delves() ? " digs, so keeps no shop" : " should sell the faction's goods"));
            o.getAsJsonArray("wares").forEach(w -> assertTrue(w.getAsJsonObject().has("copper"), "priced in coin, not emeralds"));
        }
    }

    @Test
    void anEnvoyIsAnOpenFactionsMember() {
        String base = "{\"members\": [\"a:b\"], \"wants\": [\"a:c\"], \"envoy\": {\"entity\": \"%s\", \"resident\": \"x:e\"}%s}";
        assertEquals("a:b", Faction.parse("x:y", JsonParser.parseString(base.formatted("a:b", "")).getAsJsonObject())
                .envoy().orElseThrow().entity());
        assertThrows(IllegalArgumentException.class, () -> Faction.parse("x:y",
                JsonParser.parseString(base.formatted("a:z", "")).getAsJsonObject()));
        assertThrows(IllegalArgumentException.class, () -> Faction.parse("x:y",
                JsonParser.parseString(base.formatted("a:b", ", \"locked\": true")).getAsJsonObject()));
        String work = "{\"members\": [\"a:b\"], \"wants\": [\"a:c\"], \"envoy\": {\"entity\": \"a:b\", \"resident\": \"x:e\", \"work\": \"%s\"}}";
        assertTrue(Faction.parse("x:y", JsonParser.parseString(work.formatted("delve")).getAsJsonObject()).envoy().orElseThrow().delves());
        assertThrows(IllegalArgumentException.class, () -> Faction.parse("x:y",
                JsonParser.parseString(work.formatted("juggle")).getAsJsonObject()), "an unknown work is a typo");
    }

    /** #1282: knights for the Deep Ones, raptors for the Umvuthana, none for the kobolds (they dig, not fight). */
    @Test
    void theRecruitsAreTheDocsFighters() throws IOException {
        Map<String, Faction> f = shipped();
        assertEquals(java.util.List.of("alexscaves:deep_one_knight"), f.get("deep_ones").recruits().orElseThrow().entities());
        assertEquals(java.util.List.of("mowziesmobs:umvuthana_raptor"), f.get("umvuthana").recruits().orElseThrow().entities());
        assertTrue(f.get("kobolds").recruits().isEmpty(), "kobolds dig, not fight");
        for (Faction x : f.values()) {
            x.recruits().ifPresent(r -> {
                assertFalse(x.locked(), x.id());
                assertTrue(r.max() >= 1, x.id());
                r.entities().forEach(e -> assertTrue(x.members().contains(e), e + " is not a member of " + x.id()));
            });
        }
    }

    @Test
    void aRecruitIsAnOpenFactionsMember() {
        String base = "{\"members\": [\"a:b\"], \"wants\": [\"a:c\"], \"recruits\": {\"entities\": [\"%s\"]%s}%s}";
        Faction ok = Faction.parse("x:y", JsonParser.parseString(base.formatted("a:b", "", "")).getAsJsonObject());
        assertTrue(ok.recruits().orElseThrow().takes("a:b"));
        assertEquals(Faction.Recruits.MAX, ok.recruits().get().max());
        assertEquals(2, Faction.parse("x:y", JsonParser.parseString(base.formatted("a:b", ", \"max\": 2", ""))
                .getAsJsonObject()).recruits().orElseThrow().max());
        for (String[] bad : new String[][] {{"a:z", "", ""}, {"a:b", ", \"max\": 0", ""}, {"a:b", "", ", \"locked\": true"}}) {
            assertThrows(IllegalArgumentException.class, () -> Faction.parse("x:y",
                    JsonParser.parseString(base.formatted((Object[]) bad)).getAsJsonObject()), String.join(" ", bad));
        }
    }

    /** #3058: the afflictions' three peoples, their quartermasters, and the afflicted as kin of their court or pack. */
    @Test
    void theAfflictionsPeoplesHaveStandingShopsAndKin() throws IOException {
        Map<String, Faction> f = shipped();
        for (String open : new String[] {"hunters", "blood_courts", "moon_packs"}) {
            assertFalse(f.get(open).locked(), open);
            assertTrue(f.get(open).envoy().isPresent(), open + " keeps a quartermaster");
        }
        assertEquals("vampirism:hunter_trainer", f.get("hunters").envoy().orElseThrow().entity());
        assertEquals("vampirism:task_master_vampire", f.get("blood_courts").envoy().orElseThrow().entity());
        assertEquals("werewolves:task_master_werewolf", f.get("moon_packs").envoy().orElseThrow().entity());
        assertEquals(java.util.List.of("vampire"), f.get("blood_courts").kinForms());
        assertEquals(java.util.List.of("werewolf"), f.get("moon_packs").kinForms());
        assertTrue(f.get("hunters").kinForms().isEmpty(), "no affliction makes you a hunter");
        assertTrue(f.get("deep_ones").kinForms().isEmpty(), "kin_forms is optional");
    }

    @Test
    void anOpenFactionNeedsWants() {
        JsonObject o = JsonParser.parseString("{\"members\": [\"a:b\"]}").getAsJsonObject();
        assertThrows(IllegalArgumentException.class, () -> Faction.parse("x:y", o));
        o.addProperty("locked", true);
        assertTrue(Faction.parse("x:y", o).locked());
    }
}
