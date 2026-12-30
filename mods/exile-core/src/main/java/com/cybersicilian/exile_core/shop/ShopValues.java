package com.cybersicilian.exile_core.shop;

import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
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
 *
 * <p>Goods that carry an owner's mark ({@link ShopPrice#marked}) are stolen (docs/crime/stores.md): no offer or
 * {@link Buyer} is asked about them. Only a {@link Fence} buys them, in its own window, where it buys nothing else.
 */
public final class ShopValues {
    /** The Diary hint fired when an honest merchant turns marked goods away (subject: the item's id). */
    public static final String STOLEN_REFUSED = "exile_core:stolen_refused";
    private static final List<Buyer> BUYERS = new CopyOnWriteArrayList<>();
    private static final List<Fence> FENCES = new CopyOnWriteArrayList<>();

    private ShopValues() {}

    /** A quote: copper for the stack, and whether it is a market good (shown and treated as privileged). */
    public record Quote(long copper, boolean market) {}

    /** Buys goods that no offer names. */
    public interface Buyer {
        /** What it would pay for this whole stack, without changing anything; empty when it won't buy it. */
        Optional<Quote> quote(ServerPlayer player, ItemStack stack);

        /** Buys what it will from the stack (shrinking it) and returns the copper paid. */
        long sell(ServerPlayer player, ItemStack stack);

        /** A limited order can leave part of the stack for the player, outside generic perk offers. */
        default boolean reservesRemainder(ItemStack stack) { return false; }
    }

    /**
     * A merchant who buys marked goods: a fence (Exile Commons, docs/crime/stores.md). In its own window it alone
     * quotes: marked goods, and anything else the fence chooses to take (its town's banned goods, #2720).
     */
    public interface Fence {
        /** Whether {@code menu} is this fence's window, open to {@code player}. */
        boolean keeps(ServerPlayer player, MerchantMenu menu);

        /** What it would pay for this whole stack (marked, or one it takes unmarked), without changing anything; empty when it won't buy it. */
        Optional<Quote> quote(ServerPlayer player, ItemStack stack);

        /** Buys the stack (shrinking it) and returns the copper paid; the caller puts it in the purse. */
        long sell(ServerPlayer player, ItemStack stack);
    }

    public static void register(Buyer buyer) {
        BUYERS.add(buyer);
    }

    public static void registerFence(Fence fence) {
        FENCES.add(fence);
    }

    /** The fence whose window this is, if it is one. */
    static Optional<Fence> fenceOf(ServerPlayer player, MerchantMenu m) {
        for (Fence f : FENCES) if (f.keeps(player, m)) return Optional.of(f);
        return Optional.empty();
    }

    /** Whether this merchant turns {@code stack} away for its owner's mark: marked goods in an honest window. */
    public static boolean refuses(ServerPlayer player, MerchantMenu m, ItemStack stack) {
        return ShopPrice.marked(stack) && fenceOf(player, m).isEmpty();
    }

    /** Writes "a fence buys these" into the player's Diary, the first time an honest merchant turns marked goods away. */
    static void refused(ServerPlayer player, ItemStack stack) {
        ExileHints.fire(player, STOLEN_REFUSED, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                com.cybersicilian.exile_core.hints.HintTip.Where.of(stack));
    }

    /** What the merchant in this menu pays for a stack, or empty when nobody will buy any of it. */
    public static Optional<Quote> quote(ServerPlayer player, MerchantMenu m, ItemStack stack) {
        return quote(player, m, stack, null, -1);
    }

    static Optional<Quote> quote(ServerPlayer player, MerchantMenu m, ItemStack stack, CounterOffers display, int slot) {
        if (stack.isEmpty() || holdsContents(stack)) return Optional.empty();
        long coin = Purse.value(stack);
        if (coin > 0) return Optional.of(new Quote(coin * stack.getCount(), false));
        Optional<Fence> fence = fenceOf(player, m);
        if (fence.isPresent()) {
            // marked goods, lifted ones paying more; anything else only if the fence takes it (its town's banned goods, #2720)
            return ShopPrice.marked(stack)
                    ? fence.get().quote(player, stack).map(q -> new Quote(lifted(player, q.copper()), q.market()))
                    : fence.get().quote(player, stack).or(() ->
                            com.cybersicilian.exile_core.skills.TradePerks.fallbackQuote(player, stack));
        }
        if (ShopPrice.marked(stack)) return Optional.empty();
        Optional<Order> order = order(player, m, stack);
        if (order.isPresent()) return order.map(Order::quote);
        long marketUnit = marketUnit(player, stack);
        long paid = 0;
        int rest = stack.getCount();
        if (display != null) {
            var fill = display.fill(slot, stack, marketUnit);
            paid = fill.paid();
            rest = fill.remaining();
        } else {
            for (MerchantOffer o : m.getOffers()) {
                if (!takes(o, stack) || beatenByMarket(o, marketUnit)) continue;
                int need = o.getCostA().getCount();
                int trades = Math.min(rest / need, ShopPrice.left(o));
                paid += trades * ShopPrice.payout(o);
                rest -= trades * need;
            }
        }
        boolean market = marketUnit > 0;
        if (rest > 0) {
            boolean bought = false;
            for (Buyer b : BUYERS) {
                Optional<Quote> q = b.quote(player, stack.copyWithCount(rest));
                if (q.isPresent()) {
                    paid += q.get().copper();
                    market |= q.get().market();
                    bought = true;
                    break;
                }
            }
            if (!bought) {
                Optional<Quote> fallback = com.cybersicilian.exile_core.skills.TradePerks.fallbackQuote(
                        player, stack.copyWithCount(rest));
                if (fallback.isPresent()) paid += fallback.get().copper();
            }
        }
        return paid > 0 || market ? Optional.of(new Quote(paid, market)) : Optional.empty();
    }

