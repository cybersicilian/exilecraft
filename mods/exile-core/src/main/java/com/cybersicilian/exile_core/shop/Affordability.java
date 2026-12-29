package com.cybersicilian.exile_core.shop;

import com.cybersicilian.exile_core.purse.Purse;
import java.util.IdentityHashMap;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.trading.MerchantOffer;

/** One screen. Search and visible tiles use the same prices. Stock and actual purchases are tested live. */
public final class Affordability implements Predicate<MerchantOffer> {
    private record Price(int demand, int special, boolean affordable) {}
    private final IdentityHashMap<MerchantOffer, Price> prices = new IdentityHashMap<>();
    private final StackSnapshot inventory = new StackSnapshot();
    private Inventory inv;
    private long purse, available;
    private boolean free;

    public void refresh(Inventory current, long budget, int offers) {
        boolean changed = inventory.changed(current.items.size(), current.items::get);
        boolean creative = Purse.free(current.player);
        if (!changed && current == inv && budget == purse && free == creative && prices.size() <= offers) return;
        inv = current;
        purse = budget;
        free = creative;
        available = ShopPrice.spendable(inv, purse);
        prices.clear();
    }

    @Override public boolean test(MerchantOffer offer) {
        if (offer.isOutOfStock()) return false;
        Price price = prices.get(offer);
        int demand = offer.getDemand(), special = offer.getSpecialPriceDiff();
        if (price == null || price.demand != demand || price.special != special) {
            price = new Price(demand, special, ShopPrice.affordableWith(offer, inv, available));
            prices.put(offer, price);
        }
        return price.affordable;
    }
}
