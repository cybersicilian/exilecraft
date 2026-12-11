package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile_wilderness.world.WildFeatures;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/**
 * A placed feature's ring hold: {@code {"type": "exile_wilderness:ring", "from": "settling"}} places only in that ring
 * or farther out (#503's microbiomes; any feature may use it). Off the ring layout (other dimensions, flat test worlds)
 * nothing is held back.
 */
public final class RingFilter extends PlacementFilter {
    public static final MapCodec<RingFilter> CODEC =
            Codec.STRING.fieldOf("from").xmap(RingFilter::new, f -> f.from);

    private final String from;

    public RingFilter(String from) {
        this.from = from;
    }

    /** The ring it places from (the atlas's theodolite layer reads it, #1790). */
    public String from() {
        return from;
    }

    @Override
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        return !(context.generator().getBiomeSource() instanceof RingBiomeSource source) || source.layout() == null
                || source.layout().atOrBeyond(from, pos.getX(), pos.getZ());
    }

    @Override
    public PlacementModifierType<?> type() {
        return WildFeatures.RING_FILTER.get();
    }
}
