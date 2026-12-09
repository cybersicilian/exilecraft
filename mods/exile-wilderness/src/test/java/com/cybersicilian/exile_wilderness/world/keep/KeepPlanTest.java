package com.cybersicilian.exile_wilderness.world.keep;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.world.noise.HollowShape;
import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Rect;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The keep and the Core's terrain agree: the plinth it stands on and the Pit through it are where the plan says. */
class KeepPlanTest {
    private static final Path CORE = Path.of("src/main/resources/data/exile_wilderness/worldgen/noise_settings/core.json");

    /** The Core's hollow as its data writes it (the fields Hollow's codec reads, all given in core.json). */
    private static HollowShape.Shape shape() throws IOException {
        JsonObject d = JsonParser.parseString(Files.readString(CORE)).getAsJsonObject()
                .getAsJsonObject("noise_router").getAsJsonObject("final_density");
        assertEquals("exile_wilderness:hollow", d.get("type").getAsString());
        JsonObject p = d.getAsJsonObject("plinth");
        List<Rect> wells = new ArrayList<>();
        for (var w : p.getAsJsonArray("wells")) {
            wells.add(rect(w.getAsJsonObject()));
        }
        HollowShape.Plinth plinth = new HollowShape.Plinth(rect(p.getAsJsonObject("area")), p.get("top").getAsInt(),
                p.get("talus").getAsDouble(), p.get("edge").getAsDouble(), wells);
        return new HollowShape.Shape(d.get("x").getAsInt(), d.get("z").getAsInt(), d.get("radius").getAsDouble(),
                d.get("centre_y").getAsInt(), d.get("height").getAsDouble(), d.get("floor").getAsInt(),
                d.get("squareness").getAsDouble(), d.get("edge").getAsDouble(), Optional.of(plinth));
    }

    private static Rect rect(JsonObject o) {
        return new Rect(o.get("min_x").getAsInt(), o.get("max_x").getAsInt(), o.get("min_z").getAsInt(), o.get("max_z").getAsInt());
    }

    @Test
    void theTerrainsPlinthIsTheKeepsPlinth() throws IOException {
        HollowShape.Plinth plinth = shape().plinth().orElseThrow();
        assertEquals(KeepPlan.PLINTH, plinth.area());
        assertEquals(KeepPlan.FLOOR, plinth.top());
        assertEquals(1, plinth.wells().size());
        assertEquals(KeepPlan.PIT, plinth.wells().get(0));
    }

    @Test
    void theKeepStandsOnRockAndThePitIsOpen() throws IOException {
        HollowShape.Shape s = shape();
        double terrain = 0.3; // solid rock, as the Core's noise mostly is
        assertTrue(s.apply(0, KeepPlan.FLOOR, 30, terrain) > 0, "the Bailey's floor is rock");
        assertTrue(s.apply(0, 0, 30, terrain) < 0, "the Bailey is open above it");
        assertTrue(s.apply(0, KeepPlan.FLOOR, -30, terrain) < 0, "the Pit is open at the floor");
        assertTrue(s.apply(0, KeepPlan.LAVA_TOP, -30, terrain) < 0, "and down to the lava");
        assertTrue(s.apply(0, KeepPlan.BED - 1, -30, terrain) > 0, "under the lava's bed is rock");
        assertTrue(s.apply(0, KeepPlan.FLOOR, KeepPlan.CAUSEWAY_SOUTH - 20, terrain) < 0, "the Causeway crosses open lava");
        assertTrue(s.apply(0, KeepPlan.DONJON_TOP, -100, terrain) < 0, "the donjon's battlements are under the roof");
        assertEquals(terrain, s.apply(400, 0, 0, terrain), "far from the Hearth the Core is as it was");
    }

    @Test
    void theSpanAlternatesBaysAndPiersAcrossThePit() {
        assertEquals(KeepPlan.PIT.maxZ(), KeepPlan.baySouth(0));
        assertEquals(KeepPlan.PIT.minZ(), KeepPlan.bayNorth(KeepPlan.BAYS - 1));
        for (int z = KeepPlan.PIT.minZ(); z <= KeepPlan.PIT.maxZ(); z++) {
            boolean bay = KeepPlan.bayAt(z) >= 0;
            boolean pier = KeepPlan.pierAt(z) >= 0;
            assertTrue(bay ^ pier, "every row of the Span is a bay's or a pier's, never both: z " + z);
        }
    }
}
