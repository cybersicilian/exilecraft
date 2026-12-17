package com.cybersicilian.exile.compat.mixin.enhancedcelestials;

import java.lang.ref.WeakReference;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Enhanced Celestials finds a level's forecast through Data Anchor's registry for every chunk and mob category the
 * spawner asks about (2.1% of the server thread, 17 Dec 2026). The server thread now keeps the last level's answer for
 * the tick. Only a found forecast is kept, and the level only weakly.
 */
@Pseudo
@Mixin(targets = "dev.corgitaco.enhancedcelestials2core.EnhancedCelestials", remap = false)
public abstract class ForecastLookupMixin {
    @Unique private static WeakReference<Level> exile_compat$level = new WeakReference<>(null);
    @Unique private static int exile_compat$tick;
    @Unique private static Optional<?> exile_compat$forecast = Optional.empty();

    @Inject(method = "lunarForecastWorldData", at = @At("HEAD"), cancellable = true, remap = false)
    private static void exile_compat$kept(Level level, CallbackInfoReturnable<Optional<?>> cir) {
        if (level instanceof ServerLevel server && server.getServer().isSameThread()
                && exile_compat$tick == server.getServer().getTickCount() && exile_compat$level.get() == level) {
            cir.setReturnValue(exile_compat$forecast);
        }
    }

    @Inject(method = "lunarForecastWorldData", at = @At("RETURN"), remap = false)
    private static void exile_compat$keep(Level level, CallbackInfoReturnable<Optional<?>> cir) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return;
        Optional<?> found = cir.getReturnValue();
        if (found == null || found.isEmpty()) return;
        if (exile_compat$level.get() != level) exile_compat$level = new WeakReference<>(level);
        exile_compat$forecast = found;
        exile_compat$tick = server.getServer().getTickCount();
    }
}
