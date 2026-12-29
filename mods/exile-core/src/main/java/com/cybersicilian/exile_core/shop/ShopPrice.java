package com.cybersicilian.exile_core.shop;

import com.cybersicilian.exile_core.pickpocket.LiftedMark;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * How the shop reads a vanilla offer. An offer whose result is coins is the merchant buying from the player (a
 * "will buy" offer); every other offer is something for sale. A price is the coins among its costs, in copper, plus
 * any goods it also asks for (a book for an enchanted book, a bucket for a fish), which keeps vanilla's barters.
 * Goods that carry an owner's mark ({@link #marked}) never pay an honest merchant (docs/crime/stores.md).
 */
public final class ShopPrice {
    private ShopPrice() {}

    /** One non-coin cost: what matches it, and how many (after demand and reputation). */
    public record Good(ItemCost cost, ItemStack shown) {}

    /** True when the merchant pays coins for this offer, so the player is the one selling. */
    public static boolean buysFromPlayer(MerchantOffer offer) {
        return Purse.value(offer.getResult()) > 0;
    }

    /** The coins this offer costs, in copper, at today's price. */
    public static long coins(MerchantOffer offer) {
        return value(offer.getCostA()) + value(offer.getCostB());
    }

    /** The coins this offer pays out, in copper (0 unless {@link #buysFromPlayer}). */
    public static long payout(MerchantOffer offer) {
        return value(offer.getResult());
    }

    /** The goods (not coins) this offer asks for, in order. */
    public static List<Good> goods(MerchantOffer offer) {
        List<Good> out = new ArrayList<>(2);
        add(out, Optional.of(offer.getItemCostA()), offer.getCostA());
        add(out, offer.getItemCostB(), offer.getCostB());
        return out;
    }

    /** The stack a tile shows: what you get when buying, what they want when they buy from you. */
    public static ItemStack shown(MerchantOffer offer) {
        return buysFromPlayer(offer) ? offer.getCostA() : offer.getResult();
    }

    /**
     * True when the stack carries an owner's mark (it was lifted or taken, docs/crime/README.md): honest merchants won't
     * take it, as goods sold or as barter; only a fence buys it. Coins are money, marked or not.
     */
    public static boolean marked(ItemStack stack) {
        return !stack.isEmpty() && stack.has(LiftedMark.TYPE.get()) && Purse.value(stack) == 0;
    }

    /** How many items in the inventory (hotbar and main) match a cost, leaving out marked goods. */
    public static int have(Inventory inv, ItemCost cost) {
        int n = 0;
        for (ItemStack s : inv.items) if (!s.isEmpty() && cost.test(s) && !marked(s)) n += s.getCount();
        return n;
    }

    /** Coins the player can spend: the purse plus loose coins in the inventory, in copper; no limit in creative. */
    public static long spendable(Inventory inv, long purse) {
        if (Purse.free(inv.player)) return Purse.UNLIMITED;
        long v = purse;
        for (ItemStack s : inv.items) v += Purse.value(s) * s.getCount();
        return v;
    }

    /** True when the player has the coins and goods for one trade. */
    public static boolean affordable(MerchantOffer offer, Inventory inv, long purse) {
        return affordableWith(offer, inv, spendable(inv, purse));
    }

    /** Same test, with loose coins counted once for a whole grid. */
    public static boolean affordableWith(MerchantOffer offer, Inventory inv, long available) {
        if (coins(offer) > available) return false;
        for (Good g : goods(offer)) if (have(inv, g.cost) < g.shown.getCount()) return false;
        return true;
    }

    /** Trades left before the offer is out of stock. */
    public static int left(MerchantOffer offer) {
        return Math.max(0, offer.getMaxUses() - offer.getUses());
    }

    static long value(ItemStack stack) {
        return Purse.value(stack) * stack.getCount();
    }

    private static void add(List<Good> out, Optional<ItemCost> cost, ItemStack shown) {
        if (cost.isEmpty() || shown.isEmpty() || Purse.value(shown) > 0) return;
        out.add(new Good(cost.get(), shown));
    }
}
