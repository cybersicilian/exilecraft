package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.KeystoneHerbBlock.Bloom;
import com.cybersicilian.exile_core.alchemy.KeystoneHerbBlock.Herb;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1310: keystone herbs open only at their moment, a picked flower gives its bloom, and coaxing opens one now. #2190: the
 * dirt herbs grow in planters and flower boxes.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class KeystoneHerbGameTest {
    private static final BlockPos HERB = new BlockPos(2, 2, 2);

    private KeystoneHerbGameTest() {}

    private static BlockPos plant(GameTestHelper h, Herb herb) {
        h.setBlock(HERB.below(), Blocks.GRASS_BLOCK);
        h.setBlock(HERB, AlchemyRegistry.HERBS.get(herb).get());
        return h.absolutePos(HERB);
    }

    private static Bloom bloom(GameTestHelper h) { return h.getBlockState(HERB).getValue(KeystoneHerbBlock.BLOOM); }

    @GameTest(template = "empty")
    public static void herbsBloomOnlyOnTheirMoment(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        long time = level.getDayTime();
        BlockPos at = plant(h, Herb.NIGHTLACE);
        try {
            level.setDayTime(6_000);
            h.assertTrue(KeystoneHerbBlock.refresh(level, at) == Bloom.BUD, "nightlace stays in bud at noon");
            h.assertFalse(KeystoneHerbBlock.pick(level, at), "a bud gives no bloom");
            level.setDayTime(18_000);
            h.assertTrue(KeystoneHerbBlock.refresh(level, at) == Bloom.OPEN, "nightlace opens at midnight");
            h.assertTrue(KeystoneHerbBlock.pick(level, at), "an open flower is picked");
            h.assertItemEntityPresent(AlchemyRegistry.HERB_BLOOMS.get(Herb.NIGHTLACE).get(), HERB, 2);
            h.assertTrue(bloom(h) == Bloom.SPENT, "a picked plant is spent");
            h.assertTrue(KeystoneHerbBlock.refresh(level, at) == Bloom.SPENT, "and stays spent the same night");
            level.setDayTime(30_000);   // noon next day: the moment passed
            h.assertTrue(KeystoneHerbBlock.refresh(level, at) == Bloom.BUD, "a spent plant buds again once its moment passes");
        } finally {
            level.setDayTime(time);
        }
        h.succeed();
    }

    /** Planters and flower boxes ({@code #exile_core:herb_planters}, whichever of their mods are loaded) hold a sunwort. */
    @GameTest(template = "empty")
    public static void sunwortGrowsInAPlanter(GameTestHelper h) {
        TagKey<Block> planters = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "herb_planters"));
        Block sunwort = AlchemyRegistry.HERBS.get(Herb.SUNWORT).get();
        int tried = 0;
        for (var holder : BuiltInRegistries.BLOCK.getTagOrEmpty(planters)) {
            h.setBlock(HERB.below(), holder.value());
            h.assertTrue(sunwort.defaultBlockState().canSurvive(h.getLevel(), h.absolutePos(HERB)),
                    "a sunwort grows on " + BuiltInRegistries.BLOCK.getKey(holder.value()));
            tried++;
        }
        h.setBlock(HERB.below(), Blocks.STONE);
        h.assertFalse(sunwort.defaultBlockState().canSurvive(h.getLevel(), h.absolutePos(HERB)), "but not on bare stone");
        ExileCore.LOGGER.info("sunwortGrowsInAPlanter: {} planter kinds loaded", tried);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void coaxOpensAHerbWhateverTheHour(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        long time = level.getDayTime();
        BlockPos at = plant(h, Herb.GRAVEBELL);
        try {
            level.setDayTime(6_000);   // noon: no full moon up
            h.assertTrue(KeystoneHerbBlock.refresh(level, at) == Bloom.BUD, "gravebell is in bud at noon");
            ServerPlayer p = SpellcraftTestKit.caster(h, "keystone-coax");
            AlchemyEffects.applyOne(p, AlchemyTables.effect("coaxing_draught"), 1, AlchemyFinish.stats(List.of(), false), false, false);   // drunk, not thrown
            h.assertTrue(bloom(h) == Bloom.COAXED, "a coaxing draught drunk beside it opens the gravebell");
            h.assertTrue(KeystoneHerbBlock.refresh(level, at) == Bloom.COAXED, "a coaxed flower stays open past its moment");
            h.assertTrue(KeystoneHerbBlock.pick(level, at), "the coaxed flower is picked");
            h.assertItemEntityPresent(AlchemyRegistry.HERB_BLOOMS.get(Herb.GRAVEBELL).get(), HERB, 2);
            h.assertTrue(bloom(h) == Bloom.BUD || bloom(h) == Bloom.SPENT, "picking ends the coaxing");
            h.assertTrue(KeystoneHerbBlock.coax(level, at, 3) == 1, "the coaxing instant opens one herb");
        } finally {
            level.setDayTime(time);
        }
        h.succeed();
    }
}
