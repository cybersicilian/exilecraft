package com.cybersicilian.exile.compat.mixin.names;

import com.cybersicilian.exile.compat.names.ChosenNames;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Jade's owner line (a tamed animal's owner, on the card and as the server streams it) names the owner's character
 * when the account is online; an owner offline or never met keeps the account's last known name ({@link ChosenNames}).
 */
@Pseudo
@Mixin(targets = "snownee.jade.util.CommonProxy", remap = false)
public abstract class OwnerNameMixin {
    @Inject(method = "getLastKnownUsername", require = 0, expect = 0, at = @At("HEAD"), cancellable = true)
    private static void exile_compat$ownerCharacter(UUID account, CallbackInfoReturnable<String> cir) {
        String character = account == null ? null : ChosenNames.ofAccount(account);
        if (character != null) cir.setReturnValue(character);
    }
}
