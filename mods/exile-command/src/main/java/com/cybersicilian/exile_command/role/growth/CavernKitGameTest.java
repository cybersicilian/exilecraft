package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The cavern kit (#2759): a hamlet's chamber cuts rooms into its walls with a ledge over them and a shelf farm, clear of
 * its mouth and lamps; a hub cuts its kit into the hall's walls; a chasm beyond a wall is bridged and nothing else is;
 * the kit is cut for a people who can lead; two peoples differ only by Chipped variants of the same groups; and a farm
 * laid in rock has its soil, crop, cistern and frame, with water at its back sealed off.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CavernKitGameTest {
    private CavernKitGameTest() {
    }

    /** Rock everywhere: no chasm to bridge. */
    private static final CavernSite.Rock SOLID = (x, y, z) -> CavernSite.Cell.SOLID;

    private static int count(List<CavernKitPlan.Bay> bays, CavernKitPlan.Part part) {
        return (int) bays.stream().filter(b -> b.part() == part).count();
    }

    private static boolean has(CavernKitPlan.Bay bay, CavernKitPlan.Role role) {
        return bay.cells().stream().anyMatch(c -> c.role() == role);
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aHamletsChamberCutsRoomsALedgeAndAShelfFarmIntoItsWalls(GameTestHelper h) {
        BoundingBox chamber = new BoundingBox(0, 39, 0, 41, 50, 41);
        BoundingBox mouth = new BoundingBox(-3, 40, 18, 1, 80, 22);
        List<CavernKitPlan.Bay> bays = CavernKitPlan.chamber(chamber, 40, Settlements.Size.HAMLET, List.of(mouth), SOLID);
        h.assertTrue(count(bays, CavernKitPlan.Part.ROOMS) >= 3, "a hamlet cut too few wall rooms: " + bays);
        h.assertTrue(count(bays, CavernKitPlan.Part.FARM) >= 1, "a hamlet cut no shelf farm");
        h.assertTrue(count(bays, CavernKitPlan.Part.BRIDGE) == 0, "a bridge was laid with no chasm to cross");
        for (int i = 0; i < bays.size(); i++) {
            CavernKitPlan.Bay b = bays.get(i);
            h.assertFalse(b.box().intersects(mouth), "a kit part cuts into the mouth: " + b);
            for (int j = i + 1; j < bays.size(); j++) h.assertFalse(b.box().intersects(bays.get(j).box()), "two kit parts overlap");
            int[] w = CavernKitPlan.wall(chamber, b.into());
            int face = b.into().getAxis() == Direction.Axis.X ? b.x() : b.z();
            h.assertTrue(face == w[0], "a part is not on its wall's face: " + b);
            for (CavernKitPlan.Cell c : b.cells()) {
                BlockPos p = b.at(c);
                boolean inside = p.getX() > chamber.minX() && p.getX() < chamber.maxX() && p.getZ() > chamber.minZ() && p.getZ() < chamber.maxZ();
                h.assertFalse(c.d() < 0 && inside, "a room is cut into the open chamber, not the rock: " + p.toShortString());
            }
            h.assertTrue(CavernKitPlan.clearOfLamps(b, chamber), "an edge lamp stands in a door");
        }
        CavernKitPlan.Bay room = bays.stream().filter(b -> b.part() == CavernKitPlan.Part.ROOMS).findFirst().orElseThrow();
        h.assertTrue(room.tiers(), "an 11-high chamber should give its rooms a ledge");
        h.assertTrue(room.cells().stream().anyMatch(c -> c.role() == CavernKitPlan.Role.RAIL && c.y() == CavernKitPlan.LEDGE),
                "the ledge has no rail");
        h.assertTrue(room.cells().stream().filter(c -> c.role() == CavernKitPlan.Role.STEP).count() >= 2 * CavernKitPlan.LEDGE,
                "no stair climbs to the ledge");
        h.assertTrue(room.cells().stream().filter(c -> c.role() == CavernKitPlan.Role.BED_HEAD).count() == 2, "the two rooms are not furnished");
        CavernKitPlan.Bay farm = bays.stream().filter(b -> b.part() == CavernKitPlan.Part.FARM).findFirst().orElseThrow();
        h.assertTrue(has(farm, CavernKitPlan.Role.SOIL) && has(farm, CavernKitPlan.Role.CROP) && has(farm, CavernKitPlan.Role.WATER)
                && has(farm, CavernKitPlan.Role.GLOW), "the shelf farm lacks soil, crop, cistern or its glow");
        List<CavernKitPlan.Bay> low = CavernKitPlan.chamber(new BoundingBox(0, 39, 0, 41, 45, 41), 40, Settlements.Size.HAMLET, List.of(), SOLID);
        h.assertTrue(low.stream().noneMatch(CavernKitPlan.Bay::tiers), "a ledge was cut in a chamber too low for one");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aHubCutsItsKitIntoTheHallsWalls(GameTestHelper h) {
        HubHollow hall = new HubHollow(0, 40, 0, 12345L);
        BoundingBox chamber = new BoundingBox(-20, 39, -20, 20, 52, 20);
        List<CavernKitPlan.Bay> bays = CavernKitPlan.hall(hall, Settlements.Size.HUB, List.of(chamber), SOLID);
        h.assertTrue(count(bays, CavernKitPlan.Part.ROOMS) >= 6, "a hub cut too few wall rooms: " + count(bays, CavernKitPlan.Part.ROOMS));
        h.assertTrue(count(bays, CavernKitPlan.Part.FARM) >= 2, "a hub cut too few shelf farms");
        for (CavernKitPlan.Bay b : bays) {
            h.assertFalse(b.box().intersects(chamber), "a kit part cuts into the buildings' chamber");
            h.assertFalse(hall.open(b.x(), 40, b.z()), "a part's face is not the hall's rock");
            h.assertTrue(hall.open(b.x() - b.into().getStepX(), 40, b.z() - b.into().getStepZ()), "a part's face is not on open floor");
            h.assertTrue(b.porch() && (b.part() != CavernKitPlan.Part.ROOMS || b.tiers()), "a hall room lacks its porch or ledge");
        }
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aChasmBeyondAWallIsBridged(GameTestHelper h) {
        // A cave floor at y 0 running east, cut by a chasm from x 10 to 16 that falls 20.
        CavernSite.Rock chasm = (x, y, z) -> {
            if (y >= 0) return CavernSite.Cell.OPEN;
            return x >= 10 && x <= 16 && y >= -20 ? CavernSite.Cell.OPEN : CavernSite.Cell.SOLID;
        };
        OptionalInt len = CavernKitPlan.span(chasm, 0, 0, Direction.EAST, 0);
        h.assertTrue(len.isPresent() && len.getAsInt() == 18, "the bridge does not reach the far floor: " + len);
        h.assertTrue(CavernKitPlan.span(chasm, 0, 0, Direction.WEST, 0).isEmpty(), "a bridge was planned with no chasm that way");
        CavernSite.Rock wide = (x, y, z) -> y >= 0 || x >= 10 && x <= 40 && y >= -20 ? CavernSite.Cell.OPEN : CavernSite.Cell.SOLID;
        h.assertTrue(CavernKitPlan.span(wide, 0, 0, Direction.EAST, 0).isEmpty(), "a chasm too wide to span was bridged");
        CavernSite.Rock wet = (x, y, z) -> x == 5 && y == 0 ? CavernSite.Cell.WATER : chasm.at(x, y, z);
        h.assertTrue(CavernKitPlan.span(wet, 0, 0, Direction.EAST, 0).isEmpty(), "a bridge was run through water");
        CavernKitPlan.Bay bridge = new CavernKitPlan.Bay(CavernKitPlan.Part.BRIDGE, 0, 0, Direction.EAST, 0, false, false, len.getAsInt());
        for (int x = 1; x <= 18; x++) {
            int bx = x;
            h.assertTrue(bridge.cells().stream().anyMatch(c -> c.role() == CavernKitPlan.Role.PLANKS && bridge.at(c).getX() == bx && c.lat() == 0),
                    "the deck has a gap at x " + x);
        }
        h.assertTrue(has(bridge, CavernKitPlan.Role.ROPE) && has(bridge, CavernKitPlan.Role.LAMP_STOOD), "the bridge has no rope sides or post lamps");
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void theKitIsCutForAPeopleWhoCanLead(GameTestHelper h) {
        int runehands = 0;
        for (long seed = 0; seed < 200; seed++) {
            String lead = DeepPeoples.lead(SiteScore.Score.HEAT, Settlements.Size.HAMLET, seed);
            h.assertFalse(DeepPeoples.KOBOLD.equals(lead), "a kobold led: they are kin to a faction");
            h.assertTrue(lead.equals(DeepPeoples.lead(SiteScore.Score.HEAT, Settlements.Size.HAMLET, seed)), "the same seed drew another lead");
            if (DeepPeoples.RUNEHAND.equals(lead)) runehands++;
        }
        h.assertTrue(runehands > 50, "heat drew too few Runehand leads: " + runehands);
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void twoPeoplesDifferOnlyByChippedVariants(GameTestHelper h) {
        h.assertTrue(CavernKit.all().size() >= 6, "the six kits are not loaded: " + CavernKit.all().keySet());
        CavernKit.Kit runehand = CavernKit.of(DeepPeoples.RUNEHAND), sporeling = CavernKit.of(DeepPeoples.SPORELING);
        h.assertFalse(runehand.trim().block().equals(sporeling.trim().block()), "two peoples' rooms are framed alike");
        h.assertTrue(CavernKit.of(DeepPeoples.KOBOLD) == CavernKit.of(CavernKit.DEFAULT), "a people without a kit does not take the default");
        boolean chipped = ModList.get().isLoaded("chipped");
        for (var e : CavernKit.all().entrySet()) {
            for (CavernKit.Pick p : e.getValue().picks()) {
                h.assertFalse(p.state().isAir(), e.getKey() + ": " + p.block() + " lays nothing");
                if (p.group().isEmpty()) continue;
                h.assertTrue(p.block().getNamespace().equals("chipped"), e.getKey() + ": a grouped pick is not a Chipped variant");
                Block base = BuiltInRegistries.BLOCK.get(p.base().orElseThrow());
                h.assertTrue(base != Blocks.AIR, e.getKey() + ": the group " + p.group().get() + " has no base block");
                if (!chipped) continue;
                TagKey<Block> group = TagKey.create(Registries.BLOCK, p.group().get());
                h.assertTrue(p.state().is(group), e.getKey() + ": " + p.block() + " is not in its group " + p.group().get());
            }
        }
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 40)
    public static void aShelfFarmIsLaidInTheRockAndItsBackSealed(GameTestHelper h) {
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        for (int x = 0; x <= 11; x++) for (int y = 0; y <= 8; y++) for (int z = 1; z <= 9; z++) h.setBlock(x, y, z, Blocks.STONE);
        h.setBlock(6, 3, 2, Blocks.WATER);   // behind the alcove's back
        int floor = o.getY() + 2;
        CavernKitPlan.Bay bay = new CavernKitPlan.Bay(CavernKitPlan.Part.FARM, o.getX() + 6, o.getZ() + 8, Direction.NORTH, floor, false, false, 0);
        CavernKitPiece piece = new CavernKitPiece(bay, DeepPeoples.SPORELING, Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState());
        piece.lay(h.getLevel(), bay.box().inflatedBy(2));
        CavernKit.Kit kit = CavernKit.of(DeepPeoples.SPORELING);
        for (CavernKitPlan.Cell c : bay.cells()) {
            BlockState s = h.getLevel().getBlockState(bay.at(c));
            switch (c.role()) {
                case AIR -> h.assertTrue(s.isAir(), "the alcove is not open at " + bay.at(c).toShortString());
                case TRIM -> h.assertTrue(s.is(kit.trim().state().getBlock()), "the frame is not the Myconi's trim");
                case WATER -> h.assertTrue(s.is(Blocks.WATER), "the cistern holds no water");
                case SOIL, CROP -> h.assertFalse(s.isAir() || s.is(Blocks.STONE), "a terrace is bare at " + bay.at(c).toShortString());
                default -> {
                }
            }
        }
        h.assertTrue(h.getLevel().getBlockState(h.absolutePos(new BlockPos(6, 3, 2))).is(Blocks.STONE), "the water behind the farm was not sealed");
        h.succeed();
    }
}
