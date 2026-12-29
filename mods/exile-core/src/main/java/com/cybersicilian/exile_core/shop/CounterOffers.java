package com.cybersicilian.exile_core.shop;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;

/** Only the vanilla offer portion of a displayed quote is reusable. Town demand, fence policy,
 * skills and fallback buyers are consulted live. No menu, player or merchant is retained by a row. */
final class CounterOffers {
    private static final Map<MerchantMenu, Row[]> CACHE = new WeakHashMap<>();
    private final Map<Item, List<Bid>> byItem = new IdentityHashMap<>();
    private final MerchantMenu menu;
    private Row[] slots;

    CounterOffers(MerchantMenu menu) { this.menu = menu; }

    // Empty counters, coins and fences need no vanilla offers.
    private void index() {
        slots = CACHE.computeIfAbsent(menu, ignored -> new Row[CounterTrade.QUOTED]);
        for (var offer : menu.getOffers()) {
            if (!ShopPrice.buysFromPlayer(offer) || offer.isOutOfStock() || offer.getItemCostB().isPresent()) continue;
            var bid = new Bid(offer.getItemCostA(), offer.getCostA().getCount(),
                    ShopPrice.left(offer), ShopPrice.payout(offer));
            byItem.computeIfAbsent(bid.cost().item().value(), ignored -> new ArrayList<>()).add(bid);
        }
    }

    record Fill(long paid, int remaining) {}
    private record Bid(ItemCost cost, int units, int stock, long payout) {}
    private record Row(ItemStack stack, long market, List<Bid> bids, Fill result) {}

    Fill fill(int slot, ItemStack stack, long market) {
        if (slots == null) index();
        List<Bid> bids = byItem.get(stack.getItem());
        if (bids == null) return new Fill(0, stack.getCount());
        Row row = slots[slot];
        if (row != null && row.market == market && ItemStack.matches(row.stack, stack)
                && row.bids.equals(bids)) return row.result;
        long paid = 0;
        int rest = stack.getCount();
        for (var bid : bids) {
            if (!bid.cost.test(stack) || (market > 0 && bid.payout < market * bid.units)) continue;
            int trades = Math.min(rest / bid.units, bid.stock);
            paid += trades * bid.payout;
            rest -= trades * bid.units;
        }
        var result = new Fill(paid, rest);
        slots[slot] = new Row(stack.copy(), market, bids, result);
        return result;
    }
}
