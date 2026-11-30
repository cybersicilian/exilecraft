package com.cybersicilian.exile.compat.mixin.numismatics;

import dev.ithundxr.createnumismatics.content.backend.BankAccount;
import dev.ithundxr.createnumismatics.content.backend.Coin;
import dev.ithundxr.createnumismatics.content.backend.GlobalBankManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A new account starts empty whatever Numismatics' starter config says: money comes only from the pack's coins (#507). */
@Mixin(value = GlobalBankManager.class, remap = false)
abstract class GlobalBankManagerMixin {
    @Redirect(method = "getOrCreateAccount",
            at = @At(value = "INVOKE", target = "Ldev/ithundxr/createnumismatics/content/backend/BankAccount;deposit(Ldev/ithundxr/createnumismatics/content/backend/Coin;I)V"))
    private void exile_compat$noStarterMoney(BankAccount account, Coin coin, int count) {
    }
}
