package com.cybersicilian.exile_core.mixin;

import net.minecraft.world.entity.monster.PatrollingMonster;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PatrollingMonster.class)
public interface PatrolAccess {
    @Invoker("isPatrolling")
    boolean exile$isPatrolling();
}
