package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LumberStationTableGameTest {
    private LumberStationTableGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "lumber_station_table")
    public static void timberStationAcceptsStumpVariants(GameTestHelper h) {
        var oak = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:oak_crafting_stump"))
                .orElseThrow(() -> new AssertionError("oak stump missing"));
        var spruce = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:spruce_crafting_stump"))
                .orElseThrow(() -> new AssertionError("spruce stump missing"));
        h.assertTrue(SawStations.timberTable(oak.defaultBlockState()), "oak output rejected");
        h.assertTrue(SawStations.timberTable(spruce.defaultBlockState()), "tagged spruce output rejected");
        h.assertFalse(SawStations.timberTable(Blocks.STONE.defaultBlockState()), "unrelated block accepted");
        h.succeed();
    }
}
