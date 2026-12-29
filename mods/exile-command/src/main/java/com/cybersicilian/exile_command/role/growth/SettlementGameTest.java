package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.growth.VillageGrowth;
import com.cybersicilian.exile_command.ExileCommand;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Settlements laid out at generation (#131): a hub stands its hall first with every first building round it and none
 * overlapping; a hamlet's and a hub's houses line the street from the hall's door, fronts to it (#2804), a hub's
 * later ones a cross street, and the street is worn to a path (#2808), bends round a rise and wears a cavern's floor
 * smooth (#2816); a steading is
 * one homestead with beds; nothing is laid out on water. The blueprints and layout are the
 * test's own and the ground is a function, so it needs neither the converted data nor a generated world.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class SettlementGameTest {
    private SettlementGameTest() {
    }

    static Blueprint bp(String id, int w, int d, int beds, String trade) {
        return bp(id, w, 6, d, beds, trade);
    }

    /** A test plan {@code w} by {@code d} and {@code high} blocks tall, one block of it under the ground. */
    static Blueprint bp(String id, int w, int high, int d, int beds, String trade) {
        String json = "{\"trades\":[\"" + trade + "\"],\"variants\":[{\"variant\":\"a\",\"orientation\":0,\"stages\":[{\"stage\":0,"
                + "\"structure\":\"exile_command:test/" + id + "\",\"size\":[" + w + "," + high + "," + d + "],\"beds\":" + beds + ",\"ground\":-1}]}]}";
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
    public static void humbleFurnitureKeepsBothHalvesAndOneHome(GameTestHelper h) {
        var wattle = com.cybersicilian.exile_core.lumber.Shelter.DOOR.get();
        for (var state : Blocks.OAK_DOOR.getStateDefinition().getPossibleStates()) {
            var door = VillageFurnishings.humble(state);
            h.assertTrue(door.is(wattle) && door.getValues().equals(state.getValues()), "changed door state " + state);
        }
        var iron = Blocks.IRON_DOOR.defaultBlockState();
        h.assertTrue(VillageFurnishings.humble(iron) == iron, "replaced an iron door");
        var bed = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("meadow:straw_bed")).orElse(Blocks.RED_BED);
        for (var state : Blocks.RED_BED.getStateDefinition().getPossibleStates()) {
            var placed = VillageFurnishings.humble(state);
            h.assertTrue(placed.is(bed) && placed.getValues().entrySet().containsAll(state.getValues().entrySet()),
                    "changed bed state " + state);
            boolean home = PoiTypes.forState(placed).filter(poi -> poi.is(PoiTypes.HOME)).isPresent();
            h.assertTrue(home == (state.getValue(BedBlock.PART) == BedPart.HEAD), "wrong home count " + placed);
        }
        h.succeed();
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
     * #2847: a cavern town at generation leaves out a building that would cut what its chamber may not (a layer's roof):
     * under a roof too low for its hall nothing is laid, and where the roof comes low on one side no building stands there.
     */
    @GameTest(template = "field", timeoutTicks = 20)
    public static void aCavernTownStaysUnderItsRoof(GameTestHelper h) {
        for (long seed = 0; seed < 8; seed++) {
            String at = "seed " + seed + ": ";
            if (!TownPlan.layout(layout(), Settlements.Size.HAMLET, 0, 0, 1, seed, LOOKUP, CavernSite.ground(64, (x, z) -> 66)).lots().isEmpty()) {
                h.fail(at + "a roof two blocks over the floor leaves no room for a hall");
                return;
            }
            TownPlan.Ground halfLow = CavernSite.ground(64, (x, z) -> x < 0 ? 70 : 200);
            for (TownPlan.Lot lot : TownPlan.layout(layout(), Settlements.Size.HAMLET, 0, 0, 1, seed, LOOKUP, halfLow).lots()) {
                if (lot.rect().x0() < 0) {
                    h.fail(at + lot.blueprint() + " stands where the roof is lower than it: " + lot.rect());
                    return;
                }
            }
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
                Cells road = TownPlan.cells(plan.street());
                List<Cells> roads = plan.streets().stream().map(TownPlan::cells).toList();
                TownPlan.Lot hall = plan.lots().get(0);
                if (!road.contains(door(hall)[0], door(hall)[1])) {
                    h.fail(at + "the street should start at the hall's door");
                    return;
                }
                for (TownPlan.Lot lot : plan.lots()) {
                    if (Sites.onRoad(lot.rect(), roads)) {
                        h.fail(at + lot.blueprint() + " stands on the street");
                        return;
                    }
                    int[] d = door(lot);
                    if (roads.stream().noneMatch(c -> c.contains(d[0], d[1]))) {
                        h.fail(at + lot.blueprint() + " does not face the street: " + lot.rect() + " " + lot.rotation());
                        return;
                    }
                }
            }
        }
        h.succeed();
    }

    /**
     * #2808: a hub with more houses than its street holds opens a cross street past the street's last house and lines it,
     * fronts to it, rather than spiralling them; the street runs on to meet it, and no house stands on either.
     */
    @GameTest(template = "field", timeoutTicks = 20)
    public static void aHubsLaterHousesLineACrossStreet(GameTestHelper h) {
        List<VillageGrowth.Slot> slots = new java.util.ArrayList<>();
        slots.add(new VillageGrowth.Slot("exile_command:test/hall", VillageGrowth.Tier.CENTRE, 0));
        for (int i = 0; i < 14; i++) slots.add(new VillageGrowth.Slot("exile_command:test/farm", VillageGrowth.Tier.START, i));
        Blueprints.Layout many = new Blueprints.Layout(ExileCommand.id("test/many"), 1, Set.of("settler"), Set.of(),
                new VillageGrowth.Layout(slots, Set.of(), 1));
        for (long seed = 0; seed < 8; seed++) {
            TownPlan.Plan plan = TownPlan.layout(many, Settlements.Size.HUB, 0, 0, 1, seed, LOOKUP, flat(64, false));
            String at = "seed " + seed + ": ";
            if (plan.streets().size() != 2) {
                h.fail(at + "a hub whose street is full should open a cross street, got " + plan.streets().size() + " streets");
                return;
            }
            Cells main = TownPlan.cells(plan.streets().get(0)), cross = TownPlan.cells(plan.streets().get(1));
            int[] end = plan.streets().get(0).get(plan.streets().get(0).size() - 1);   // the street bends (#2816): its last point
            if (!cross.contains(end[0], end[1])) h.fail(at + "the street should run on to meet its cross street");
            int onCross = 0;
            for (TownPlan.Lot lot : plan.lots()) {
                if (Sites.onRoad(lot.rect(), List.of(main, cross))) {
                    h.fail(at + lot.blueprint() + " stands on a street");
                    return;
                }
                int[] d = door(lot);
                if (cross.contains(d[0], d[1]) && !main.contains(d[0], d[1])) onCross++;
            }
            if (onCross < 2) {
                h.fail(at + "the hub's later houses should line its cross street, " + onCross + " do");
                return;
            }
        }
        h.succeed();
    }

    /**
     * #2808: a generated street is worn into the ground as a dirt path before anyone paves it: grass under it turns to
     * a path and the plant on it is trodden away; sand under it stays sand, and grass beside it stays grass.
     */
    @GameTest(template = "field", timeoutTicks = 20, skyAccess = true)
    public static void aGeneratedStreetIsWornToAPath(GameTestHelper h) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 10; z++) {
                h.setBlock(x, 1, z, Blocks.GRASS_BLOCK);
                for (int y = 2; y <= 8; y++) h.setBlock(x, y, z, Blocks.AIR);
            }
        }
        h.setBlock(2, 2, 4, Blocks.SHORT_GRASS);
        h.setBlock(2, 1, 6, Blocks.SAND);
        BlockPos a = h.absolutePos(new BlockPos(2, 1, 1)), b = h.absolutePos(new BlockPos(2, 1, 9));
        StreetPiece piece = new StreetPiece(List.of(List.of(new int[] {a.getX(), a.getZ()}, new int[] {b.getX(), b.getZ()})), a.getY());
        piece.lay(h.getLevel(), piece.getBoundingBox(), Heightmap.Types.MOTION_BLOCKING_NO_LEAVES);
        h.assertBlockPresent(Blocks.DIRT_PATH, new BlockPos(2, 1, 4));
        h.assertBlockPresent(Blocks.AIR, new BlockPos(2, 2, 4));
        h.assertBlockPresent(Blocks.DIRT_PATH, new BlockPos(1, 1, 5));
        h.assertBlockPresent(Blocks.DIRT_PATH, new BlockPos(3, 1, 5));
        h.assertBlockPresent(Blocks.SAND, new BlockPos(2, 1, 6));
        h.assertBlockPresent(Blocks.GRASS_BLOCK, new BlockPos(0, 1, 5));
        h.assertBlockPresent(Blocks.GRASS_BLOCK, new BlockPos(4, 1, 5));
        h.succeed();
    }

    /**
     * #2816: a cavern town's street wears into its chamber's floor: the cobbled deepslate under it goes to polished
     * deepslate where the floor is open over it, stays where rock still stands on it, and the floor beside it is left.
     */
    @GameTest(template = "field", timeoutTicks = 20)
    public static void aCavernStreetWearsItsFloorSmooth(GameTestHelper h) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 10; z++) {
                h.setBlock(x, 1, z, Blocks.COBBLED_DEEPSLATE);
                for (int y = 2; y <= 8; y++) h.setBlock(x, y, z, Blocks.AIR);
            }
        }
        h.setBlock(2, 2, 7, Blocks.DEEPSLATE);   // a wall the street runs under: no feet there
        BlockPos a = h.absolutePos(new BlockPos(2, 1, 1)), b = h.absolutePos(new BlockPos(2, 1, 9));
        StreetPiece piece = new StreetPiece(List.of(List.of(new int[] {a.getX(), a.getZ()}, new int[] {b.getX(), b.getZ()})), a.getY() + 1, true);
        piece.layFloor(h.getLevel(), piece.getBoundingBox());
        h.assertBlockPresent(Blocks.POLISHED_DEEPSLATE, new BlockPos(2, 1, 4));
        h.assertBlockPresent(Blocks.POLISHED_DEEPSLATE, new BlockPos(1, 1, 5));
        h.assertBlockPresent(Blocks.COBBLED_DEEPSLATE, new BlockPos(2, 1, 7));
        h.assertBlockPresent(Blocks.COBBLED_DEEPSLATE, new BlockPos(0, 1, 5));
        h.succeed();
    }

    /**
     * #2816: a street bends round a rise rather than climbing it, and on flat ground it wanders only a little: each knot
     * swings at most {@link StreetLine#SWING} from the last and never past {@link StreetLine#MEANDER}.
     */
    @GameTest(template = "field", timeoutTicks = 20)
    public static void aStreetBendsRoundARise(GameTestHelper h) {
        TownPlan.Ground ridge = new TownPlan.Ground() {
            @Override
            public int surface(int x, int z) {
                return Math.abs(x) <= 1 && z >= 12 ? 70 : 64;
            }

            @Override
            public boolean wet(int x, int z) {
                return false;
            }
        };
        StreetLine line = StreetLine.plan(new int[] {0, 0}, 2, 48, ridge, 1L);
        for (int n = 16; n <= 48; n++) {
            int[] p = line.point(n);
            if (ridge.surface(p[0], p[1]) != 64) {
                h.fail("the street climbs the rise at " + n + " along: " + p[0] + ", " + p[1]);
                return;
            }
        }
        for (long seed = 0; seed < 16; seed++) {
            StreetLine flat = StreetLine.plan(new int[] {0, 0}, 1, 80, flat(64, false), seed);
            for (int k = 1; k < flat.swing.length; k++) {
                if (Math.abs(flat.swing[k]) > StreetLine.MEANDER || Math.abs(flat.swing[k] - flat.swing[k - 1]) > StreetLine.SWING) {
                    h.fail("seed " + seed + ": the street strays too far or swings too hard at knot " + k);
                    return;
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
