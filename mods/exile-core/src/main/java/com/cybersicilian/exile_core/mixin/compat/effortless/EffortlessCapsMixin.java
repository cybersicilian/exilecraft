package com.cybersicilian.exile_core.mixin.compat.effortless;

import com.cybersicilian.exile.rules.BuildingCaps;
import com.cybersicilian.exile_core.compat.effortless.EffortlessCaps;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Effortless Building's per-player caps, lowered to the player's Construction level ({@link EffortlessCaps}, #2186).
 * Its NeoForge classes live under a {@code neoforge.} package in its multi-loader jar. Every getter is read on both
 * sides, so the preview and the placement agree.
 */
@Pseudo
@Mixin(targets = "neoforge.nl.requios.effortlessbuilding.config.ServerConfig", remap = false)
abstract class EffortlessCapsMixin {
    @Inject(method = "getReach", at = @At("RETURN"), cancellable = true, require = 0)
    private void exile$reach(Player player, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(EffortlessCaps.capped(player, cir.getReturnValue(), BuildingCaps::reach));
    }

    @Inject(method = "getMaxBlocksPlaced", at = @At("RETURN"), cancellable = true, require = 0)
    private void exile$blocks(Player player, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(EffortlessCaps.capped(player, cir.getReturnValue(), BuildingCaps::blocks));
    }

    @Inject(method = "getMaxBlocksPerAxis", at = @At("RETURN"), cancellable = true, require = 0)
    private void exile$perAxis(Player player, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(EffortlessCaps.capped(player, cir.getReturnValue(), BuildingCaps::perAxis));
    }

    @Inject(method = "getMaxMirrorSize", at = @At("RETURN"), cancellable = true, require = 0)
    private void exile$mirror(Player player, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(EffortlessCaps.capped(player, cir.getReturnValue(), BuildingCaps::mirror));
    }

    @Inject(method = "getMaxArrayCount", at = @At("RETURN"), cancellable = true, require = 0)
    private void exile$arrayCount(Player player, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(EffortlessCaps.capped(player, cir.getReturnValue(), BuildingCaps::arrayCount));
    }

    @Inject(method = "getMaxArrayOffset", at = @At("RETURN"), cancellable = true, require = 0)
    private void exile$arrayOffset(Player player, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(EffortlessCaps.capped(player, cir.getReturnValue(), BuildingCaps::arrayOffset));
    }
}
