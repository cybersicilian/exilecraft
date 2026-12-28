package com.cybersicilian.exile_core.compat.weathering;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.DampExposure.Material;
import com.google.gson.JsonParser;
import java.util.List;
import org.junit.jupiter.api.Test;

class DampPairTest {
    private static final String PAIR = """
            {"owners":["one:wall","two:wall"],"target_self":true,
             "growth_for_face":[{"growth":[{"data":{"block":{"Name":"two:mossy_wall"}}}]}]}
            """;

    @Test void dryingOnlyRestoresUnambiguousShapes() {
        var forward = java.util.Map.of("red", "mossy_wall", "grey", "mossy_wall", "tile", "mossy_tile",
                "third", "mossy_wall", "tile_stairs", "mossy_tile_stairs");
        assertEquals(java.util.Map.of("mossy_tile", "tile", "mossy_tile_stairs", "tile_stairs"),
                DampPair.uniqueReverse(forward));
    }

    @Test void aliasesShareTheSameTarget() {
        var def = JsonParser.parseString(PAIR);
        var pair = DampPair.read("moss/two/wall", def);
        assertEquals(List.of("one:wall", "two:wall"), pair.owners());
        assertEquals("two:mossy_wall", pair.to());
        assertEquals(Material.MASONRY, pair.material());
        assertEquals(Material.IRON, DampPair.read("rust/plate", def).material());
        assertEquals(Material.THATCH, DampPair.read("age/roof", def).material());
    }

    @Test void skipCrackingSpreadingAndAmbiguousOutcomes() {
        var def = JsonParser.parseString(PAIR).getAsJsonObject();
        assertNull(DampPair.read("crack/brick", def));
        def.addProperty("target_self", false);
        assertNull(DampPair.read("moss/brick", def));
        def.addProperty("target_self", true);
        var faces = def.getAsJsonArray("growth_for_face");
        faces.add(faces.get(0));
        assertNull(DampPair.read("moss/brick", def));
    }
}
