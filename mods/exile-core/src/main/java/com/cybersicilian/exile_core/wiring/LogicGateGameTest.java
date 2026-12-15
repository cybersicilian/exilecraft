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
 * Wiring S3 (#3408): an AND gate with two lamps lights a redstone lamp down its output wire only while both input
 * wires are lit; the six kinds agree with Terraria's table.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LogicGateGameTest {
    private static final BlockPos GATE = new BlockPos(3, 2, 2), LAMP_A = GATE.above(), LAMP_B = GATE.above(2);
    private static final BlockPos LEVER_A = new BlockPos(1, 3, 2), LEVER_B = new BlockPos(5, 4, 2), OUT = new BlockPos(4, 2, 0);

    private LogicGateGameTest() {}

    private static void wire(GameTestHelper h, BlockPos at, WireColour c) {
        h.setBlock(at, Wiring.SIGNAL_BUNDLE.get());
        ((WireBundleBlockEntity) h.getBlockEntity(at)).add(c);
    }

    /**
     * A lever on a charged cell: a switch passes on only the power it is given
     * ({@link com.cybersicilian.exile_core.power.PowerCells#NEEDS_POWER}). The cell is under the lever and beside no
     * wire tile, so it is not itself a trigger.
     */
    private static void lever(GameTestHelper h, BlockPos at) {
        h.setBlock(at.below(), Blocks.REDSTONE_BLOCK);
        h.setBlock(at, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anAndGateLightsOnlyWhileBothInputsAreLit(GameTestHelper h) {
        h.setBlock(GATE.below(), Blocks.STONE);
        h.setBlock(GATE, Wiring.GATES.get(GateLogic.AND).get());
        h.setBlock(LAMP_A, Wiring.GATE_LAMP.get());
        h.setBlock(LAMP_B, Wiring.GATE_LAMP.get());
        lever(h, LEVER_A);
        wire(h, new BlockPos(2, 3, 2), WireColour.RED);
        lever(h, LEVER_B);
        wire(h, new BlockPos(4, 4, 2), WireColour.BLUE);
        wire(h, new BlockPos(3, 2, 1), WireColour.GREEN);
        wire(h, new BlockPos(3, 2, 0), WireColour.GREEN);
        h.setBlock(OUT, Blocks.REDSTONE_LAMP);
        h.startSequence()
                .thenExecute(() -> h.assertBlockProperty(OUT, RedstoneLampBlock.LIT, false))
                .thenExecute(() -> h.pullLever(LEVER_A))
                .thenWaitUntil(() -> h.assertBlockProperty(LAMP_A, GateLampBlock.LIT, true))
                .thenIdle(4)
                .thenExecute(() -> h.assertBlockProperty(OUT, RedstoneLampBlock.LIT, false))
                .thenExecute(() -> h.pullLever(LEVER_B))
                .thenWaitUntil(() -> h.assertBlockProperty(OUT, RedstoneLampBlock.LIT, true))
                .thenExecute(() -> h.pullLever(LEVER_A))
                .thenWaitUntil(() -> h.assertBlockProperty(LAMP_A, GateLampBlock.LIT, false))
                .thenWaitUntil(() -> h.assertBlockProperty(OUT, RedstoneLampBlock.LIT, false))
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void theSixGatesFollowTerrariasTable(GameTestHelper h) {
        int[][] cases = {{0, 2}, {1, 2}, {2, 2}};
        boolean[][] want = {
                {false, false, true}, {false, true, true}, {true, true, false},
                {true, false, false}, {false, true, false}, {true, false, true}};
        for (GateLogic g : GateLogic.values()) {
            for (int i = 0; i < cases.length; i++) {
                h.assertTrue(g.out(cases[i][0], cases[i][1]) == want[g.ordinal()][i], g + " with " + cases[i][0] + " of 2 lit");
            }
            h.assertFalse(g.out(0, 0), g + " with no lamps gives nothing");
        }
        h.succeed();
    }
}
