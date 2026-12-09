package com.cybersicilian.exile.compat.mixin.witherreincarnated;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The mob an avoid goal belongs to ({@code AvoidWitherGateMixin}). */
@Mixin(value = AvoidEntityGoal.class, remap = false)
public interface AvoidEntityGoalAccess {
    @Accessor(value = "mob", remap = false)
    PathfinderMob exile_compat$mob();
}
