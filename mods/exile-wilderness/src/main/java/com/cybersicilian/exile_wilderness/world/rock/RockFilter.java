package com.cybersicilian.exile_wilderness.world.rock;

import com.cybersicilian.exile_wilderness.world.WildFeatures;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/**
 * Holds a placed feature to regions of some rocks (#1775): {@code {"type": "exile_wilderness:country_rock", "rocks":
 * ["minecraft:granite"]}}. Off the ring layout, or with no country rock in it, nothing is held back.
 */
public final class RockFilter extends PlacementFilter {
    public static final MapCodec<RockFilter> CODEC =
            ResourceLocation.CODEC.listOf().fieldOf("rocks").xmap(RockFilter::new, f -> f.rocks);

    private final List<ResourceLocation> rocks;

    public RockFilter(List<ResourceLocation> rocks) {
        this.rocks = List.copyOf(rocks);
    }

    /** The rocks it holds the feature to (the atlas's theodolite layer reads them, #1790). */
    public List<ResourceLocation> rocks() {
        return rocks;
    }

    @Override
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        if (!(context.generator().getBiomeSource() instanceof RingBiomeSource source) || source.layout() == null
                || !source.layout().rock().on()) {
            return true;
        }
        var layout = source.layout();
        return rocks.contains(layout.rock().of(layout, layout.cellAt(pos.getX(), pos.getZ())).id());
    }

    @Override
    public PlacementModifierType<?> type() {
        return WildFeatures.ROCK_FILTER.get();
    }
}
