package com.cybersicilian.exile.compat.numismatics;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_core.purse.Purse;
import dev.ithundxr.createnumismatics.Numismatics;
import dev.ithundxr.createnumismatics.content.backend.BankAccount;
import dev.ithundxr.createnumismatics.content.backend.Coin;
import dev.ithundxr.createnumismatics.content.backend.IDeductable;
import dev.ithundxr.createnumismatics.content.coins.DiscreteCoinBag;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Create: Numismatics' machines on the pack's money (#507), the code its mixins ({@code mixin.numismatics}) call.
 * The rule they keep: no Numismatics coin item is ever made or taken. A player pays from the Core purse (and loose
 * coins, never forged ones: {@link Purse#value} is 0 for them), is paid into it, a machine's takings go to its owner's
 * account, and every account is on the Town Ledger ({@link LedgerAccounts}). Cards keep working: they spend that account.
 * Vendors keep the prices their owners set; nothing here reads the server price level.
 */
public final class NumismaticsBridge {
    private NumismaticsBridge() {}

    /** The translation key a denomination is named by: ours, so the price rows read in copper, silver and gold. */
    public static String translationKey(Coin coin) {
        return "exile_compat.numismatics.coin." + coin.getName();
    }

    /** The pack coin a denomination's icon shows (ten of them for the tens). */
    public static ItemStack display(Coin coin) {
        int i = coin.ordinal();
        return Purse.coin(Purse.Kind.values()[Denominations.coinKind(i)], Denominations.coinCount(i));
    }

    /** A price as Commons writes money ("1g 20s 5c"), one line; no lines for no price, as Numismatics does. */
    public static List<MutableComponent> priceLines(int copper) {
        return copper <= 0 ? List.of() : List.of(Component.literal(Coins.format(copper)));
    }

    /** Takes a price from the player's purse, then loose coins; false, and nothing taken, when they can't cover it. */
    public static boolean pay(Player player, long copper) {
        return player instanceof ServerPlayer sp && Purse.pay(sp, copper);
    }

    /** Pays the player into their purse. */
    public static void payOut(Player player, long copper) {
        if (player instanceof ServerPlayer sp) Purse.add(sp, copper);
    }

    /** Banks a machine's takings in its owner's account; false (and the machine keeps them) when it has no owner. */
    public static boolean credit(@Nullable Level level, @Nullable UUID owner, int copper) {
        if (owner == null || copper <= 0 || level == null || level.isClientSide) return false;
        Numismatics.BANK.getOrCreateAccount(owner, BankAccount.Type.PLAYER).deposit(copper);
        return true;
    }

    /** What a vendor with no card pays sellers from: its owner's account. */
    public static @Nullable IDeductable ownerFunds(@Nullable Level level, @Nullable UUID owner) {
        if (owner == null || level == null || level.isClientSide) return null;
        return Numismatics.BANK.getOrCreateAccount(owner, BankAccount.Type.PLAYER);
    }

    /** Banks whatever a machine's till holds (it only fills when the machine had no owner) once it has one. */
    public static boolean flushTill(@Nullable Level level, @Nullable UUID owner, DiscreteCoinBag till) {
        if (owner == null || till.isEmpty() || level == null || level.isClientSide) return false;
        int copper = till.getValue();
        for (Coin coin : Coin.values()) till.subtract(coin, till.getDiscrete(coin));
        return credit(level, owner, copper);
    }
}
