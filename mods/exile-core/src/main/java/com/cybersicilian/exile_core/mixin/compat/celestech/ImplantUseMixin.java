package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.implant.Implants;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Cybernetics trains on each implant use (#3017): every CelesTech implant effect, active or triggered, pays for itself
 * through {@code EnergiaCuerpo.gastar(Player, double)}, so energy actually spent there is an implant used
 * ({@link Implants#used}; the credit waits for the next second and is rationed). Named by string, applied only with
 * CelesTech loaded ({@code CompatMixinPlugin}).
 */
@Mixin(targets = "com.crist.celestech.implantes.EnergiaCuerpo", remap = false)
abstract class ImplantUseMixin {
    @Inject(method = "gastar", at = @At("RETURN"), require = 0)
    private static void exile$used(Player player, double amount, CallbackInfoReturnable<Boolean> cir) {
        if (amount > 0 && cir.getReturnValueZ()) Implants.used(player);
    }
}
