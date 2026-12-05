package com.cybersicilian.exile_core.mixin.nature;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What a mob hunts, for the Bestiary's predators and prey: the kind of creature, and which of that kind. */
@Mixin(NearestAttackableTargetGoal.class)
public interface TargetGoalAccess {
    @Accessor("targetType")
    Class<? extends LivingEntity> exile$prey();

    @Accessor("targetConditions")
    TargetingConditions exile$conditions();
}
