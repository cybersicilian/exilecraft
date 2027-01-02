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

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FusionReadoutGameTest {
    private FusionReadoutGameTest() {}

    @GameTest(template = "empty", batch = "equipment_readout")
    public static void fusionReadOnly(GameTestHelper h) {
        var world = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        var id = ResourceLocation.parse("draconicevolution:crafting_core");
        var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        h.assertTrue(!state.isAir(), "Missing fusion core");
        world.setBlock(pos, state, 2);
        var owner = world.getBlockEntity(pos);
        h.assertTrue(owner != null, "Missing fusion core owner");
        var before = owner.saveWithoutMetadata(world.registryAccess());
        h.assertTrue("Fusion core • Idle".equals(EquipmentInstruments.read(world, pos, Direction.UP, id, owner)), "Idle observation");
        h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())), "Observation changed core");
        h.assertTrue(FusionReadout.read(world, pos, null) == null, "Accepted missing side");
        world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        world.setBlock(pos, state, 2);
        h.assertTrue(EquipmentInstruments.read(world, pos, Direction.UP, id, owner) == null, "Accepted stale owner");
        world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        h.succeed();
    }
}
