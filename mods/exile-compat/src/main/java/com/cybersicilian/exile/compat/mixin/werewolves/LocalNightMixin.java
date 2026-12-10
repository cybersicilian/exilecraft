package com.cybersicilian.exile.compat.mixin.werewolves;

import com.cybersicilian.exile.compat.afflictions.LocalNight;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Werewolves' night and full moon by the local sun ({@link LocalNight}, #3057): its {@code Helper.isNight} and
 * {@code Helper.isFullMoon} read {@code Level.getDayTime()}, the world clock, so a werewolf turned by the clock at
 * the world's origin wherever it stood. Every caller (the player's turn, the form action, werewolf mobs, villagers
 * turning) asks inside a player or entity tick, where the place is set, or on the client, where the camera is.
 */
@Pseudo
@Mixin(targets = "de.teamlapen.werewolves.util.Helper", remap = false)
public abstract class LocalNightMixin {
    @Inject(method = "isNight(Lnet/minecraft/world/level/Level;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private static void exile_compat$localNight(Level level, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(LocalNight.night(level));
    }

    @Inject(method = "isFullMoon(Lnet/minecraft/world/level/Level;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private static void exile_compat$localFullMoon(Level level, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(LocalNight.fullMoon(level));
    }
}