    /**
     * What a stack is worth in copper away from any counter: coins at face value, else the first registered
     * {@link Buyer}'s quote (Exile Commons' market), else 0, marked or not. Pickpocketing reports a lift's value with
     * it (#1430), and a fence prices marked goods from it.
     */
    public static long appraise(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty() || holdsContents(stack)) return 0;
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
        if (stack.isEmpty() || holdsContents(stack)) return 0;
        long coin = Purse.value(stack);
        if (coin > 0) {
            long v = coin * stack.getCount();
            Purse.add(player, v);
            stack.setCount(0);
            return v;
        }
        ItemStack beforeSale = com.cybersicilian.exile_core.skills.MarketBook.keeps(player)
                ? stack.copy() : ItemStack.EMPTY;
        Optional<Fence> fence = fenceOf(player, m);
        if (fence.isPresent()) {
            long got = ShopPrice.marked(stack) ? lifted(player, fence.get().sell(player, stack)) : fence.get().sell(player, stack);
            boolean inHand = got > 0 && ExileSkills.has(player,"tax_evasion.cash_only");
            if (got == 0 && !ShopPrice.marked(stack)) {
                got = com.cybersicilian.exile_core.skills.TradePerks.fallbackQuote(player, stack).map(Quote::copper).orElse(0L);
                if (got > 0) stack.setCount(0);
            }
            if (inHand) Purse.payInHand(player,got);
            else Purse.add(player, got);
            com.cybersicilian.exile_core.skills.MarketBook.sold(player,beforeSale,stack,got);
            return got;
        }
        if (ShopPrice.marked(stack)) {
            refused(player, stack);
            return 0;
        }
        Optional<Order> order = order(player, m, stack);
        if (order.isPresent()) return order.get().sell(player, m, stack);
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
        if (!stack.isEmpty()) {
            Optional<Quote> fallback = com.cybersicilian.exile_core.skills.TradePerks.fallbackQuote(player, stack);
            if (fallback.isPresent() && fallback.get().copper() > 0) {
                long got = fallback.get().copper();
                Purse.add(player, got);
                stack.setCount(0);
                paid += got;
            }
        }
        com.cybersicilian.exile_core.skills.MarketBook.sold(player,beforeSale,stack,paid);
        return paid;
    }

    /**
     * A fence's price for marked goods with Pickpocketing's "lifted items sell" bonus (+20% at 99, #1447): the
     * bonus pays on goods that still carry a mark, so it is a fence's premium, not a counter's.
     */
    static long lifted(ServerPlayer player, long copper) {
        return Math.round(copper * (1 + ExileSkills.bonus(player, "pickpocketing.lifted_items_sell")));
    }

    /** Never auto-fill a trade for blank goods from a packed chest or a book containing a draft. */
    public static boolean holdsContents(ItemStack stack) {
        var contents = stack.get(DataComponents.CONTAINER);
        var draft = stack.get(DataComponents.WRITABLE_BOOK_CONTENT);
        return (contents != null && contents.nonEmptyItems().iterator().hasNext())
                || stack.has(DataComponents.BLOCK_ENTITY_DATA) || (draft != null && !draft.pages().isEmpty());
    }

    private record Order(Buyer buyer, int slot, Quote quote) {
        long sell(ServerPlayer player, MerchantMenu menu, ItemStack stack) {
            if (slot == -2) {
                stack.setCount(0);
                Purse.add(player, quote.copper());
                return quote.copper();
            }
            if (slot >= 0) return sellByOffer(player, menu, slot, stack);
            long paid = buyer.sell(player, stack);
            if (paid > 0) Purse.add(player, paid);
            return paid;
        }
    }

    /** The counter and a merchant can quote the same finite demand. Choose the best single executable bid
     * for this stack. Adding the two previews would promise a second purse and consume the remainder twice. */
    private static Optional<Order> order(ServerPlayer player, MerchantMenu menu, ItemStack stack) {
        for (Buyer buyer : BUYERS) {
            if (!buyer.reservesRemainder(stack)) continue;
            long best = buyer.quote(player, stack).map(Quote::copper).orElse(0L);
            int slot = -1;
            MerchantOffers offers = menu.getOffers();
            for (int i = 0; i < offers.size(); i++) {
                var offer = offers.get(i);
                if (!takes(offer, stack)) continue;
                int trades = Math.min(stack.getCount() / offer.getCostA().getCount(), ShopPrice.left(offer));
                long paid = trades * ShopPrice.payout(offer);
                if (paid > best) {
                    best = paid;
                    slot = i;
                }
            }
            // Preserve partial orders. Only a wholly rejected lot is available for a private bid.
            if (best == 0) {
                var fallback = com.cybersicilian.exile_core.skills.TradePerks.fallbackQuote(player, stack);
                if (fallback.isPresent()) return Optional.of(new Order(buyer, -2, fallback.get()));
            }
            return Optional.of(new Order(buyer, slot, new Quote(best, true)));
        }
        return Optional.empty();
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
