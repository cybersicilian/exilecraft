package com.cybersicilian.exile_wilderness.city;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.city.CityPlan.Building;
import com.cybersicilian.exile_wilderness.city.CityPlan.Fit;
import com.cybersicilian.exile_wilderness.city.CityPlan.Room;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The four capitals as data plans them (docs/capitals.md), on flat ground, for two seeds; and a terraced layout. */
class CityPlannerTest {
    static final Path DATA = Path.of("src/main/resources/data/exile_wilderness/exile");
    static final long[] SEEDS = {2027L, 4049L};
    static final List<String> LIGHTS = List.of("lamp", "candle", "brazier", "lantern", "hearth", "fire", "chandelier");
    /** Terraces climbing to the seat (#2264), as Grand Aester and Olsyippius will have them. */
    static final String TERRACES = "{\"kind\": \"terraces\", \"avenue\": 5, \"lane\": 3, \"rings\": [0.62, 0.34], \"spokes\": 8, "
            + "\"plaza\": 7, \"step\": 6}";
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
        Set<String> capitals = Set.of("adherent", "hollowed", "settler", "starwatch");
        assertEquals(capitals.size() * SEEDS.length, plans.size());
        for (int start = 0; start < plans.size(); start += capitals.size()) {
            assertEquals(capitals, plans.subList(start, start + capitals.size()).stream()
                    .map(p -> p.style().id()).collect(Collectors.toSet()));
        }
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

    /** A designed seat (#3415): Grand Aester's Basilica keeps exactly its template's plot and plans no rooms. */
    @Test
    void aTemplatedSeatReservesItsTemplatesPlot() {
        for (CityPlan p : plans) {
            Building seat = p.buildings().get(0);
            if (!p.style().id().equals("adherent")) {
                assertFalse(seat.kind().templated(), p.style().id() + "'s seat is a template");
                continue;
            }
            assertTrue(seat.kind().templated(), "Grand Aester's seat is not the designed Basilica");
            assertEquals("exile_wilderness:grand_aester/basilica", seat.kind().template());
            assertEquals(84, seat.rect().w(), "the Basilica's plot is not its template's width");
            assertEquals(106, seat.rect().d(), "the Basilica's plot is not its template's depth");
            assertEquals(Side.SOUTH, seat.front(), "the seat does not face south");
            assertTrue(seat.rooms().isEmpty(), "a template has planned rooms");
            assertEquals(99, seat.topY(), "the Basilica's box is not its template's height");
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

    @Test
    void aTerracedCityClimbsByStairs() {
        JsonObject layout = JsonParser.parseString(TERRACES).getAsJsonObject();
        for (String id : List.of("starwatch", "hollowed")) { // a round wall and a square one
            for (long seed : SEEDS) {
                CityPlan p = CityDump.plan(DATA.resolve("capitals/" + id + ".json"), seed, layout);
                CityGrid g = p.grid();
                int step = p.style().layout().step();
                int top = p.style().layout().rise();
                assertTrue(p.buildings().size() >= 20, id + " terraced has only " + p.buildings().size() + " buildings");
                assertEquals(top, p.buildings().get(0).floorY(), id + ": the seat stands on the top terrace");
                boolean[] reached = walk(g);
                for (Building b : p.buildings()) {
                    String where = id + "/" + b.kind().id();
                    Rect r = b.rect();
                    for (int x = r.x0(); x <= r.x1(); x++) {
                        for (int z = r.z0(); z <= r.z1(); z++) {
                            assertEquals(b.floorY(), g.height(x, z), where + " straddles two terraces");
                        }
                    }
                    int ox = b.doorX() + b.front().dx;
                    int oz = b.doorZ() + b.front().dz;
                    assertTrue(CityGrid.street(g.get(ox, oz)), where + "'s door opens on " + g.get(ox, oz));
                    assertEquals(b.floorY(), g.height(ox, oz), where + "'s door is not level with its street");
                    assertTrue(reached[cell(g, ox, oz)], where + "'s street is not reached by stairs from a gate");
                }
                for (int h = 0; h <= top; h += step) {
                    boolean any = false;
                    for (int x = -g.r; x <= g.r && !any; x++) {
                        for (int z = -g.r; z <= g.r && !any; z++) {
                            any = reached[cell(g, x, z)] && g.height(x, z) == h;
                        }
                    }
                    assertTrue(any, id + ": no stair reaches the terrace at " + h);
                }
            }
        }
        // Terraces too small for the seat and its plaza do not plan: the Crown Hall is too broad for this top terrace.
        assertThrows(IllegalArgumentException.class, () -> CityDump.plan(DATA.resolve("capitals/settler.json"), SEEDS[0], layout));
    }

    /** The street cells a walker reaches from the gates, never climbing or dropping more than a block a step. */
    static boolean[] walk(CityGrid g) {
        boolean[] seen = new boolean[(2 * g.r + 1) * (2 * g.r + 1)];
        ArrayDeque<int[]> todo = new ArrayDeque<>();
        for (int x = -g.r; x <= g.r; x++) {
            for (int z = -g.r; z <= g.r; z++) {
                if (g.get(x, z) == CityGrid.GATE) {
                    seen[cell(g, x, z)] = true;
                    todo.add(new int[] {x, z});
                }
            }
        }
        while (!todo.isEmpty()) {
            int[] c = todo.poll();
            for (Side sd : Side.values()) {
                int nx = c[0] + sd.dx;
                int nz = c[1] + sd.dz;
                if (g.in(nx, nz) && !seen[cell(g, nx, nz)] && CityGrid.street(g.get(nx, nz))
                        && Math.abs(g.height(nx, nz) - g.height(c[0], c[1])) <= 1) {
                    seen[cell(g, nx, nz)] = true;
                    todo.add(new int[] {nx, nz});
                }
            }
        }
        return seen;
    }

    static int cell(CityGrid g, int x, int z) {
        return (z + g.r) * (2 * g.r + 1) + (x + g.r);
    }
}
