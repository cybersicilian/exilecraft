package com.cybersicilian.exile.compat.mixin.numismatics;

import com.cybersicilian.exile.compat.numismatics.LedgerAccounts;
import com.cybersicilian.exile_commons.world.SettlementData;
import dev.ithundxr.createnumismatics.content.backend.BankAccount;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every Numismatics bank account (a player's, a Blaze Banker's) is held on the Town Ledger ({@link LedgerAccounts}),
 * #507. Its deposits and withdrawals all pass through {@code getBalance} and {@code setBalance}, so those read and write
 * the Ledger, and the {@code balance} field becomes a mirror for Numismatics' screens. Before any town is founded the
 * account keeps its own balance; the first use after a town exists moves it in, and from then on the account saves 0.
 * A balance over Numismatics' display cap (about 1,070 platinum) reads as the cap.
 */
@Mixin(value = BankAccount.class, remap = false)
abstract class BankAccountMixin {
    @Unique
    private static final int EXILE_COMPAT$CAP = Integer.MAX_VALUE >> 1;

    @Shadow
    @Final
    public UUID id;
    @Shadow
    private int balance;
    @Shadow
    @Final
    private boolean clientSide;
    @Unique
    private boolean exile_compat$onLedger;

    @Shadow
    public abstract void markDirty();

    @Shadow
    public abstract int getBalance();

    @Inject(method = "getBalance", at = @At("HEAD"), cancellable = true)
    private void exile_compat$readLedger(CallbackInfoReturnable<Integer> cir) {
        Optional<SettlementData> ledger = exile_compat$ledger();
        if (ledger.isEmpty()) return;
        balance = (int) Math.min(EXILE_COMPAT$CAP, LedgerAccounts.balance(ledger.get(), id));
        cir.setReturnValue(balance);
    }

    @Inject(method = "setBalance", at = @At("HEAD"), cancellable = true)
    private void exile_compat$writeLedger(int value, CallbackInfo ci) {
        if (value < 0) return; // Numismatics' own guard reports it
        Optional<SettlementData> ledger = exile_compat$ledger();
        if (ledger.isEmpty()) return;
        LedgerAccounts.set(ledger.get(), id, value);
        balance = value;
        markDirty();
        ci.cancel();
    }

    @Inject(method = {"sendToMenu", "sendToSubAccountsMenu"}, at = @At("HEAD"))
    private void exile_compat$freshBalance(CallbackInfo ci) {
        getBalance();
    }

    @Inject(method = "save", at = @At("RETURN"))
    private void exile_compat$heldOnLedger(CompoundTag tag, HolderLookup.Provider registries, CallbackInfoReturnable<CompoundTag> cir) {
        if (exile_compat$onLedger) cir.getReturnValue().putInt("balance", 0);
    }

    /** The Ledger for a server-side account once a town exists; moves the account's own balance in the first time. */
    @Unique
    private Optional<SettlementData> exile_compat$ledger() {
        if (clientSide) return Optional.empty();
        Optional<SettlementData> ledger = LedgerAccounts.ledger();
        if (ledger.isPresent() && !exile_compat$onLedger) {
            exile_compat$onLedger = true;
            if (balance > 0) {
                LedgerAccounts.set(ledger.get(), id, LedgerAccounts.balance(ledger.get(), id) + balance);
                markDirty();
            }
        }
        return ledger;
    }
}
