package com.cybersicilian.exile_wilderness.world.globe;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A burrow in the overworld's Outlands ({@link Burrows}), with its nest's spawners. Its placed feature
 * ({@code exile_wilderness:burrow}) puts it on dry land from the Outlands ring out, about one per 1,500 chunks of ball;
 * the biome modifier adds it to every overworld biome, so it does nothing in the hive, whose biomes are the
 * overworld's: the hive's burrows are dug as they are first reached.
 */
public final class BurrowFeature extends Feature<NoneFeatureConfiguration> {
    public BurrowFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos top = context.origin();
        if (!level.getLevel().dimension().equals(Level.OVERWORLD)
                || !Burrows.fits(level, top, Heightmap.Types.WORLD_SURFACE_WG)) {
            return false;
        }
        Burrows.dig(level, top, true, Heightmap.Types.WORLD_SURFACE_WG, Block.UPDATE_CLIENTS);
        BurrowIndex.dug(top); // a guide can sell the way to it (#2764)
        return true;
    }
}
