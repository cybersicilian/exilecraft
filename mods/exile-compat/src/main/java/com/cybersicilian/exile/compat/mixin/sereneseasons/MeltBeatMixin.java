package com.cybersicilian.exile.compat.mixin.sereneseasons;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * To melt snow and ice, Serene Seasons lists every loaded chunk every tick and asks which are near a player (2.0% of
 * the server thread, 17 Dec 2026). It now does so every {@link #EVERY}th tick with that many times the rolls, so snow
 * goes at the same rate.
 */
@Pseudo
@Mixin(targets = "sereneseasons.season.RandomUpdateHandler", remap = false)
public abstract class MeltBeatMixin {
    @Unique private static final int EVERY = 8;

    @ModifyExpressionValue(method = "onWorldTick", at = @At(value = "INVOKE",
            target = "Lsereneseasons/config/SeasonsConfig$SeasonProperties;meltRolls()I"), remap = false)
    private static int exile_compat$onBeat(int rolls) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return rolls;
        return server.getTickCount() % EVERY == 0 ? rolls * EVERY : 0;
    }
}
