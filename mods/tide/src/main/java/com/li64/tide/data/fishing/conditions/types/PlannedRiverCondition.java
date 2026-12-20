package com.li64.tide.data.fishing.conditions.types;

import com.li64.tide.compat.CatchGates;
import com.li64.tide.data.fishing.FishingContext;
import com.li64.tide.data.fishing.conditions.FishingCondition;
import com.li64.tide.data.fishing.conditions.FishingConditionType;
import com.mojang.serialization.MapCodec;
import net.minecraft.tags.FluidTags;

/** Exilecraft fork (FORK.md, change 23): water identified by an external river planner. */
public class PlannedRiverCondition extends FishingCondition {
    public static final MapCodec<PlannedRiverCondition> CODEC = MapCodec.unit(PlannedRiverCondition::new);

    @Override
    public FishingConditionType<?> type() { return FishingConditionType.PLANNED_RIVER; }

    @Override
    public boolean test(FishingContext context) {
        return context.level().getFluidState(context.blockPos()).is(FluidTags.WATER)
                && CatchGates.riverWater(context.level(), context.blockPos());
    }
}
