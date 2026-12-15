package com.cybersicilian.exile_core.compat.drill;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.drill.DrillBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The carbide drill head (#3295) on a real Create mechanical drill: a plain drill bites stone and refuses obsidian
 * ({@code #exile_core:drill/carbide}); fitted, it bites obsidian too and saves the head with its own data; with the
 * head taken off it refuses again. The wrench use and the contraption case are play-checked. Registered by
 * {@code CreateCompat}.
 */
@PrefixGameTestTemplate(false)
public final class CarbideHeadGameTest {
    private CarbideHeadGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core")
    public static void aCarbideHeadBitesWhatAPlainDrillRefuses(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at, AllBlocks.MECHANICAL_DRILL.getDefaultState());
        if (!(h.getBlockEntity(at) instanceof DrillBlockEntity drill)) throw new GameTestAssertException("no mechanical drill entity");
        BlockState stone = Blocks.STONE.defaultBlockState(), obsidian = Blocks.OBSIDIAN.defaultBlockState();
        h.assertTrue(obsidian.is(CarbideHeads.CARBIDE_ONLY), "obsidian is in #exile_core:drill/carbide");
        h.assertTrue(drill.canBreak(stone, 1.5f), "a plain drill bites stone");
        h.assertFalse(drill.canBreak(obsidian, 50f), "a plain drill refuses obsidian");
        h.assertFalse(CarbideHeads.fitted(drill), "a new drill has no carbide head");

        h.assertTrue(CarbideHeads.fit(drill, true), "the head is fitted");
        h.assertFalse(CarbideHeads.fit(drill, true), "a fitted drill takes no second head");
        h.assertTrue(drill.canBreak(obsidian, 50f), "a carbide head bites obsidian");
        h.assertTrue(drill.canBreak(stone, 1.5f), "and still bites stone");
        CompoundTag saved = drill.saveWithoutMetadata(h.getLevel().registryAccess());
        h.assertTrue(saved.getBoolean(CarbideHeads.KEY), "the head is saved with the drill");

        h.assertTrue(CarbideHeads.fit(drill, false), "the head comes off");
        h.assertFalse(drill.canBreak(obsidian, 50f), "without it the drill refuses obsidian again");
        h.succeed();
    }
}
