package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Blocks world generation never places (Ian 2026-12-08: no monster spawners in any structure). Every block a structure
 * or feature writes during generation, from any mod, passes {@link #filter} ({@code mixin.world.NeverGeneratesMixin}
 * on {@code WorldGenRegion#setBlock}): one in {@code #exile_core:never_generates} becomes air. Code that fills a
 * spawner's mob after placing it (vanilla's dungeons, mineshafts, fortresses and stronghold, YUNG's rooms) checks
 * {@code instanceof SpawnerBlockEntity}, finds none and skips it. Blocks placed after generation (commands, players)
 * are untouched.
 */
public final class NeverGenerates {
    public static final TagKey<Block> TAG = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "never_generates"));
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private NeverGenerates() {}

    /** The state generation places in place of {@code state}: air when the tag names it, else unchanged. */
    public static BlockState filter(BlockState state) {
        return state.hasBlockEntity() && state.is(TAG) ? AIR : state;
    }
}
