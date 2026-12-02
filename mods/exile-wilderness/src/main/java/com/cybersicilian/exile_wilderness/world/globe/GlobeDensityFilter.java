package com.cybersicilian.exile_wilderness.world.globe;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/**
 * {@code {"type": "exile_wilderness:globe_density"}}: keeps a placement with probability
 * {@link GlobeMap#areaScale} where it stands, drawn from the placement's own random, so a counted feature stands as
 * thick per area of ball from the Wake to the Outlands (#1617). Put it on scattered counted features (the named
 * landforms), right after their rarity filter; never on per-block decoration (trees, ores, boulders, grass). In a
 * dimension that is no sphere's map every placement stays.
 */
public final class GlobeDensityFilter extends PlacementFilter {
    public static final GlobeDensityFilter INSTANCE = new GlobeDensityFilter();
    public static final MapCodec<GlobeDensityFilter> CODEC = MapCodec.unit(INSTANCE);

    private GlobeDensityFilter() {
    }

    @Override
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        double chance = GlobeDensity.keepChance(pos.getX(), pos.getZ(), Globes.radius(context.getLevel().getLevel().dimension()));
        return chance >= 1 || random.nextFloat() < chance;
    }

    @Override
    public PlacementModifierType<?> type() {
        return Globes.DENSITY.get();
    }
}
