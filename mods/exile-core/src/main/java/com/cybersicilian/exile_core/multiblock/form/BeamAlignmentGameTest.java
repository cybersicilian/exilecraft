package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Initial injection search only; this does not operate or certify the beam. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BeamAlignmentGameTest {
    private BeamAlignmentGameTest() {}
    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow().defaultBlockState();
    }
    @GameTest(template = "empty", batch = "beam_alignment")
    public static void alignedGateAndClearanceInFourDirections(GameTestHelper h) {
        h.assertTrue(ModList.get().isLoaded("oritech"), "pinned Oritech required");
        var level = h.getLevel();
        var root = h.absolutePos(new BlockPos(7, 2, 7));
        for (Direction out : Direction.Plane.HORIZONTAL) {
            var travel = out.getCounterClockWise();
            var start = root.relative(out.getOpposite());
            var first = start.relative(travel);
            var second = start.relative(travel, 2);
            level.setBlockAndUpdate(root, block("oritech:accelerator_controller")
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, out));
            level.setBlockAndUpdate(start, block("oritech:accelerator_ring"));
            level.setBlockAndUpdate(first, block("oritech:accelerator_ring")
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, travel));
            var aligned = OrbitStation.report(level, root, out);
            h.assertTrue(aligned != null && aligned.text().contains("first ring aligned"), "aligned gate " + out);
            level.setBlockAndUpdate(first, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(second, block("oritech:accelerator_motor"));
            var blocked = OrbitStation.report(level, root, out);
            h.assertTrue(blocked != null && blocked.text().contains("obstructed by minecraft:stone"), "blocked gate " + out);
            level.removeBlock(first, false);
            var clear = OrbitStation.report(level, root, out);
            h.assertTrue(clear != null && clear.text().contains("first gate: oritech:accelerator_motor"), "clear gate " + out);
            level.removeBlock(second, false);
            level.removeBlock(start, false);
            level.removeBlock(root, false);
        }
        h.succeed();
    }
}
