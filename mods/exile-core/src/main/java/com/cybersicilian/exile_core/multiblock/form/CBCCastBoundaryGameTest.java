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

/** Registry-level boundary only: this does not form or fill a native cast. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CBCCastBoundaryGameTest {
    private CBCCastBoundaryGameTest() {}

    @GameTest(template = "empty", batch = "equipment_readout")
    public static void nativeCastIsNotAShaft(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        var cast = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("createbigcannons:cannon_cast"));
        h.assertTrue(cast != Blocks.AIR, "Missing cannon cast");
        level.setBlock(pos, cast.defaultBlockState(), 2);
        var state = level.getBlockState(pos);
        var owner = level.getBlockEntity(pos);
        h.assertTrue(owner != null, "Missing native cast owner");
        h.assertTrue(state.hasAnalogOutputSignal(), "Native analog output contract missing");
        var before = owner.saveWithoutMetadata(level.registryAccess());
        h.assertTrue(EquipmentInstruments.read(level, pos, Direction.UP,
                BuiltInRegistries.BLOCK.getKey(cast), owner) == null,
                "Cast must not be presented as a shaft");
        h.assertTrue(state.equals(level.getBlockState(pos)), "Read changed cast block");
        h.assertTrue(before.equals(owner.saveWithoutMetadata(level.registryAccess())), "Read changed cast owner");
        h.succeed();
    }
}
