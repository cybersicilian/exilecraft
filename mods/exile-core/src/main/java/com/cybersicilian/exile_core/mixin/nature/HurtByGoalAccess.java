package com.cybersicilian.exile_core.mixin.nature;

import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whether a hurt mob calls its own kind, for the Bestiary's traits. */
@Mixin(HurtByTargetGoal.class)
public interface HurtByGoalAccess {
    @Accessor("alertSameType")
    boolean exile$callsItsKind();
}
