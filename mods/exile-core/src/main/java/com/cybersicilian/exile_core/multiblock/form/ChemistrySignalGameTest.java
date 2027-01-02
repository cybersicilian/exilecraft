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
public final class ChemistrySignalGameTest {
    private ChemistrySignalGameTest() {}

    @GameTest(template = "empty", batch = "equipment_readout")
    public static void chemistryComparators(GameTestHelper h) {
        var world = h.getLevel();
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        for (String name : new String[]{"chemicalcrystallizer", "chemicalmixer", "electrolyticseparator", "energizedalloyer", "fermentationplant"}) {
            var id = ResourceLocation.fromNamespaceAndPath("electrodynamics", name);
            var state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
            h.assertTrue(!state.isAir(), "Missing " + id);
            world.setBlock(pos, state, 2);
            var tile = world.getBlockEntity(pos);
            h.assertTrue(tile != null, "Missing owner " + id);
            var before = tile.saveWithoutMetadata(world.registryAccess());
            var first = GeneratorSignal.read(world, pos, Direction.UP);
            var second = GeneratorSignal.read(world, pos, Direction.DOWN);
            h.assertTrue(first != null && first.equals(second), "Missing comparator " + id);
            h.assertTrue(before.equals(tile.saveWithoutMetadata(world.registryAccess())), "Read changed " + id);
            h.assertTrue(GeneratorSignal.read(world, pos, null) == null, "Accepted null side");
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            h.assertTrue(GeneratorSignal.read(world, pos, Direction.UP) == null, "Accepted removed " + id);
        }
        h.succeed();
    }
}
