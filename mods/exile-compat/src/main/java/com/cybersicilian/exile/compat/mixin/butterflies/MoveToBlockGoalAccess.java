package com.cybersicilian.exile.compat.mixin.butterflies;

import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The countdown before a {@link MoveToBlockGoal} searches for a block again ({@code RestSearchDelayMixin}). */
@Mixin(value = MoveToBlockGoal.class, remap = false)
public interface MoveToBlockGoalAccess {
    @Accessor(value = "nextStartTick", remap = false)
    int exile_compat$nextStartTick();
}
