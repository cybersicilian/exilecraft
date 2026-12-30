package com.cybersicilian.exile_core.mixin;

import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Projectile.class)
public interface SpellImpactAccess {
    @Invoker("hitTargetOrDeflectSelf")
    ProjectileDeflection exile$resolve(HitResult hit);
}
