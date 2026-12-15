package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Signal wires (#3382, wiring S1 of #2498): a lever at one end of a 20-tile red signal wire opens an iron door at the
 * other end, and closing it shuts the door; a blue wire in the same tiles stays dark, and an energy wire never joins.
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
}
