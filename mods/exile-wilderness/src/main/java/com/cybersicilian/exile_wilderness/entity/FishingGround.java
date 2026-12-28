package com.cybersicilian.exile_wilderness.entity;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;

/**
 * Where the fishing is good (#1777): the waters of a biome whose Frontier region has at least four fish of its own
 * ({@code tools/fishing/frontier_waters.json}), or a local water with a catch of its own (a crater lake, a karst
 * sinkhole), told by the bed round it as its fish entries do. A heron by the water is the sign of one.
 */
public final class FishingGround {
    public static final TagKey<Biome> GOOD = TagKey.create(Registries.BIOME, ExileWilderness.id("good_fishing"));
    public static final TagKey<Block> LOCAL_WATERS = TagKey.create(Registries.BLOCK, ExileWilderness.id("fishing/local_waters"));
    private static final int BED = 4;

    private FishingGround() {}

    /** Whether the water at {@code water} has a better catch than plain water. */
    public static boolean good(LevelReader level, BlockPos water) {
        if (!level.getFluidState(water).is(net.minecraft.tags.FluidTags.WATER)) return false;
        if (level.getBiome(water).is(GOOD)) return true;
        BlockPos min = water.offset(-BED, -BED, -BED), max = water.offset(BED, 0, BED);
        if (!TargetBlocks.mayContain(level, min, max, state -> state.is(LOCAL_WATERS))) return false;
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            if (level.hasChunkAt(p) && level.getBlockState(p).is(LOCAL_WATERS)) return true;
        }
        return false;
    }

    /** Good water within {@code r} blocks of {@code pos}, at its level or just below. */
    public static boolean near(LevelReader level, BlockPos pos, int r) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-r, -2, -r), pos.offset(r, 0, r))) {
            if (level.hasChunkAt(p) && level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) return good(level, p.immutable());
        }
        return false;
    }
}
