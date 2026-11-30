package com.cybersicilian.exile_core.mixin.compat.goety;

import com.cybersicilian.exile_core.compat.goety.GoetySouls;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Goety's soul-energy store is the Resonance pool (#645): every focus asks {@code SEHelper} whether the caster has
 * the souls and then takes them, so these five answers move the whole wand onto the one bar. Gains (a kill's souls)
 * are dropped: Resonance is drawn from refining, the garden and blood only.
 */
@Mixin(targets = "com.Polarice3.Goety.utils.SEHelper", remap = false)
public abstract class SoulEnergyMixin {
    @Inject(method = "getSoulsContainer", at = @At("HEAD"), cancellable = true)
    private static void exile$alwaysHeld(Player player, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }

    @Inject(method = "getSoulsAmount", at = @At("HEAD"), cancellable = true)
    private static void exile$has(Player player, int souls, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(GoetySouls.has(player, souls));
    }

    @Inject(method = "getSoulAmountInt", at = @At("HEAD"), cancellable = true)
    private static void exile$amount(Player player, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(GoetySouls.souls(player));
    }

    @Inject(method = "decreaseSoulsNoDiscount", at = @At("HEAD"), cancellable = true)
    private static void exile$spend(Player player, int souls, CallbackInfo ci) {
        if (!player.level().isClientSide()) GoetySouls.spend(player, souls);
        ci.cancel();
    }

    @Inject(method = "increaseSouls", at = @At("HEAD"), cancellable = true)
    private static void exile$noGain(Player player, int souls, CallbackInfo ci) {
        ci.cancel();
    }
}
