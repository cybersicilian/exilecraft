package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Wiring S2 (#3388): an actuated stone block steps aside while its red signal wire is lit and comes back when it goes
 * dark; a switched-on one-second timer pulses a redstone lamp at the far end of a wire.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ActuatorGameTest {
    private ActuatorGameTest() {}

    private static void run(GameTestHelper h, int from, int to) {
        for (int x = from; x <= to; x++) {
            h.setBlock(new BlockPos(x, 1, 2), Blocks.STONE);
            h.setBlock(new BlockPos(x, 2, 2), Wiring.SIGNAL_BUNDLE.get());
            ((WireBundleBlockEntity) h.getBlockEntity(new BlockPos(x, 2, 2))).add(WireColour.RED);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anActuatedBlockStepsAsideWhileItsWireIsLit(GameTestHelper h) {
        BlockPos lever = new BlockPos(0, 2, 2), block = new BlockPos(5, 2, 2);
        // the lever stands on a charged cell: a switch passes on only the power it is given (PowerCells.NEEDS_POWER)
        h.setBlock(new BlockPos(0, 1, 2), Blocks.REDSTONE_BLOCK);
        h.setBlock(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        run(h, 1, 4);
        h.setBlock(block, Blocks.POLISHED_ANDESITE);
        BlockPos abs = h.absolutePos(block);
        h.assertTrue(Actuators.get(h.getLevel()).add(abs), "the actuator sets in");
        h.startSequence()
                .thenExecute(() -> h.assertBlockPresent(Blocks.POLISHED_ANDESITE, block))
                .thenExecute(() -> h.pullLever(lever))
                .thenWaitUntil(() -> h.assertBlockPresent(Wiring.ACTUATED.get(), block))
                .thenExecute(() -> h.assertTrue(h.getLevel().getBlockState(abs).getCollisionShape(h.getLevel(), abs).isEmpty(),
                        "the stepped-aside block is passable"))
                .thenExecute(() -> h.pullLever(lever))
                .thenWaitUntil(() -> h.assertBlockPresent(Blocks.POLISHED_ANDESITE, block))
                .thenExecute(() -> h.assertTrue(Actuators.get(h.getLevel()).has(abs), "the actuator stays set"))
                .thenExecute(() -> Actuators.get(h.getLevel()).remove(abs))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void aTimerPulsesALampDownTheWire(GameTestHelper h) {
        BlockPos timer = new BlockPos(0, 2, 2), lamp = new BlockPos(6, 2, 2);
        h.setBlock(new BlockPos(0, 1, 2), Blocks.STONE);
        h.setBlock(timer, Wiring.TIMER_1S.get());
        run(h, 1, 5);
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        h.startSequence()
                .thenExecute(() -> h.assertBlockProperty(lamp, RedstoneLampBlock.LIT, false))
                .thenExecute(() -> Wiring.TIMER_1S.get().toggle(h.getLevel(), h.absolutePos(timer), h.getBlockState(timer)))
                .thenWaitUntil(() -> h.assertBlockProperty(lamp, RedstoneLampBlock.LIT, true))
                .thenWaitUntil(() -> h.assertBlockProperty(lamp, RedstoneLampBlock.LIT, false))
                .thenWaitUntil(() -> h.assertBlockProperty(lamp, RedstoneLampBlock.LIT, true))
                .thenSucceed();
    }
}
