package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.TreeFellPerks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.dtteam.dynamictrees.entity.animation.FalloverAnimationHandler", remap = false)
abstract class TreeImpactMixin {
    @WrapOperation(method = "testCollision", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;noCollision(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z"))
    private boolean exile$hit(Level level, Entity tree, AABB box, Operation<Boolean> collision) {
        boolean clear = collision.call(level, tree, box);
        if (!clear && !level.isClientSide) TreeFellPerks.strike(tree, box);
        return clear;
    }
}
