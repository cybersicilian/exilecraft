package com.cybersicilian.exile.compat.mixin.ironsspellbooks;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.lang.ref.WeakReference;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/**
 * Iron's Spells 'n Spellbooks asks "is the viewer wearing the invisibility ring?" from {@code Entity.isInvisibleTo},
 * which the renderer calls for every entity in view every frame, and each answer walks the viewer's whole Curios
 * inventory ({@code findFirstCurio}, a cache key string per slot): 1.8% of the render thread's allocation in the 1 Dec
 * perf tour. On the client each curio item keeps its last answer for the rest of that entity's tick (equipment only
 * changes on a tick, from the server), so a frame asks Curios once per item. One slot per item, the last entity asked,
 * which in play is nearly always the local player; a weak reference so a left world is never held. The integrated
 * server's calls are not cached. As {@code superbwarfare.ParachuteOpenCacheMixin} does for Superb Warfare's parachute.
 */
@Pseudo
@Mixin(targets = "io.redspace.ironsspellbooks.item.curios.CurioBaseItem", remap = false)
public abstract class CurioEquippedCacheMixin {
    @Unique
    private WeakReference<LivingEntity> exile_compat$entity;
    @Unique
    private int exile_compat$tick;
    @Unique
    private boolean exile_compat$equipped;

    @WrapMethod(method = "isEquippedBy", remap = false)
    private boolean exile_compat$cached(LivingEntity entity, Operation<Boolean> original) {
        if (entity == null || !entity.level().isClientSide()) return original.call(entity);
        if (exile_compat$entity != null && exile_compat$entity.get() == entity && exile_compat$tick == entity.tickCount) {
            return exile_compat$equipped;
        }
        boolean equipped = original.call(entity);
        if (exile_compat$entity == null || exile_compat$entity.get() != entity) exile_compat$entity = new WeakReference<>(entity);
        exile_compat$tick = entity.tickCount;
        exile_compat$equipped = equipped;
        return equipped;
    }
}
