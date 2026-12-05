package com.cybersicilian.exile_core.mixin.nature;

import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What a mob runs from, for the Bestiary's predators and prey. */
@Mixin(AvoidEntityGoal.class)
public interface AvoidGoalAccess {
    @Accessor("avoidClass")
    Class<? extends LivingEntity> exile$feared();

    @Accessor("avoidPredicate")
    Predicate<LivingEntity> exile$selector();
}
