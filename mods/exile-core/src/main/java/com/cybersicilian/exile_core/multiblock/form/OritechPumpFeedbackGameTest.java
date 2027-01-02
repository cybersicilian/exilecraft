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
public final class OritechPumpFeedbackGameTest {
    private OritechPumpFeedbackGameTest() {}

    @GameTest(template = "empty", batch = "equipment_readout")
    public static void pumpRedstoneInput(GameTestHelper h) {
        var level = h.getLevel();
        var at = h.absolutePos(new BlockPos(3, 2, 3));
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("oritech:pump_block"));
        h.assertFalse(block.defaultBlockState().isAir(), "Missing Oritech pump");
        level.setBlock(at, block.defaultBlockState(), 2);
        var owner = level.getBlockEntity(at);
        h.assertTrue(owner != null, "Missing native pump owner");
        var before = owner.saveWithoutMetadata(level.registryAccess());
        String idle = EquipmentOR09.read(level, at, Direction.UP);
        h.assertTrue(idle != null && idle.contains("signal input: 0"), "Missing unpowered input");
        h.assertTrue(before.equals(owner.saveWithoutMetadata(level.registryAccess())), "Read changed pump data");
        level.setBlock(at.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        var poweredBefore = owner.saveWithoutMetadata(level.registryAccess());
        String powered = EquipmentOR09.read(level, at, Direction.UP);
        h.assertTrue(powered != null && powered.contains("signal input: 15"), "Missing powered input");
        h.assertTrue(poweredBefore.equals(owner.saveWithoutMetadata(level.registryAccess())), "Powered read changed pump data");
        level.setBlock(at.east(), Blocks.AIR.defaultBlockState(), 3);
        h.assertTrue(idle.equals(EquipmentOR09.read(level, at, Direction.UP)), "Input did not recover");
        h.succeed();
    }
}
