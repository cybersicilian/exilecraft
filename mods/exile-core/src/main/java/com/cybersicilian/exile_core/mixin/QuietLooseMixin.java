package com.cybersicilian.exile_core.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Projectile.class)
abstract class QuietLooseMixin {
    @WrapWithCondition(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/projectile/Projectile;gameEvent(Lnet/minecraft/core/Holder;Lnet/minecraft/world/entity/Entity;)V"))
    private boolean exile$launch(Projectile arrow, Holder<GameEvent> event, Entity owner) {
        return !arrow.getTags().contains("exile_quiet_loose") && !arrow.getTags().contains("exile_quiet_cast");
    }

    @WrapWithCondition(method = "onHit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;gameEvent(Lnet/minecraft/core/Holder;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/gameevent/GameEvent$Context;)V"))
    private boolean exile$strike(Level level, Holder<GameEvent> event, Vec3 point, GameEvent.Context context) {
        var tags = ((Projectile) (Object) this).getTags();
        return !tags.contains("exile_quiet_loose") && !tags.contains("exile_quiet_cast");
    }

    @WrapWithCondition(method = "onHit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;gameEvent(Lnet/minecraft/core/Holder;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/gameevent/GameEvent$Context;)V"))
    private boolean exile$land(Level level, Holder<GameEvent> event, BlockPos pos, GameEvent.Context context) {
        var tags = ((Projectile) (Object) this).getTags();
        return !tags.contains("exile_quiet_loose") && !tags.contains("exile_quiet_cast");
    }
}
