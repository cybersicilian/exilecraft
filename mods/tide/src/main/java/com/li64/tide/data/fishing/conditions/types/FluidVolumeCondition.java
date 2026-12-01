package com.li64.tide.data.fishing.conditions.types;

import com.li64.tide.data.fishing.FishingContext;
import com.li64.tide.data.fishing.conditions.FishingCondition;
import com.li64.tide.data.fishing.conditions.FishingConditionType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * Friendsgiving fork (FORK.md, change 11): the body of fluid under the bobber is big enough. Counts the blocks of the
 * bobber's own fluid in the box {@code radius} out on each side and {@code depth} down from the bobber's block, and
 * holds once {@code min} are found: a tiny pond is not a lake. Asked when a bite is picked, never per tick.
 */
public class FluidVolumeCondition extends FishingCondition {
    public static final MapCodec<FluidVolumeCondition> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.INT.fieldOf("min").forGetter(FluidVolumeCondition::min),
            Codec.intRange(0, 8).optionalFieldOf("radius", 4).forGetter(FluidVolumeCondition::radius),
            Codec.intRange(1, 16).optionalFieldOf("depth", 6).forGetter(FluidVolumeCondition::depth)
    ).apply(instance, FluidVolumeCondition::new));

    private final int min, radius, depth;

    public FluidVolumeCondition(int min, int radius, int depth) {
        this.min = min;
        this.radius = radius;
        this.depth = depth;
    }

    public int min() {
        return min;
    }

    public int radius() {
        return radius;
    }

    public int depth() {
        return depth;
    }

    @Override
    public FishingConditionType<?> type() {
        return FishingConditionType.FLUID_VOLUME;
    }

    @Override
    public boolean test(FishingContext context) {
        BlockPos at = context.blockPos();
        Fluid fluid = context.level().getFluidState(at).getType();
        if (fluid.isSame(Fluids.EMPTY)) return false;
        int found = 0;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-radius, 1 - depth, -radius), at.offset(radius, 0, radius))) {
            if (context.level().getFluidState(p).getType().isSame(fluid) && ++found >= min) return true;
        }
        return false;
    }
}
