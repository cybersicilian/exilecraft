package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A strike hatches a Tremorzilla egg in range (#3412). Without Alex's Caves it passes as skipped. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HbmEggGameTest {
    private HbmEggGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aStrikeHatchesATremorzillaEgg(GameTestHelper h) {
        if (!ModList.get().isLoaded("alexscaves")) {
            h.succeed();
            return;
        }
        BlockPos egg = new BlockPos(2, 2, 2);
        h.setBlock(egg.below(), Blocks.STONE);
        h.setBlock(egg, BuiltInRegistries.BLOCK.get(HbmEggs.EGG));
        EntityType<?> tremorzilla = BuiltInRegistries.ENTITY_TYPE.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("alexscaves", "tremorzilla"));
        h.assertTrue(HbmEggs.hatch(h.getLevel(), h.absolutePos(new BlockPos(2, 2, 1)), 4) == 1,
                "one egg hatches within the strike");
        h.assertBlockNotPresent(BuiltInRegistries.BLOCK.get(HbmEggs.EGG), egg);
        h.assertEntityPresent(tremorzilla);
        h.killAllEntities();
        h.succeed();
    }
}
