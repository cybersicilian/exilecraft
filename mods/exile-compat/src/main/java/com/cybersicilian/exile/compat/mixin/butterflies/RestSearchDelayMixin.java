package com.cybersicilian.exile.compat.mixin.butterflies;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Bok's Butterflies' rest goal zeroes vanilla's search countdown on every call while a butterfly is inactive (at
 * night, in rain), so each resting butterfly scans the whole block box around it for a perch every tick: 8% of the
 * integrated server's tick in the 30 Nov smoothness run, with butterflies 16% in all. The countdown is now capped at
 * {@link #MAX_WAIT} ticks instead of zeroed (the first {@code 0} in {@code canUse} is that write), so a butterfly
 * still looks for a perch within a second of turning in, and one that finds none looks again a second later rather
 * than twenty times a second.
 */
@Pseudo
@Mixin(targets = "com.bokmcdok.butterflies.world.entity.ai.ButterflyRestGoal", remap = false)
public abstract class RestSearchDelayMixin {
    /** The longest a resting butterfly waits between perch searches, in ticks. */
    private static final int MAX_WAIT = 20;

    @ModifyConstant(method = "canUse", remap = false, constant = @Constant(intValue = 0, ordinal = 0))
    private int exile_compat$capWait(int zero) {
        return Math.min(((MoveToBlockGoalAccess) (Object) this).exile_compat$nextStartTick(), MAX_WAIT);
    }
}
