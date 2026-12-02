package com.cybersicilian.exile_wilderness.city;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.city.CityPlan.Building;
import com.cybersicilian.exile_wilderness.city.CityPlan.Fit;
import com.cybersicilian.exile_wilderness.city.CityPlan.Room;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The three capitals as data plans them (docs/capitals.md), on flat ground, for two seeds. */
class CityPlannerTest {
    static final Path DATA = Path.of("src/main/resources/data/exile_wilderness/exile");
    static final long[] SEEDS = {2027L, 4049L};
    static final List<String> LIGHTS = List.of("lamp", "candle", "brazier", "lantern", "hearth", "fire", "chandelier");
    static List<CityPlan> plans;

    @BeforeAll
    static void plan() throws IOException {
        plans = new java.util.ArrayList<>();
        for (long seed : SEEDS) {
            plans.addAll(CityDump.planAll(DATA.resolve("capitals"), seed));
        }
    }

    @Test
    void everyCapitalIsACity() {
        assertEquals(3 * SEEDS.length, plans.size());
        for (CityPlan p : plans) {
            String id = p.style().id();
            assertTrue(p.buildings().size() >= 40, id + " has only " + p.buildings().size() + " buildings");
            assertTrue(p.roomCount() >= 60, id + " has only " + p.roomCount() + " rooms");
            assertEquals(p.style().seat(), p.buildings().get(0).kind().id(), id + ": the seat comes first");
            assertTrue(p.gates().size() >= 4, id + " has " + p.gates().size() + " gates");
            Map<String, Long> made = p.buildings().stream().collect(Collectors.groupingBy(b -> b.kind().id(), Collectors.counting()));
            for (CityStyle.BuildingKind k : p.style().buildings()) {
                long n = made.getOrDefault(k.id(), 0L);
                assertTrue(n >= k.min(), id + " made " + n + " " + k.id() + ", wants " + k.min());
                assertTrue(k.id().equals(p.style().seat()) || n <= k.max(), id + " made " + n + " " + k.id() + ", allows " + k.max());
            }
        }
    }

    @Test
    void buildingsKeepApartAndOffTheWall() {
        for (CityPlan p : plans) {
            List<Building> bs = p.buildings();
            for (int i = 0; i < bs.size(); i++) {
                Rect r = bs.get(i).rect();
                for (int j = i + 1; j < bs.size(); j++) {
                    assertFalse(r.grow(1).intersects(bs.get(j).rect()),
                            p.style().id() + ": " + bs.get(i).kind().id() + " touches " + bs.get(j).kind().id());
                }
                for (int x = r.x0(); x <= r.x1(); x++) {
                    for (int z = r.z0(); z <= r.z1(); z++) {
                        assertEquals(i, p.grid().owner(x, z), p.style().id() + ": cell " + x + "," + z + " is not its building's");
                        assertTrue(p.style().dist(x, z) <= p.style().innerRadius(), p.style().id() + ": a building past the wall");
                    }
                }
            }
        }
    }

    @Test
    void everyDoorOpensOnAStreet() {
        for (CityPlan p : plans) {
            for (Building b : p.buildings()) {
                assertTrue(b.rect().edge(b.doorX(), b.doorZ()), p.style().id() + ": " + b.kind().id() + "'s door is not in its wall");
                byte out = p.grid().get(b.doorX() + b.front().dx, b.doorZ() + b.front().dz);
                assertTrue(CityGrid.street(out), p.style().id() + ": " + b.kind().id() + "'s door opens on " + out);
            }
        }
    }

    @Test
    void everyRoomIsFurnishedLitAndInside() {
        for (CityPlan p : plans) {
            for (Building b : p.buildings()) {
                for (Room r : b.rooms()) {
                    String where = p.style().id() + "/" + b.kind().id() + "/" + r.template();
                    assertTrue(r.fits().size() >= 3, where + " has " + r.fits().size() + " fittings");
                    assertTrue(r.fits().stream().anyMatch(f -> LIGHTS.stream().anyMatch(f.role()::contains)), where + " is dark");
                    for (Fit f : r.fits()) {
                        assertTrue(r.area().contains(f.x(), f.z()), where + ": " + f.role() + " outside the room");
                        assertTrue(f.y() >= 0 && f.y() < r.airHeight(), where + ": " + f.role() + " at height " + f.y());
                    }
                    assertTrue(!r.doorways().isEmpty() || r.hasLadder(), where + " has no way in, door or ladder");
                }
            }
        }
    }

    @Test
    void everyRoleHasAPaletteEntry() throws IOException {
        for (CityPlan p : plans) {
            String palette = p.style().palette().replace("exile_wilderness:", "");
            Set<String> roles = JsonParser.parseString(Files.readString(DATA.resolve("decor_palettes/" + palette + ".json")))
                    .getAsJsonObject().getAsJsonObject("roles").keySet();
            p.style().rooms().forEach((tid, t) -> t.items().forEach(i ->
                    assertTrue(roles.contains(i.role()), p.style().id() + "/" + tid + ": no palette role " + i.role())));
            assertTrue(roles.contains("lamp_hanging") && roles.contains("lamp_post") && roles.contains("lamp_wall"), palette + " lacks a light");
        }
    }

    @Test
    void theSameSeedPlansTheSameCity() throws IOException {
        Map<String, String> first = new HashMap<>();
        for (CityPlan p : CityDump.planAll(DATA.resolve("capitals"), SEEDS[0])) {
            first.put(p.style().id(), CityDump.json(p).toString());
        }
        for (CityPlan p : CityDump.planAll(DATA.resolve("capitals"), SEEDS[0])) {
            assertEquals(first.get(p.style().id()), CityDump.json(p).toString(), p.style().id() + " planned differently");
        }
    }
}
