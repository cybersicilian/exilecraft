package com.cybersicilian.exile.compat.mixin;

import com.bawnorton.mixinsquared.TargetHandler;
import com.cybersicilian.exile.compat.PortalCollision;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Inside Sable's {@code collide} redirect, Sable first resolves sub-level collision and then calls vanilla
 * {@code collide} on what is left. This wraps that inner call with Immersive Portals' portal collision, so an entity
 * gets both: sub-levels (ships, contraptions) first, then portal-aware block collision. Priority above Sable's 1100 so
 * its handler is already merged into {@code Entity}.
 */
@Mixin(value = Entity.class, priority = 1500)
abstract class SableCollidePortalMixin {
    @TargetHandler(mixin = "dev.ryanhcode.sable.mixin.entity.entity_sublevel_collision.EntityMixin", name = "sable$collideRedirect")
    @WrapOperation(
            method = "@MixinSquared:Handler",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 exile_compat$portalCollide(Entity entity, Vec3 move, Operation<Vec3> original) {
        return PortalCollision.collide(entity, move, remaining -> original.call(entity, remaining));
    }
}
