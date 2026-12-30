package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ShutterGameTest {
    private ShutterGameTest() {}

    @GameTest(template = "empty")
    public static void onlyARealOpeningCloses(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(pos, Blocks.COBBLESTONE.defaultBlockState());
        h.assertTrue(BuiltWork.shutter(level, pos, level.getBlockState(pos)), "Open");
        var open = level.getBlockState(pos);
        h.assertTrue(open.is(Blocks.COBBLESTONE_SLAB) && open.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.TOP,
                "The lower half is the firing slit");
        h.assertTrue(BuiltWork.shutter(level, pos, open), "Shut");
        h.assertTrue(level.getBlockState(pos).is(Blocks.COBBLESTONE), "Same wall material");
        level.setBlockAndUpdate(pos, open);
        h.assertFalse(BuiltWork.shutter(level, pos, open), "Ordinary slab cannot close");
        h.succeed();
    }
}
