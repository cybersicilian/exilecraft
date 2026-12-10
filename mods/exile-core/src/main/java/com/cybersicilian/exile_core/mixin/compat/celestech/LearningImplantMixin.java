package com.cybersicilian.exile_core.mixin.compat.celestech;

import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The learning implant no longer touches vanilla XP, which the pack does without (#939): Core's
 * {@code CelestechImplants} turns it into a skill XP multiplier instead. Named by string, applied only with CelesTech
 * loaded ({@code CompatMixinPlugin}).
 */
@Mixin(targets = "com.crist.celestech.implantes.EventosCuerpo", remap = false)
abstract class LearningImplantMixin {
    @Inject(method = "experiencia", at = @At("HEAD"), cancellable = true, require = 0)
    private static void exile$noVanillaXp(PlayerXpEvent.XpChange event, CallbackInfo ci) {
        ci.cancel();
    }
}
