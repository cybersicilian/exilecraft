package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile.rules.work.SupplyCause;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.TradePrices;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.town.ChainReadout;
import com.cybersicilian.exile_commons.town.ChainReadout.Row;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** The tied scroll on an Export Post. Loading an order only moves items to the existing
 * retractable tray. Storage, changing prices, payment and trade skill remain the post's job. */
final class SupplyOrders {
    private SupplyOrders() {}

    private static Component line(String key, String fallback, Object... args) {
        return Component.translatableWithFallback("exile_commons.supply." + key, fallback, args);
    }

    private static Component name(String good) {
        return Component.translatableWithFallback("exile_commons.good." + good, good.replace('_', ' '));
    }

    private static List<Row> rows(Settlement s) {
        return ChainReadout.of(s, DailyTick.goods, DailyTick.professions);
    }

    /** Industrial orders can close earlier than a household or input target. Leave surplus in the player's hand. */
    static int demand(Settlement s, Row row, Commodity good, int held, int queued) {
        int amount = row.load(held, queued);
        if (!good.localOrder()) return amount;
        int remaining = TradePrices.remaining(good, s.market.stock(good.id()), s.target(good));
        return Math.min(amount, Math.max(0, remaining - Math.max(0, queued)));
    }

    /** Prefer goods that are holding up another trade. Never advertise a higher-tier good to this post. */
    private static List<Row> orders(Settlement s, List<Row> rows) {
        var inputs = new java.util.LinkedHashSet<String>();
        for (Row row : rows) if (row.cause() == SupplyCause.INPUT) inputs.add(row.subject());
        return rows.stream().filter(r -> r.supply() > 0 && DailyTick.goods.get(r.good())
                .filter(c -> c.minTier().ordinal() <= s.tier.ordinal() && demand(s, r, c, 1, 0) > 0).isPresent())
                .sorted(java.util.Comparator.comparing(r -> !inputs.contains(r.good()))).toList();
    }

    private static Component request(Row r, List<Row> rows, int amount) {
        var product = rows.stream().filter(p -> p.cause() == SupplyCause.INPUT && r.good().equals(p.subject()))
                .findFirst();
        return product.isPresent()
                ? line("input", "%s × %s → %s", amount, name(r.good()), name(product.get().good()))
                : line("stock", "%s × %s for stores", amount, name(r.good()));
    }

    /** Resolve overlapping tags through the same commodity lookup used for payment. */
    private static Optional<Component> example(String id) {
        return EconomyData.tag(id).flatMap(BuiltInRegistries.ITEM::getTag)
                .flatMap(tag -> tag.stream().map(h -> new ItemStack(h.value()))
                        .filter(item -> EconomyData.commodityFor(item).map(c -> c.id().equals(id)).orElse(false))
                        .findFirst()).map(ItemStack::getHoverName);
    }

    static Optional<Component> next(Settlement s) {
        var rows = rows(s);
        return orders(s, rows).stream().findFirst().map(r -> line("desk",
                "Supply estimate · %s. Use the tied scroll on an Export Post.", request(r, rows, demand(s, r, DailyTick.goods.require(r.good()), Integer.MAX_VALUE, 0))));
    }

    private static SettlementData.Town buyer(ServerPlayer player, TradePostBlockEntity post) {
        var town = TradePostBlockEntity.buyer(player.serverLevel(), post.getBlockPos());
        if (town == null) {
            Cue.no(player, post.getBlockPos(), Why.PLACE);
            Words.read(player, line("none", "No town trades here."));
        }
        else TownStock.refresh(player.serverLevel(), town);
        return town;
    }

