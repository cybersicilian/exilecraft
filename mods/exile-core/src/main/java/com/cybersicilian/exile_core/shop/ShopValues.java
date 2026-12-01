package com.cybersicilian.exile_core.shop;

import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * What a merchant pays for goods on the shop counter. In order: coins count at face value (they go to the purse);
 * the merchant's own "will buy" offers take what they name, by vanilla's trade (stock, demand and XP apply); what is
 * left goes to the registered {@link Buyer}s, first one that quotes. A market good skips any offer that pays less
 * than the market would. Core registers none: Exile Commons registers
 * its market (Ian, 2026-11-29: market goods sell at the town's price, and are privileged in trade), so Core never
 * names another mod's items or prices.
 */
public final class ShopValues {
    private static final List<Buyer> BUYERS = new CopyOnWriteArrayList<>();

    private ShopValues() {}

    /** A quote: copper for the stack, and whether it is a market good (shown and treated as privileged). */
    public record Quote(long copper, boolean market) {}

    /** Buys goods that no offer names. */
    public interface Buyer {
        /** What it would pay for this whole stack, without changing anything; empty when it won't buy it. */
        Optional<Quote> quote(ServerPlayer player, ItemStack stack);

        /** Buys what it will from the stack (shrinking it) and returns the copper paid. */
        long sell(ServerPlayer player, ItemStack stack);
    }

    public static void register(Buyer buyer) {
        BUYERS.add(buyer);
    }

    /** What the merchant in this menu pays for a stack, or empty when nobody will buy any of it. */
    public static Optional<Quote> quote(ServerPlayer player, MerchantMenu m, ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        long coin = Purse.value(stack);
        if (coin > 0) return Optional.of(new Quote(coin * stack.getCount(), false));
        long paid = 0;
        int rest = stack.getCount();
        long marketUnit = marketUnit(player, stack);
        MerchantOffers offers = m.getOffers();
        for (MerchantOffer o : offers) {
            if (!takes(o, stack) || beatenByMarket(o, marketUnit)) continue;
            int need = o.getCostA().getCount();
            int trades = Math.min(rest / need, ShopPrice.left(o));
            paid += trades * ShopPrice.payout(o);
            rest -= trades * need;
        }
        boolean market = marketUnit > 0;
        if (rest > 0) {
            for (Buyer b : BUYERS) {
                Optional<Quote> q = b.quote(player, stack.copyWithCount(rest));
                if (q.isPresent()) {
                    paid += q.get().copper();
                    market |= q.get().market();
                    break;
                }
            }
        }
        return paid > 0 || market ? Optional.of(new Quote(paid, market)) : Optional.empty();
    }

    /**
     * What a stack is worth in copper away from any counter: coins at face value, else the first registered
     * {@link Buyer}'s quote (Exile Commons' market), else 0. Pickpocketing reports a lift's value with it (#1430).
     */
    public static long appraise(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return 0;
        long coin = Purse.value(stack);
        if (coin > 0) return coin * stack.getCount();
        for (Buyer b : BUYERS) {
            Optional<Quote> q = b.quote(player, stack.copy());
            if (q.isPresent()) return q.get().copper();
        }
        return 0;
    }

    /** Sells what the merchant will take from the stack (shrinking it) and returns the copper paid to the purse. */
    public static long sell(ServerPlayer player, MerchantMenu m, ItemStack stack) {
        if (stack.isEmpty()) return 0;
        long coin = Purse.value(stack);
        if (coin > 0) {
            long v = coin * stack.getCount();
            Purse.add(player, v);
            stack.setCount(0);
            return v;
        }
        long paid = 0;
        long marketUnit = marketUnit(player, stack);
        MerchantOffers offers = m.getOffers();
        for (int i = 0; i < offers.size() && !stack.isEmpty(); i++) {
            MerchantOffer o = offers.get(i);
            if (takes(o, stack) && !beatenByMarket(o, marketUnit)) paid += sellByOffer(player, m, i, stack);
        }
        for (Buyer b : BUYERS) {
            if (stack.isEmpty()) break;
            long got = b.sell(player, stack);
            if (got > 0) Purse.add(player, got);
            paid += got;
        }
        return paid;
    }

    /** What one unit fetches as a market good (0 when it isn't one), so a stingier offer is passed over. */
    static long marketUnit(ServerPlayer player, ItemStack stack) {
        for (Buyer b : BUYERS) {
            Optional<Quote> q = b.quote(player, stack.copyWithCount(1));
            if (q.isPresent()) return q.get().market() ? q.get().copper() : 0;
        }
        return 0;
    }

    static boolean beatenByMarket(MerchantOffer o, long marketUnit) {
        return marketUnit > 0 && ShopPrice.payout(o) < marketUnit * o.getCostA().getCount();
    }

    /** A "will buy" offer with stock that takes this item and asks for nothing else. */
    static boolean takes(MerchantOffer o, ItemStack stack) {
        return ShopPrice.buysFromPlayer(o) && !o.isOutOfStock() && o.getItemCostB().isEmpty()
                && o.getItemCostA().test(stack);
    }

    /** Runs offer {@code index} on goods from {@code stack} until it runs short or out of stock. */
    static long sellByOffer(ServerPlayer player, MerchantMenu m, int index, ItemStack stack) {
        MerchantOffer o = m.getOffers().get(index);
        Shop.returnPayment(player, m);
        m.setSelectionHint(index);
        Slot pay = m.getSlot(Shop.PAY_A), out = m.getSlot(Shop.RESULT);
        long paid = 0;
        while (!o.isOutOfStock() && stack.getCount() >= o.getCostA().getCount()) {
            pay.set(stack.split(o.getCostA().getCount()));
            ItemStack ready = out.getItem();
            if (ready.isEmpty()) {
                stack.grow(pay.getItem().getCount());
                pay.set(ItemStack.EMPTY);
                break;
            }
            ItemStack taken = out.remove(ready.getCount());
            out.onTake(player, taken);
            paid += Purse.value(taken) * taken.getCount();
            Shop.give(player, taken);
        }
        Shop.returnPayment(player, m);
        return paid;
    }
}
