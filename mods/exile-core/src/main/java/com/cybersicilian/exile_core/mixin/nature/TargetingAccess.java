package com.cybersicilian.exile_core.mixin.nature;

import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Which creatures a target goal will take (null: any), for the Bestiary's predators and prey. */
@Mixin(TargetingConditions.class)
public interface TargetingAccess {
    @Accessor("selector")
    Predicate<LivingEntity> exile$selector();
}