    static void read(ServerPlayer player, TradePostBlockEntity post) {
        var town = buyer(player, post);
        if (town == null) return;
        Settlement s = town.settlement;
        var rows = rows(s);
        var lines = new ArrayList<Component>();
        lines.add(line("title", "%s · Supply Orders", s.name));
        lines.add(line("help", "Use goods on the scroll to load the gap. Use the tray for bulk sales."));
        lines.add(line("pay", "Each sale changes the price. Take beads from the dish or unsold goods from the tray."));
        lines.add(line("find", "Hover over an item in your pack to compare known markets in Trade range."));
        if (Settlement.SIMULATED.test(s)) lines.add(line("linked", "Workshop needs are estimates. Caravans can change stock."));
        var inbound = town.member(player) && Settlement.SIMULATED.test(s)
                ? Caravans.traffic(player.server.overworld().getDayTime()).inboundTenths(s.id) : java.util.Map.<String, Integer>of();
        var queued = post.items().getStackInSlot(0);
        if (!queued.isEmpty()) {
            lines.add(line("queued", "In the tray · %s × %s", queued.getCount(), queued.getHoverName()));
            EconomyData.commodityFor(queued).ifPresent(c -> problem(player, post, town, c, queued).ifPresent(lines::add));
        }
        int count = 0;
        for (Row row : orders(s, rows)) {
            if (lines.size() >= 63) {
                lines.add(line("more", "See Goods at a Command Post for the full list."));
                break;
            }
            Commodity c = DailyTick.goods.require(row.good());
            int remaining = demand(s, row, c, Integer.MAX_VALUE, queued(queued, row.good()));
            if (remaining <= 0) continue;
            long price = TradePostBlockEntity.bid(s, c);
            if (price <= 0) continue;
            Component quote = price > s.market.treasury() ? line("poor", "treasury short")
                    : line("price", "next pays %s", Coins.format(price));
            Component what = request(row, rows, remaining);
            var sample = example(row.good());
            if (sample.isPresent()) what = line("example", "%s · e.g. %s", what, sample.get());
            else if (row.good().equals(Settlement.STORES)) what = line("cured", "%s · cured food", what);
            int due = inbound.getOrDefault(row.good(), 0);
            if (due > 0) what = line("inbound", "%s · %s on the road", what, due / 10 + "." + due % 10);
            lines.add(line("order", "%s · %s", what, quote));
            count++;
        }
        if (count == 0) lines.add(line("filled", "No outstanding orders. You can still use the tray."));
        Words.read(player, lines);
    }

    private static int queued(ItemStack input, String good) {
        return !input.isEmpty() && EconomyData.commodityFor(input).filter(c -> c.id().equals(good)).isPresent()
                ? input.getCount() : 0;
    }

    private static Optional<Component> problem(ServerPlayer player, TradePostBlockEntity post, SettlementData.Town town,
                                                Commodity good, ItemStack stack) {
        Settlement s = town.settlement;
        if (good.minTier().ordinal() > s.tier.ordinal()) return Optional.of(line("tier", "This town cannot buy that good yet."));
        long price = TradePostBlockEntity.bid(s, good);
        if (price <= 0) return Optional.of(line("no_bid", "No current bid. Unsold goods can be taken back from the tray."));
        if (price > s.market.treasury()) return Optional.of(line("funds", "The town cannot pay for the next unit."));
        if (!post.canPay(price)) return Optional.of(line("dish", "Collect the beads from the dish first."));
        if (!TownStock.put(player.serverLevel(), town, stack.copyWithCount(1), true).isEmpty())
            return Optional.of(line("full", "Make room in the town stores first."));
        return Optional.empty();
    }

    static void offer(ServerPlayer player, TradePostBlockEntity post, ItemStack stack) {
        var town = buyer(player, post);
        var good = EconomyData.commodityFor(stack).orElse(null);
        if (town == null || good == null) return;
        if (stack.has(DataComponents.CUSTOM_NAME) || stack.has(DataComponents.CONTAINER)
                || stack.isEnchanted() || stack.isDamaged()) {
            Cue.no(player, post.getBlockPos(), Why.WRONG_TOOL);
            Words.read(player, line("special", "Keep this item. Use ordinary goods on the scroll."));
            return;
        }
        var row = rows(town.settlement).stream().filter(r -> r.good().equals(good.id())).findFirst();
        int amount = row.map(r -> demand(town.settlement, r, good, stack.getCount(),
                queued(post.items().getStackInSlot(0), r.good()))).orElse(0);
        if (amount <= 0) {
            Cue.no(player, post.getBlockPos(), Why.DONE, stack.copyWithCount(1));
            return;
        }
        var issue = problem(player, post, town, good, stack);
        if (issue.isPresent()) {
            Cue.no(player, post.getBlockPos(), Why.TURNED);
            Words.read(player, line("title", "%s · Supply Orders", town.settlement.name), issue.get());
            return;
        }
        int loaded = load(post, stack, amount);
        if (loaded <= 0) {
            Cue.no(player, post.getBlockPos(), Why.FULL, post.items().getStackInSlot(0).copyWithCount(1));
            return;
        }
        player.serverLevel().playSound(null, post.getBlockPos(), SoundEvents.BUNDLE_INSERT, SoundSource.BLOCKS, 0.6f, 1f);
        var tray = post.items().getStackInSlot(0);
        Cue.glance(player, post.getBlockPos(), Cue.Gauge.FILL, (double) tray.getCount() / tray.getMaxStackSize(), tray);
    }

    static int load(TradePostBlockEntity post, ItemStack stack, int amount) {
        amount = Math.min(stack.getCount(), amount);
        if (amount <= 0) return 0;
        int loaded = amount - post.items().insertItem(0, stack.copyWithCount(amount), false).getCount();
        stack.shrink(loaded);
        return loaded;
    }
}
