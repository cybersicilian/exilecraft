package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_wilderness.block.sea.SeaFarmBlocks;
import com.cybersicilian.exile_wilderness.block.sea.TidewaterBlock;
import com.cybersicilian.exile_wilderness.block.sea.Tides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Lays {@link TidewaterBlock tidewater} over a chunk of Tidal Flats: on every level column of ground within a block of
 * the sea's surface, so the tide has somewhere to come in. One column in four starts with something buried in it.
 */
public final class TideFlatFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceKey<Biome> FLATS = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("exile_wilderness", "tidal_flats"));

    public TideFlatFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        int sea = level.getSeaLevel();
        int x0 = ctx.origin().getX() & ~15, z0 = ctx.origin().getZ() & ~15;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        boolean laid = false;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x0 + x, z0 + z);
                at.set(x0 + x, y, z0 + z);
                if (y < sea || y > sea + 1 || !level.isEmptyBlock(at) || !level.getBiome(at).is(FLATS)) {
                    continue;
                }
                BlockPos below = at.below();
                BlockState ground = level.getBlockState(below);
                if (!ground.getFluidState().isEmpty() || !ground.isFaceSturdy(level, below, Direction.UP)) {
                    continue;
                }
                level.setBlock(at, SeaFarmBlocks.TIDEWATER.get().defaultBlockState().setValue(TidewaterBlock.TIDE, Tides.MID)
                        .setValue(TidewaterBlock.SHELLFISH, ctx.random().nextInt(4) == 0), 2);
                laid = true;
            }
        }
        return laid;
    }
}
