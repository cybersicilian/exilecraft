package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.OptionalInt;
import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.house.Leases;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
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
 * laid in rock has its soil, crop, cistern and frame, with water at its back sealed off. Its wall rooms are town
 * buildings (#2784): each floor room's bed is a settler's home and each ledge room's a bunk, a cut room is a room with a
 * door the bunkhouse can let, and a growing hub finds its next room bay on a free face of its hall, dressed for its lead
 * and laid cut first, bed head last. A seeded share of a hub's rooms is generated derelict (#2790): no one's home at
 * founding, laid bedless with rubble in the doorway, and the first room its growth reopens. A planned room's dressing is
 * the town's claim, so its wants, and its digging waits until the stores hold it; a reopened room asks only for what it
 * lost (#2791).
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

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aKitsFloorRoomsAreHomesAndItsLedgeRoomsBunks(GameTestHelper h) {
        BoundingBox chamber = new BoundingBox(0, 39, 0, 41, 50, 41);
        List<CavernKitPlan.Bay> bays = CavernKitPlan.chamber(chamber, 40, Settlements.Size.HAMLET, List.of(), SOLID);
        List<CavernKitPiece.Cut> kit = new ArrayList<>();
        for (CavernKitPlan.Bay b : bays) kit.add(new CavernKitPiece.Cut(b, DeepPeoples.RUNEHAND, Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState()));
        int rooms = count(bays, CavernKitPlan.Part.ROOMS);
        h.assertTrue(CavernRooms.homes(kit).size() == rooms, "not one settler's home per room bay: " + CavernRooms.homes(kit).size() + " of " + rooms);
        for (CavernKitPlan.Bay b : bays) {
            if (b.part() != CavernKitPlan.Part.ROOMS) continue;
            h.assertTrue(b.beds().size() == 2 && b.beds().stream().anyMatch(c -> c.y() == CavernKitPlan.LEDGE), "a tiered bay lacks its ledge bunk");
            h.assertTrue(b.cells().stream().filter(c -> c.role() == CavernKitPlan.Role.DOOR_LOW).count() == 2, "a room hangs no door");
        }
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 40)
    public static void aCutRoomIsARoomWithABedToLet(GameTestHelper h) {
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        for (int x = 2; x <= 10; x++) for (int y = 0; y <= 6; y++) for (int z = 1; z <= 8; z++) h.setBlock(x, y, z, Blocks.STONE);
        CavernKitPlan.Bay bay = new CavernKitPlan.Bay(CavernKitPlan.Part.ROOMS, o.getX() + 6, o.getZ() + 8, Direction.NORTH, o.getY() + 2, false, false, 0);
        CavernKitPiece piece = new CavernKitPiece(bay, DeepPeoples.GRAVEN, Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState());
        piece.lay(h.getLevel(), bay.box().inflatedBy(2));
        BlockPos in = bay.at(0, -3, 0);
        HouseScan.House house = HouseScan.scan(new LevelBlockGrid(h.getLevel()), new Pos(in.getX(), in.getY(), in.getZ()), RoomScan.DEFAULT_MAX_VOLUME);
        h.assertTrue(house.valid(), "the cut room is not a room: its door does not close it off");
        h.assertTrue(house.rooms().get(0).furniture().stream().anyMatch(f -> f.spec().category().equals("bed")), "the cut room has no bed to let");
        h.assertTrue(h.getLevel().getBlockState(bay.at(0, 0, 0)).is(net.minecraft.tags.BlockTags.DOORS), "no door hangs in the doorway");
        h.assertFalse(CavernRooms.derelict(h.getLevel(), piece.cut()), "a fresh room reads as derelict");
        h.getLevel().setBlock(bay.at(bay.beds().get(0)), Blocks.AIR.defaultBlockState(), 3);
        h.assertTrue(CavernRooms.derelict(h.getLevel(), piece.cut()), "a room with its bed gone is not derelict");
        h.succeed();
    }

    /** #2789: a room growth dug is the town's once finished, let as a generated one is; a room that isn't the town's is not. */
    @GameTest(template = "field", timeoutTicks = 40)
    public static void aDugRoomsBedIsTheTownsToLet(GameTestHelper h) {
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        for (int x = 2; x <= 10; x++) for (int y = 0; y <= 6; y++) for (int z = 1; z <= 8; z++) h.setBlock(x, y, z, Blocks.STONE);
        CavernKitPlan.Bay bay = new CavernKitPlan.Bay(CavernKitPlan.Part.ROOMS, o.getX() + 6, o.getZ() + 8, Direction.NORTH, o.getY() + 2, false, false, 0);
        CavernKitPiece piece = new CavernKitPiece(bay, DeepPeoples.GRAVEN, Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState());
        piece.lay(h.getLevel(), bay.box().inflatedBy(2));
        BlockPos in = bay.at(0, -3, 0), bed = bay.at(bay.beds().get(0));
        HouseScan.House house = HouseScan.scan(new LevelBlockGrid(h.getLevel()), new Pos(in.getX(), in.getY(), in.getZ()), RoomScan.DEFAULT_MAX_VOLUME);
        h.assertTrue(house.valid(), "the dug room is not a room");
        h.assertFalse(Leases.townsOwn(h.getLevel(), bed, house), "a room no town laid reads as the town's: a player's room would be let");
        CavernRooms.townsBeds(h.getLevel(), piece.cut());
        ServerPlayer delver = MockPlayers.join(h, "delver");
        try {
            h.assertTrue(Leases.townsOwn(h.getLevel(), bed, house), "a finished dug room's bed is not the town's");
            h.assertTrue(Leases.someoneElses(delver, h.getLevel(), bed, house), "a player could make a home of a dug room");
            h.assertTrue(Leases.free(h.getLevel(), bed, house, house.rooms().get(0)), "a dug room's bed is not free to let");
            h.succeed();
        } finally {
            MockPlayers.leave(delver);
        }
    }

    /** #2794: a bay being dug is the town's from its first pass, so a bed laid in it before the cut ends is never a home. */
    @GameTest(template = "field", timeoutTicks = 40)
    public static void aBedInARoomStillBeingDugIsNeverAHome(GameTestHelper h) {
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        for (int x = 2; x <= 10; x++) for (int y = 0; y <= 6; y++) for (int z = 1; z <= 8; z++) h.setBlock(x, y, z, Blocks.STONE);
        CavernKitPlan.Bay bay = new CavernKitPlan.Bay(CavernKitPlan.Part.ROOMS, o.getX() + 6, o.getZ() + 8, Direction.NORTH, o.getY() + 2, false, false, 0);
        CavernKitPiece piece = new CavernKitPiece(bay, DeepPeoples.GRAVEN, Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState());
        TownBuilds.Town t = new TownBuilds.Town();
        t.kit.add(piece.cut());
        t.cuttingAt = 0;
        t.cutting = new TownBuilds.Work("kit", 0);
        t.cutting.grounded = true;   // the stores could dress it (#2791)
        CavernRooms.work(h.getLevel(), t);
        BoundingBox around = bay.box().inflatedBy(2);
        List<BlockPos> spots = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(around.minX(), around.minY(), around.minZ(), around.maxX(), around.maxY(), around.maxZ())) spots.add(p.immutable());
        piece.lay(h.getLevel(), around);   // the builders have got as far as the bed; the cut is not done
        BlockPos in = bay.at(0, -3, 0), bed = bay.at(bay.beds().get(0));
        HouseScan.House house = HouseScan.scan(new LevelBlockGrid(h.getLevel()), new Pos(in.getX(), in.getY(), in.getZ()), RoomScan.DEFAULT_MAX_VOLUME);
        ServerPlayer delver = MockPlayers.join(h, "delver");
        try {
            h.assertTrue(t.cutting != null, "the room's digging finished in one pass");
            h.assertTrue(house.valid(), "the half-dug room is not a room");
            h.assertTrue(Leases.townsOwn(h.getLevel(), bed, house), "a bed in a room still being dug is not the town's");
            h.assertTrue(Leases.someoneElses(delver, h.getLevel(), bed, house), "a player could make a home of a room still being dug");
            h.succeed();
        } finally {
            com.cybersicilian.exile_command.role.PlanBook.get(h.getLevel()).unplan(spots);   // the pass's plans, left for no builder
            MockPlayers.leave(delver);
        }
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aGrowingHubDigsItsNextRoomBayIntoAFreeFaceOfItsHall(GameTestHelper h) {
        HubHollow hall = new HubHollow(0, 40, 0, 12345L);
        BoundingBox chamber = new BoundingBox(-20, 39, -20, 20, 52, 20);
        CavernRooms.Walls walls = new CavernRooms.Walls(chamber, 40, Optional.of(hall), List.of(chamber));
        List<BoundingBox> taken = new ArrayList<>();
        for (CavernKitPlan.Bay b : CavernKitPlan.hall(hall, Settlements.Size.HUB, walls.keep(), SOLID)) taken.add(b.box());
        CavernKitPlan.Bay next = walls.next(taken);
        h.assertTrue(next != null && next.part() == CavernKitPlan.Part.ROOMS, "a hub found no free face for a new room bay");
        h.assertTrue(next.tiers() && next.porch(), "a hall room bay lacks its ledge or porch");
        h.assertFalse(next.box().intersects(chamber), "the new bay cuts into the buildings' chamber");
        for (BoundingBox t : taken) h.assertFalse(next.box().inflatedBy(1).intersects(t), "the new bay cuts into the kit already there");
        h.assertFalse(hall.open(next.x(), 40, next.z()), "the new bay's face is not the hall's rock");
        h.assertTrue(walls.equals(CavernRooms.Walls.load(walls.save())), "the town's walls do not survive a save");
        List<StageSteps.Step> steps = new CavernKitPiece.Cut(next, DeepPeoples.RUNEHAND, Blocks.STONE.defaultBlockState(),
                Blocks.COBBLESTONE.defaultBlockState()).steps("minecraft:overworld");
        Block trim = CavernKit.of(DeepPeoples.RUNEHAND).trim().state().getBlock();
        h.assertTrue(steps.stream().anyMatch(s -> s.state().is(trim)), "the new bay is not framed in its lead people's trim");
        h.assertTrue(steps.get(0).phase() == StageSteps.Phase.CLEAR, "the builders do not cut the rock first");
        for (int i = 1; i < steps.size(); i++) h.assertTrue(steps.get(i - 1).phase().compareTo(steps.get(i).phase()) <= 0, "the steps are out of order");
        int foot = -1, head = -1;
        for (int i = 0; i < steps.size(); i++) {
            BlockState s = steps.get(i).state();
            if (!s.hasProperty(net.minecraft.world.level.block.BedBlock.PART)) continue;
            if (s.getValue(net.minecraft.world.level.block.BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.FOOT) foot = i;
            else head = i;
        }
        h.assertTrue(foot >= 0 && head > foot, "a bed's head is laid before its foot");
        h.succeed();
    }

    /** #2790: a hub generates some derelict rooms, no one's home, and growth reopens one before it digs a new bay. */
    @GameTest(template = "field", timeoutTicks = 40)
    public static void aHubGeneratesDerelictRoomsThatGrowthReopensFirst(GameTestHelper h) {
        HubHollow hall = new HubHollow(0, 40, 0, 12345L);
        List<CavernKitPlan.Bay> bays = CavernKitPlan.hall(hall, Settlements.Size.HUB, List.of(new BoundingBox(-20, 39, -20, 20, 52, 20)), SOLID);
        int firstRoom = -1;
        for (int i = 0; i < bays.size() && firstRoom < 0; i++) if (bays.get(i).part() == CavernKitPlan.Part.ROOMS) firstRoom = i;
        for (long seed = 0; seed < 20; seed++) {
            java.util.Set<Integer> ruins = CavernRooms.ruins(bays, seed);
            h.assertFalse(ruins.isEmpty(), "a hub generated no derelict rooms with seed " + seed);
            h.assertTrue(ruins.equals(CavernRooms.ruins(bays, seed)), "the same seed ruined other rooms");
            h.assertFalse(ruins.contains(firstRoom), "the first room was ruined: the town keeps a home");
            List<CavernKitPiece.Cut> kit = new ArrayList<>();
            for (int i = 0; i < bays.size(); i++) {
                kit.add(new CavernKitPiece.Cut(bays.get(i), DeepPeoples.RUNEHAND, Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), ruins.contains(i)));
            }
            int rooms = count(bays, CavernKitPlan.Part.ROOMS);
            h.assertTrue(CavernRooms.homes(kit).size() == rooms - ruins.size(), "a derelict room was counted a home at founding");
        }
        // Laid: bedless, rubble in the doorway, read as derelict and reopened before anything is dug.
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        for (int x = 2; x <= 10; x++) for (int y = 0; y <= 6; y++) for (int z = 1; z <= 8; z++) h.setBlock(x, y, z, Blocks.STONE);
        CavernKitPlan.Bay bay = new CavernKitPlan.Bay(CavernKitPlan.Part.ROOMS, o.getX() + 6, o.getZ() + 8, Direction.NORTH, o.getY() + 2, false, false, 0);
        CavernKitPiece piece = new CavernKitPiece(bay, DeepPeoples.GRAVEN, Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), true);
        piece.lay(h.getLevel(), bay.box().inflatedBy(2));
        for (CavernKitPlan.Cell bed : bay.beds()) h.assertTrue(h.getLevel().getBlockState(bay.at(bed)).isAir(), "a derelict room was laid with its bed");
        h.assertTrue(h.getLevel().getBlockState(bay.at(0, 0, 0)).is(Blocks.COBBLESTONE), "no rubble in a derelict room's doorway");
        CavernKitPiece.Cut cut = piece.cut();
        h.assertTrue(cut.equals(CavernKitPiece.Cut.load(cut.save(), h.getLevel().registryAccess().lookupOrThrow(Registries.BLOCK))),
                "a derelict room does not survive a save");
        List<CavernKitPiece.Cut> kit = new ArrayList<>(List.of(cut));
        h.assertTrue(CavernRooms.reopening(h.getLevel(), kit) == 0, "growth does not reopen the derelict room first");
        for (StageSteps.Step s : cut.steps("minecraft:overworld")) h.getLevel().setBlock(s.rel(), s.state(), 2);   // the builders' work
        h.assertFalse(CavernRooms.derelict(h.getLevel(), cut), "a reopened room still reads as derelict");
        h.assertTrue(CavernRooms.reopening(h.getLevel(), kit) < 0, "growth would reopen a room already whole");
        h.assertFalse(cut.whole().derelict(), "a reopened room is still recorded derelict");
        h.succeed();
    }

    /** #2791: a planned room's dressing is one of the town's claims (so its wants), its digging waits on the stores, and a reopened room asks only for what it lost. */
    @GameTest(template = "field", timeoutTicks = 40)
    public static void aPlannedRoomsDressingIsWantedAndItsDiggingWaitsOnTheStores(GameTestHelper h) {
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        for (int x = 2; x <= 10; x++) for (int y = 0; y <= 6; y++) for (int z = 1; z <= 8; z++) h.setBlock(x, y, z, Blocks.SPONGE);   // a rock no kit dresses with
        CavernKitPlan.Bay bay = new CavernKitPlan.Bay(CavernKitPlan.Part.ROOMS, o.getX() + 6, o.getZ() + 8, Direction.NORTH, o.getY() + 2, false, false, 0);
        CavernKitPiece.Cut cut = new CavernKitPiece.Cut(bay, DeepPeoples.GRAVEN, Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState());
        List<StageSteps.Step> steps = cut.steps("minecraft:overworld");
        TownBuilds.Town t = new TownBuilds.Town();
        t.kit.add(cut);
        t.cuttingAt = 0;
        t.cutting = new TownBuilds.Work("kit", 0);
        // A new bay in solid rock owes its whole dressing: planks, door, bed and lamp; the rock it cuts costs nothing.
        Map<Item, Integer> owed = CavernRooms.owing(h.getLevel(), t);
        h.assertTrue(owed.equals(StageSteps.owing(steps, 0)), "a new bay does not owe its whole dressing: " + owed);
        Set<Item> fittings = steps.stream().filter(s -> s.state().is(net.minecraft.tags.BlockTags.BEDS) || s.state().is(net.minecraft.tags.BlockTags.DOORS))
                .map(StageSteps.Step::cost).filter(c -> c != Items.AIR).collect(Collectors.toSet());
        h.assertTrue(!fittings.isEmpty() && owed.keySet().containsAll(fittings), "a new bay's bed or door is not owed");
        h.assertTrue(TownGrowth.claims(h.getLevel(), t).equals(owed), "the room's dressing is not among the town's claims, so not in its wants");
        // Its digging waits until the stores hold the dressing, as a layout stage waits to be affordable.
        h.assertTrue(CavernRooms.lacking(h.getLevel(), t, Map.of()).equals(owed), "empty stores do not lack the room's dressing");
        h.assertFalse(CavernRooms.work(h.getLevel(), t), "a room was dug before the stores could dress it");
        h.assertTrue(t.cutting.cursor == 0 && t.cutting.outstanding.isEmpty() && !t.cutting.grounded, "an unpaid room handed a step to the builders");
        Map<ResourceLocation, Long> stock = new HashMap<>();
        owed.forEach((item, n) -> stock.put(BuiltInRegistries.ITEM.getKey(item), (long) n));
        h.assertTrue(CavernRooms.lacking(h.getLevel(), t, stock).isEmpty(), "stores holding the whole dressing still lack it");
        // A derelict room laid in the same rock owes only the bed and door it lost, not its standing planks or lamp.
        new CavernKitPiece(bay, DeepPeoples.GRAVEN, Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState(), true)
                .lay(h.getLevel(), bay.box().inflatedBy(2));
        Map<Item, Integer> lost = CavernRooms.owing(h.getLevel(), t);
        h.assertTrue(lost.keySet().equals(fittings), "a reopened room owes more or less than its bed and door: " + lost);
        h.succeed();
    }
}
