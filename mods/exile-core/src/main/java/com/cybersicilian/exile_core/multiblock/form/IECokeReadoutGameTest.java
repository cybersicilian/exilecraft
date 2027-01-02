package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Boundary fixture; real native formation and permissions require a separate world test. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class IECokeReadoutGameTest {
    private IECokeReadoutGameTest() {}
    @GameTest(template="empty", batch="equipment_readout")
    public static void rejectsMissingAndDisassembled(GameTestHelper h) {
        var world = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3,2,3));
        var id = ResourceLocation.parse("immersiveengineering:coke_oven");
        var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        h.assertTrue(!state.isAir(), "Missing coke oven block");
        world.setBlock(pos, state, 2);
        var owner = world.getBlockEntity(pos);
        var before = owner == null ? null : owner.saveWithoutMetadata(world.registryAccess());
        IECokeReadout.read(world, pos, Direction.UP);
        h.assertTrue(owner == null || before.equals(owner.saveWithoutMetadata(world.registryAccess())), "Read changed owner");
        h.assertTrue(IECokeReadout.read(world, pos, null) == null, "Accepted missing side");
        world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        h.assertTrue(IECokeReadout.read(world, pos, Direction.UP) == null, "Accepted disassembled position");
        h.succeed();
    }
}
