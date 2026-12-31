package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.power.PowerCells;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Signal wires (#3382, wiring S1 of #2498): a lever at one end of a 20-tile red signal wire opens an iron door at the
 * other end. Two colours share a trigger unless a socket excludes it. Energy wires never join.
 *
 * <p>The lever stands on a charged cell: a switch passes on only the power it is given
 * ({@link com.cybersicilian.exile_core.power.PowerCells#NEEDS_POWER}), so a lever on bare stone triggers no wire. The
 * cell is under the lever, beside no wire tile, so it is not itself a trigger.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SignalWireGameTest {
    private static final int RUN = 20;
    private static final BlockPos LEVER = new BlockPos(0, 2, 2), DOOR = new BlockPos(RUN + 1, 2, 2);

    private SignalWireGameTest() {}

    private static WireBundleBlockEntity tile(GameTestHelper h, BlockPos rel, WireColour... colours) {
        h.setBlock(rel, Wiring.SIGNAL_BUNDLE.get());
        WireBundleBlockEntity be = (WireBundleBlockEntity) h.getBlockEntity(rel);
        for (WireColour c : colours) be.add(c);
        return be;
    }

    private static void floor(GameTestHelper h, int x) { h.setBlock(new BlockPos(x, 1, 2), Blocks.STONE); }

    /** The lever on its charged cell (a Block of Redstone is placed full). */
    private static void lever(GameTestHelper h) {
        h.setBlock(LEVER.below(), Blocks.REDSTONE_BLOCK);
        h.setBlock(LEVER, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLeverOpensADoorDownTheWire(GameTestHelper h) {
        BlockPos far = new BlockPos(RUN + 1, 3, 2);
        Arena.forceLoad(h, new BlockPos(0, 1, 2), far);
        lever(h);
        floor(h, RUN + 1);
        h.setBlock(DOOR, Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        h.setBlock(DOOR.above(), Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (int x = 1; x <= RUN; x++) tile(h, new BlockPos(x, 2, 2), WireColour.RED, WireColour.BLUE);
        WireBundleBlockEntity last = (WireBundleBlockEntity) h.getBlockEntity(new BlockPos(RUN, 2, 2));
        h.assertTrue(last.look().toWire(WireColour.RED, Direction.WEST), "the red run is one network");
        h.startSequence()
                .thenExecute(() -> h.assertBlockProperty(DOOR, DoorBlock.OPEN, false))
                .thenExecute(() -> h.pullLever(LEVER))
                .thenWaitUntil(() -> h.assertBlockProperty(DOOR, DoorBlock.OPEN, true))
                .thenExecute(() -> h.assertTrue(last.lit(WireColour.RED) && last.lit(WireColour.BLUE),
                        "the lever lights both colours on its tile"))
                .thenExecute(() -> h.pullLever(LEVER))
                .thenWaitUntil(() -> h.assertBlockProperty(DOOR, DoorBlock.OPEN, false))
                .thenExecute(() -> h.assertFalse(last.lit(WireColour.RED), "the wire goes dark with the lever"))
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void aSideSetToOffTakesNoTrigger(GameTestHelper h) {
        lever(h);
        WireBundleBlockEntity be = tile(h, new BlockPos(1, 2, 2), WireColour.RED, WireColour.BLUE);
        be.setMode(WireColour.BLUE, Direction.WEST, WireMode.OFF);
        h.pullLever(LEVER);
        h.runAfterDelay(2, () -> {
            h.assertTrue(be.lit(WireColour.RED), "red takes the lever");
            h.assertFalse(be.lit(WireColour.BLUE), "blue, off toward the lever, stays dark");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void signalAndEnergyWiresNeverJoin(GameTestHelper h) {
        WireBundleBlockEntity s = tile(h, new BlockPos(1, 2, 2), WireColour.RED);
        h.setBlock(new BlockPos(2, 2, 2), Wiring.BUNDLE.get());
        WireBundleBlockEntity e = (WireBundleBlockEntity) h.getBlockEntity(new BlockPos(2, 2, 2));
        e.add(WireColour.RED);
        h.assertTrue(s.isSignal() && !e.isSignal(), "the two blocks keep their kinds");
        h.assertFalse(s.look().toWire(WireColour.RED, Direction.EAST), "a red signal wire joins a red energy wire");
        h.assertFalse(e.look().toWire(WireColour.RED, Direction.WEST), "a red energy wire joins a red signal wire");
        h.succeed();
    }

    private static void cell(GameTestHelper h, BlockPos at, int strength) {
        h.setBlock(at, Blocks.REDSTONE_BLOCK.defaultBlockState().setValue(PowerCells.CHARGE, strength));
    }

    @GameTest(template = "empty")
    public static void theStrongestSignalWinsWithoutDecay(GameTestHelper h) {
        BlockPos first = LEVER.east(), far = LEVER.east(RUN);
        Arena.forceLoad(h, LEVER, far.east());
        for (int i = 1; i <= RUN; i++) tile(h, LEVER.east(i), WireColour.RED);
        WireBundleBlockEntity last = (WireBundleBlockEntity) h.getBlockEntity(far);
        for (int n : new int[]{1, 7, 15, 7}) {
            cell(h, LEVER, n);
            h.assertTrue(h.getLevel().getSignal(h.absolutePos(far), Direction.WEST) == n, "expected " + n + " at far end");
        }
        cell(h, far.above(), 11);
        h.assertTrue(last.signalOut(Direction.EAST) == 11, "the stronger input wins");
        cell(h, far.above(), 3);
        h.assertTrue(last.signalOut(Direction.EAST) == 7, "the other source takes over");
        WireBundleBlockEntity start = (WireBundleBlockEntity) h.getBlockEntity(first);
        start.setMode(WireColour.RED, Direction.EAST, WireMode.OFF);
        h.assertTrue(last.signalOut(Direction.EAST) == 3, "the cut keeps only the local input");
        start.setMode(WireColour.RED, Direction.EAST, WireMode.BOTH);
        h.assertTrue(last.signalOut(Direction.EAST) == 7, "the rejoined run sees the distant input");
        cell(h, LEVER, 0);
        h.setBlock(far.above(), Blocks.AIR);
        h.assertFalse(last.lit(WireColour.RED), "a spent cell leaves the run dark");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aSocketGivesTheStrongestAllowedColour(GameTestHelper h) {
        var red = WireColour.RED;
        var blue = WireColour.BLUE;
        var pos = LEVER.east();
        var be = tile(h, pos, red, blue);
        be.setMode(blue, Direction.WEST, WireMode.OFF);
        be.setMode(red, Direction.UP, WireMode.OFF);
        cell(h, LEVER, 4);
        cell(h, pos.above(), 12);
        h.assertTrue(be.strength(red) == 4 && be.strength(blue) == 12, "colours keep separate strengths");
        h.assertTrue(be.signalOut(Direction.EAST) == 12, "the strongest colour drives the face");
        be.setMode(blue, Direction.EAST, WireMode.EXTRACT);
        h.assertTrue(be.signalOut(Direction.EAST) == 4, "extract cannot drive this face");
        be.setMode(red, Direction.EAST, WireMode.OFF);
        h.assertTrue(be.signalOut(Direction.EAST) == 0, "both outputs are closed");
        be.remove(blue);
        h.assertTrue(be.strength(blue) == 0 && be.signalOut(Direction.DOWN) == 4, "no residual blue level");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void onlyExtractReadsAPassiveDial(GameTestHelper h) {
        var meter = Blocks.COMPOSTER.defaultBlockState().setValue(ComposterBlock.LEVEL, 5);
        h.setBlock(LEVER, meter);
        var be = tile(h, LEVER.east(), WireColour.RED);
        h.assertTrue(be.look().toBlock(WireColour.RED, Direction.WEST), "a passive dial has a wrench socket");
        h.assertTrue(be.signalOut(Direction.EAST) == 0, "a default socket leaves the reading local");
        be.setMode(WireColour.RED, Direction.WEST, WireMode.EXTRACT);
        h.assertTrue(be.signalOut(Direction.EAST) == 5 && be.signalOut(Direction.WEST) == 0, "no feedback");
        var pos = h.absolutePos(LEVER);
        h.getLevel().setBlock(pos, meter.setValue(ComposterBlock.LEVEL, 6), Block.UPDATE_CLIENTS);
        h.getLevel().updateNeighbourForOutputSignal(pos, meter.getBlock());
        h.assertTrue(be.signalOut(Direction.EAST) == 6, "a dial notification settles immediately");
        // A machine can also change its reading without notifying the adjacent wire.
        h.getLevel().setBlock(pos, meter.setValue(ComposterBlock.LEVEL, 2), Block.UPDATE_CLIENTS);
        h.runAfterDelay(6, () -> {
            h.assertTrue(be.signalOut(Direction.EAST) == 2, "a quiet change reaches the output");
            be.setMode(WireColour.RED, Direction.WEST, WireMode.INSERT);
            h.assertTrue(be.signalOut(Direction.EAST) == 0, "insert does not read");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aHeldSwitchFollowsItsBattery(GameTestHelper h) {
        h.setBlock(LEVER.below(), Blocks.BARREL);
        var battery = TestBatteries.put(h.absolutePos(LEVER.below()), 100, 0);
        h.setBlock(LEVER, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        var be = tile(h, LEVER.east(), WireColour.RED);
        h.pullLever(LEVER);
        h.assertFalse(be.lit(WireColour.RED), "no power at the switch");
        battery.receiveEnergy(100, false);
        h.runAfterDelay(6, () -> {
            h.assertTrue(be.signalOut(Direction.EAST) == 15, "charging enables the held switch");
            battery.extractEnergy(100, false);
        });
        h.runAfterDelay(12, () -> {
            h.assertFalse(be.lit(WireColour.RED), "draining disables the held switch");
            TestBatteries.remove(h.absolutePos(LEVER.below()));
            h.succeed();
        });
    }

    /** Exercise each installed mod's real weak and direct output methods, with the sensor held active. */
    @GameTest(template = "empty")
    public static void physicalControlsFollowTheirSupply(GameTestHelper h) {
        var wire = tile(h, LEVER.east(), WireColour.RED);
        var level = h.getLevel();
        var at = h.absolutePos(LEVER);
        for (String id : new String[]{"minecraft:lever", "dndecor:stepped_lever",
                "burnt:smoke_detector", "weather2:tornado_sensor"}) {
            var block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id));
            if (block.isEmpty()) continue;
            var state = block.get().defaultBlockState();
            if (state.hasProperty(BlockStateProperties.ATTACH_FACE))
                state = state.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR);
            boolean stepped = id.equals("dndecor:stepped_lever");
            if (!stepped) state = state.setValue(BlockStateProperties.POWERED, true);
            h.setBlock(LEVER.below(), Blocks.STONE);
            h.setBlock(LEVER, state);
            if (stepped) {
                var lever = h.getBlockEntity(LEVER);
                var tag = lever.saveWithoutMetadata(level.registryAccess());
                tag.putInt("State", 7);
                lever.loadWithComponents(tag, level.registryAccess());
            }
            for (int charge : new int[]{0, 9, 0}) {
                cell(h, LEVER.below(), charge);
                int expected = charge == 0 ? 0 : stepped ? 7 : 15;
                h.assertTrue(state.getSignal(level, at, Direction.WEST) == expected, id + " weak output");
                h.assertTrue(state.getDirectSignal(level, at, Direction.UP) == expected, id + " direct output");
                h.assertTrue(wire.signalOut(Direction.EAST) == expected, id + " wired output at charge " + charge);
            }
            h.setBlock(LEVER, Blocks.AIR);
        }
        h.succeed();
    }
}
