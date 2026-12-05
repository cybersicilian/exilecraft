package com.cybersicilian.exile.compat.mixin.snowundertrees;

import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Snow Under Trees walks every ticking chunk on every tick it rains, asking each whether a player is near enough to
 * spawn, to roll a 1-in-48 chance per random tick for snow under leaves; with Serene Seasons it walks them all again
 * every tick to melt it (4-7% of the integrated server's tick in the 30 Nov and 1 Dec runs). The walks now run every
 * {@link #EVERY} ticks with the odds and rolls raised to match ({@code SnowMeltBatchMixin}), so as much snow falls and
 * melts per second, in batches a fifth of a second apart (FPS pass, 4 Dec).
 */
@Pseudo
@Mixin(targets = "bl4ckscor3.mod.snowundertrees.LevelTickHandler", remap = false)
public abstract class SnowBatchMixin {
    /** Ticks between walks: 48 divides by it, so the odds stay whole. */
    public static final int EVERY = 8;

    @Inject(method = "onWorldTick(Lnet/neoforged/neoforge/event/tick/LevelTickEvent$Pre;)V", at = @At("HEAD"),
            cancellable = true, remap = false)
    private static void exile_compat$placeInBatches(LevelTickEvent.Pre event, CallbackInfo ci) {
        if (event.getLevel().getGameTime() % EVERY != 0) ci.cancel();
    }

    @ModifyConstant(method = "addSnowUnderTrees", constant = @Constant(intValue = 48), remap = false)
    private static int exile_compat$batchOdds(int odds) {
        return odds / EVERY;
    }

    @Inject(method = "onWorldTick(Lnet/neoforged/neoforge/event/tick/LevelTickEvent$Post;)V", at = @At("HEAD"),
            cancellable = true, remap = false)
    private static void exile_compat$meltInBatches(LevelTickEvent.Post event, CallbackInfo ci) {
        if (event.getLevel().getGameTime() % EVERY != EVERY / 2) ci.cancel();
    }
}
