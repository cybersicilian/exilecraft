package com.cybersicilian.exile.compat.mixin.thesift;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The Sift reads every block each living thing stands in, every tick, in every dimension, to see whether it touches
 * ichor (1.8% of the server thread, 17 Dec 2026). One that wasn't touching it last time now looks every
 * {@link #BEAT} ticks; one that was looks every tick, so the damage and the healing keep their timing once begun.
 */
@Pseudo
@Mixin(targets = "mielon.thesift.fluid.IchorRegeneration", remap = false)
public abstract class IchorTouchBeatMixin {
    /** Ticks between looks for a creature out of the ichor: wading in is felt within a fifth of a second. */
    @Unique private static final int BEAT = 4;
    @Unique private boolean exile_compat$touched;

    @WrapOperation(method = "tick", remap = false, require = 0, at = @At(value = "INVOKE", remap = false,
            target = "Lmielon/thesift/fluid/IchorRegeneration;isTouching(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean exile_compat$onBeat(LivingEntity entity, Operation<Boolean> touching) {
        if (!exile_compat$touched && Math.floorMod(entity.tickCount + entity.getId(), BEAT) != 0) return false;
        return exile_compat$touched = touching.call(entity);
    }
}
