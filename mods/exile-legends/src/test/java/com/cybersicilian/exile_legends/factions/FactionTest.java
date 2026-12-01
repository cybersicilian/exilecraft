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
    void anOpenFactionNeedsWants() {
        JsonObject o = JsonParser.parseString("{\"members\": [\"a:b\"]}").getAsJsonObject();
        assertThrows(IllegalArgumentException.class, () -> Faction.parse("x:y", o));
        o.addProperty("locked", true);
        assertTrue(Faction.parse("x:y", o).locked());
    }
}
