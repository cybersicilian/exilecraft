package com.cybersicilian.exile.compat.mixin.goals;

import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * An animal with something to fear searched the creatures around it every other tick, once for each kind it fears, and
 * the pack's mods add several to each (Mowzie's Mobs alone 2.3% of the server thread, all of them about 3%, 17 Dec
 * 2026). It now looks at every {@link #EVERY}th asking, about twice a second. Running away, once begun, is unchanged.
 */
@Mixin(AvoidEntityGoal.class)
public abstract class AvoidLookBeatMixin {
    /** Askings per look; the goal selector asks every second tick. */
    @Unique private static final int EVERY = 5;
    /** Each goal starts at its own place in the beat, so a herd doesn't look all at once. */
    @Unique private int exile_compat$asked = System.identityHashCode(this) & 0xFFFF;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void exile_compat$onBeat(CallbackInfoReturnable<Boolean> cir) {
        if (++exile_compat$asked % EVERY != 0) cir.setReturnValue(false);
    }
}
