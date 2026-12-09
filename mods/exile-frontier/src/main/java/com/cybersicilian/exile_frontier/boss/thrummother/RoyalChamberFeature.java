package com.cybersicilian.exile_frontier.boss.thrummother;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * The Royal Chamber as a world feature (#2580): a comb mound in jungle climates (the Verdigris Wilds is one), rare
 * ({@code placed_feature/royal_chamber.json}). It is built at the middle of its chunk so all of it falls in the
 * chunks a feature may write (radius 19 from the middle reaches 11 blocks into each neighbour), its floor at the
 * ground's height there, and not on water. It stands alone until the Waxen Hollow is built round it (#53).
 */
public final class RoyalChamberFeature extends Feature<NoneFeatureConfiguration> {
    public RoyalChamberFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        int x = (ctx.origin().getX() & ~15) + 8, z = (ctx.origin().getZ() & ~15) + 8;
        int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        BlockPos c = new BlockPos(x, y, z);
        if (y <= level.getMinBuildHeight() + RoyalChamber.R || !level.getFluidState(c).isEmpty()
                || !level.getFluidState(c.below()).isEmpty()) {
            return false;
        }
        RoyalChamber.build(level, c);
        return true;
    }
}
