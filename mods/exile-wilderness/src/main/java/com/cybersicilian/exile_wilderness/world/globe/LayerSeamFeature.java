package com.cybersicilian.exile_wilderness.world.globe;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import org.jetbrains.annotations.Nullable;

/**
 * Turns a layer's bedrock floor and roof into seams wherever they open onto another layer (#1574): the whole chunk,
 * once per chunk, in the last decoration step. Works whatever laid the bedrock (the Undergarden's own noise, vanilla's or
 * Amplified Nether's), since it only swaps bedrock it finds in the band. Placed by a biome modifier on the globe's
 * dimensions, and replayed into land generated before it by the world update {@code globe_seams}.
 */
public final class LayerSeamFeature extends Feature<NoneFeatureConfiguration> {
    public LayerSeamFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        ResourceKey<Level> dimension = level.getLevel().dimension();
        Block floor = GlobeLayers.floorSeam(dimension);
        Block roof = GlobeLayers.roofSeam(dimension);
        if (floor == null && roof == null) {
            return false;
        }
        ChunkPos chunk = new ChunkPos(context.origin());
        int bottom = level.getMinBuildHeight();
        int top = GlobeLayers.roofTop(context.chunkGenerator(), level);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        boolean changed = false;
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                changed |= swap(level, at, x, z, bottom, bottom + GlobeLayers.BAND - 1, floor);
                changed |= swap(level, at, x, z, top - GlobeLayers.BAND + 1, top, roof);
            }
        }
        return changed;
    }

    private static boolean swap(WorldGenLevel level, BlockPos.MutableBlockPos at, int x, int z, int from, int to,
            @Nullable Block seam) {
        if (seam == null) {
            return false;
        }
        boolean changed = false;
        for (int y = from; y <= to; y++) {
            at.set(x, y, z);
            if (level.getBlockState(at).is(Blocks.BEDROCK)
                    || (seam == com.cybersicilian.exile_wilderness.block.SeamBlocks.HIVE_SEAM.get()
                    && level.getBlockState(at).is(com.cybersicilian.exile_wilderness.block.SeamBlocks.MANTLE_SEAM.get()))) {
                level.setBlock(at, seam.defaultBlockState(), Block.UPDATE_CLIENTS);
                changed = true;
            }
        }
        return changed;
    }
}
