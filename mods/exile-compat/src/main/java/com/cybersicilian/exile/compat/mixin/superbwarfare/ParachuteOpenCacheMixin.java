package com.cybersicilian.exile.compat.mixin.superbwarfare;

import java.lang.ref.WeakReference;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Superb Warfare asks "is this entity's parachute open?" from its {@code LocalPlayer.isCrouching} hook and its parachute
 * renderer, many times a frame, and every answer walks the entity's whole Curios inventory ({@code findFirstCurio}):
 * about 1.6% of the render thread in the 30 Nov smoothness run. On the client the answer is kept for the rest of the
 * entity's tick (the open flag only changes on a tick, from the server). One slot, the last entity asked, which in
 * play is nearly always the local player; a weak reference so a left world is never held. The integrated server's
 * calls are not cached.
 */
@Pseudo
@Mixin(targets = "com.atsuishio.superbwarfare.item.curio.ParachuteItem$Companion", remap = false)
public abstract class ParachuteOpenCacheMixin {
    @Unique
    private static WeakReference<LivingEntity> exile_compat$entity = new WeakReference<>(null);
    @Unique
    private static int exile_compat$tick = Integer.MIN_VALUE;
    @Unique
    private static boolean exile_compat$open;

    @Inject(method = "isParachuteOpen", remap = false, cancellable = true, at = @At("HEAD"))
    private void exile_compat$cached(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity != null && entity.level().isClientSide() && exile_compat$entity.get() == entity
                && exile_compat$tick == entity.tickCount) {
            cir.setReturnValue(exile_compat$open);
        }
    }

    @Inject(method = "isParachuteOpen", remap = false, at = @At("RETURN"))
    private void exile_compat$remember(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity == null || !entity.level().isClientSide()) return;
        if (exile_compat$entity.get() != entity) exile_compat$entity = new WeakReference<>(entity);
        exile_compat$tick = entity.tickCount;
        exile_compat$open = cir.getReturnValueZ();
    }
}
