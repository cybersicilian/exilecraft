package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.implant.Implants;
import com.cybersicilian.exile_core.skills.FieldMedicine;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.spongepowered.asm.mixin.injection.Coerce;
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
    // Sleep keeps the real loadout and energy intact. Skip both passive inputs and passive costs.
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/crist/celestech/implantes/DatosImplantes$Instalado;activo()Z"), require = 0)
    private static boolean exile$awake(boolean active, PlayerTickEvent.Post event) {
        return active && !(event.getEntity() instanceof ServerPlayer p && FieldMedicine.standby(p));
    }

    @Inject(method = "funciona", at = @At("HEAD"), cancellable = true, require = 0)
    private static void exile$offline(Player player, @Coerce Object upgrade, CallbackInfoReturnable<Boolean> cir) {
        if (player instanceof ServerPlayer p && FieldMedicine.standby(p)) cir.setReturnValue(false);
    }

    @Inject(method = "gastar", at = @At("HEAD"), cancellable = true, require = 0)
    private static void exile$holdCharge(Player player, double amount, CallbackInfoReturnable<Boolean> cir) {
        if (amount > 0 && player instanceof ServerPlayer p && FieldMedicine.standby(p)) cir.setReturnValue(false);
    }

    @Inject(method = "gastar", at = @At("RETURN"), require = 0)
    private static void exile$used(Player player, double amount, CallbackInfoReturnable<Boolean> cir) {
        if (amount > 0 && cir.getReturnValueZ()) Implants.used(player);
    }
}
