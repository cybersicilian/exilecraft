package com.cybersicilian.exile.compat.mixin.enhancedcelestials;

import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Enhanced Celestials' spawn hooks ask which lunar event is on per chunk, per mob category and per spawn attempt, and
 * every ask scans the whole year's schedule (3.4-6.2% of the integrated server's tick in the 30 Nov and 1 Dec runs).
 * On the server thread the answer is now kept for the tick; an event that starts or a command that sets one is seen
 * at most a tick later (FPS pass, 4 Dec). The client's forecasts are left alone.
 */
@Pseudo
@Mixin(targets = "dev.corgitaco.enhancedcelestials2core.api.lunarevent.LunarForecast", remap = false)
public abstract class LunarEventMemoMixin {
    @Unique
    private int exile_compat$tick = Integer.MIN_VALUE;
    @Unique
    private Holder<?> exile_compat$event;

    @Inject(method = "currentLunarEventOrDefault()Lnet/minecraft/core/Holder;", at = @At("HEAD"), cancellable = true,
            remap = false)
    private void exile_compat$kept(CallbackInfoReturnable<Holder<?>> cir) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (exile_compat$event != null && server != null && exile_compat$tick == server.getTickCount() && server.isSameThread()) {
            cir.setReturnValue(exile_compat$event);
        }
    }

    @Inject(method = "currentLunarEventOrDefault()Lnet/minecraft/core/Holder;", at = @At("RETURN"), remap = false)
    private void exile_compat$keep(CallbackInfoReturnable<Holder<?>> cir) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isSameThread()) {
            exile_compat$event = cir.getReturnValue();
            exile_compat$tick = server.getTickCount();
        }
    }
}
