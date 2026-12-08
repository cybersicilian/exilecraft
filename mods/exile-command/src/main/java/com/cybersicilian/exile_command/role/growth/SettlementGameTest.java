package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.growth.VillageGrowth;
import com.cybersicilian.exile_command.ExileCommand;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Settlements laid out at generation (#131): a hub stands its hall first with every first building round it and none
 * overlapping; a hamlet's and a hub's houses line the street from the hall's door, fronts to it (#2804); a steading is
 * one homestead with beds; nothing is laid out on water. The blueprints and layout are the
 * test's own and the ground is a function, so it needs neither the converted data nor a generated world.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class SettlementGameTest {
    private SettlementGameTest() {
    }

    static Blueprint bp(String id, int w, int d, int beds, String trade) {
        String json = "{\"trades\":[\"" + trade + "\"],\"variants\":[{\"variant\":\"a\",\"orientation\":0,\"stages\":[{\"stage\":0,"
                + "\"structure\":\"exile_command:test/" + id + "\",\"size\":[" + w + ",6," + d + "],\"beds\":" + beds + ",\"ground\":-1}]}]}";
        return Blueprint.parse(ExileCommand.id("test/" + id), JsonParser.parseString(json).getAsJsonObject());
    }

    static final Map<String, Blueprint> BLUEPRINTS = Map.of(
            "exile_command:test/hall", bp("hall", 15, 11, 2, "builder"),
            "exile_command:test/farm", bp("farm", 9, 9, 2, "farmer"),
            "exile_command:test/well", bp("well", 3, 3, 0, "none"),
            "exile_command:test/lumber", bp("lumber", 7, 9, 1, "woodcutter"),
            "exile_command:test/forge", bp("forge", 7, 7, 1, "smith"));
    static final Function<String, Optional<Blueprint>> LOOKUP = id -> Optional.ofNullable(BLUEPRINTS.get(id));

    static Blueprints.Layout layout() {
        List<VillageGrowth.Slot> slots = List.of(
                new VillageGrowth.Slot("exile_command:test/hall", VillageGrowth.Tier.CENTRE, 0),
                new VillageGrowth.Slot("exile_command:test/well", VillageGrowth.Tier.START, 0),
                new VillageGrowth.Slot("exile_command:test/farm", VillageGrowth.Tier.START, 0),
                new VillageGrowth.Slot("exile_command:test/lumber", VillageGrowth.Tier.START, 0),
                new VillageGrowth.Slot("exile_command:test/forge", VillageGrowth.Tier.CORE, 0));
        return new Blueprints.Layout(ExileCommand.id("test/layout"), 1, Set.of("settler"), Set.of(),
                new VillageGrowth.Layout(slots, Set.of(), 1));
    }

    static TownPlan.Ground flat(int y, boolean wet) {
        return new TownPlan.Ground() {
            @Override
            public int surface(int x, int z) {
                return y;
            }

            @Override
            public boolean wet(int x, int z) {
                return wet;
            }
        };
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aHubStandsItsHallFirstAndEveryFirstBuildingClearOfTheOthers(GameTestHelper h) {
        List<TownPlan.Lot> lots = TownPlan.plan(layout(), Settlements.Size.HUB, 400, -200, 1, 42L, LOOKUP, flat(70, false));
        if (lots.size() != 5) {
            h.fail("a hub on open ground should start with its hall, three first buildings and one core one; got " + lots.size());
            return;
        }
        if (!lots.get(0).blueprint().equals(ExileCommand.id("test/hall"))) h.fail("the hall comes first, got " + lots.get(0).blueprint());
        for (int i = 0; i < lots.size(); i++) {
            if (lots.get(i).origin().getY() != 70 - 1) h.fail("a building stands one below the open block (its floor replaces the topsoil)");
            for (int j = i + 1; j < lots.size(); j++) {
                if (lots.get(i).rect().overlaps(lots.get(j).rect(), Sites.MARGIN)) {
                    h.fail(lots.get(i).blueprint() + " overlaps " + lots.get(j).blueprint());
                    return;
                }
            }
            if (lots.get(i).middle().distManhattan(lots.get(0).middle()) > 2 * TownPlan.REACH + 30) h.fail("a first building strays from the hall");
        }
        h.succeed();
    }

    /**
     * #2804: a hamlet's and a hub's houses stand beside the street from the hall's door, off it, fronts to it: the cell
     * {@link Sites#GAP} past each front's middle is a road cell. The street starts at the hall's door and is drawn as
     * the founded road will be.
     */
    @GameTest(template = "field", timeoutTicks = 20)
    public static void aHamletsHousesLineItsStreetFacingIt(GameTestHelper h) {
        for (Settlements.Size size : List.of(Settlements.Size.HAMLET, Settlements.Size.HUB)) {
            for (long seed = 0; seed < 16; seed++) {
                TownPlan.Plan plan = TownPlan.layout(layout(), size, 0, 0, 1, seed, LOOKUP, flat(64, false));
                String at = size + " seed " + seed + ": ";
                if (plan.lots().size() < 2 || plan.street().size() < 2) {
                    h.fail(at + "a settlement with a hall and houses lays a street, got " + plan.lots().size() + " lots, " + plan.street().size() + " points");
                    return;
                }
                Cells road = new Districts().road(plan.street(), Districts.NARROW, (x, z) -> true, 0, 0).orElseThrow().cells;
                TownPlan.Lot hall = plan.lots().get(0);
                if (!road.contains(door(hall)[0], door(hall)[1])) {
                    h.fail(at + "the street should start at the hall's door");
                    return;
                }
                for (TownPlan.Lot lot : plan.lots()) {
                    if (Sites.onRoad(lot.rect(), List.of(road))) {
                        h.fail(at + lot.blueprint() + " stands on the street");
                        return;
                    }
                    int[] d = door(lot);
                    if (!road.contains(d[0], d[1])) {
                        h.fail(at + lot.blueprint() + " does not face the street: " + lot.rect() + " " + lot.rotation());
                        return;
                    }
                }
            }
        }
        h.succeed();
    }

    /** The cell {@link Sites#GAP} past the middle of a lot's front: on the road when it faces one. */
    static int[] door(TownPlan.Lot lot) {
        int front = Sites.faces(LOOKUP.apply(lot.blueprint().toString()).orElseThrow().variant(lot.variant()).orElseThrow().orientation(), lot.rotation());
        return Sites.ahead(lot.rect(), front, 1 + Sites.GAP);
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aSteadingIsOneHomesteadWithBeds(GameTestHelper h) {
        for (long seed = 0; seed < 16; seed++) {
            List<TownPlan.Lot> lots = TownPlan.plan(layout(), Settlements.Size.STEADING, 0, 0, 1, seed, LOOKUP, flat(64, false));
            if (lots.size() != 1) {
                h.fail("a steading is one building, got " + lots.size());
                return;
            }
            if (lots.get(0).stage().beds() == 0) {
                h.fail("a steading's homestead has beds; seed " + seed + " drew " + lots.get(0).blueprint());
                return;
            }
        }
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aCavernStairStepsRoundItsPostOneCellAtATime(GameTestHelper h) {
        int[][] ring = CavernPiece.RING;
        for (int i = 0; i < ring.length; i++) {
            int[] a = ring[i], b = ring[(i + 1) % ring.length];
            if (Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) != 1) h.fail("stair cells " + i + " and the next are not side by side");
            if (a[0] == 0 && a[1] == 0) h.fail("a step stands on the post");
        }
        int[] first = ring[CavernPiece.START];
        h.assertTrue(first[0] == 1 && first[1] == 0, "the first step opens east, onto the chamber");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void nothingIsLaidOutOnWater(GameTestHelper h) {
        h.assertTrue(TownPlan.plan(layout(), Settlements.Size.HAMLET, 0, 0, 1, 7L, LOOKUP, flat(62, true)).isEmpty(),
                "a hamlet was laid out on water");
        h.succeed();
    }
}
