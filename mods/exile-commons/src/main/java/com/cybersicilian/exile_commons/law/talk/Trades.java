package com.cybersicilian.exile_commons.law.talk;

import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.law.fence.Fences;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.trade.LocalMarket;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.TownStock;
import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Marks;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.shop.ShopPrice;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * "Who trades in this?" (docs/crime/talk.md § Who trades in this): with something in hand, the townsperson names who in
 * town buys it and who sells it, and each of them wears a "?" for a minute with a ghost of the thing over their head.
 * Marked goods are another matter: a friend points you at the town's fence; anyone else says nobody honest buys them.
 * The empty hand asks for an open stall. Ghosts and private lot figures work across tongues.
 * {@link TownShop#visit} prices the stalls for this customer against one reading of the stores.
 */
final class Trades {
    static final String TRADES = LawTalk.PREFIX + "trades";
    static final String NEEDS = LawTalk.PREFIX + "needs";
    /** How long a pointed-at person wears their mark: a minute. */
    static final long POINT_TICKS = 1200;
    /** Buyers and sellers named and marked at most, each. */
    static final int MOST = 3;
    /** Who each player has been pointed at (account UUID to person UUID to the game time it ends). */
    private static final Map<UUID, Map<UUID, Long>> POINTED = new ConcurrentHashMap<>();

    private Trades() {}

    private static ItemStack bead() {
        return Purse.coin(Purse.Kind.GARNET, 1);
    }

    static Talk.Option option(Ask a) {
        ItemStack held = a.held();
        return held.isEmpty()
                ? new Talk.Option(TRADES, Ask.line(TalkLines.FIND), List.of(bead()))
                : new Talk.Option(TRADES, Ask.line(TalkLines.TRADES), List.of(held.copyWithCount(1)));
    }

    static Component ask(Ask a) {
        ItemStack held = a.held();
        POINTED.remove(a.player().getUUID());   // replace old directions even if this search finds nothing
        if (!held.isEmpty() && Law.stolen(held)) return fence(a, held);
        return honest(a, held);
    }

    /** Point to a day's most depleted necessity. Showing supplies neither takes an item nor starts a quest. */
    static Component needs(Ask a) {
        var s = a.town().settlement;
        TownStock.refresh(a.level(), a.town());
        var need = LocalMarket.need(s, DailyTick.goods, id -> TownShop.goods(id).isPresent());
        a.entity().swing(InteractionHand.MAIN_HAND);
        var at = a.entity().getEyePosition().add(0, 0.6, 0);
        if (need.isEmpty()) {
            Cue.glance(a.player(), at, Cue.Gauge.FILL, 1);
            return signal(a, Ask.line(TalkLines.ENOUGH));
        }
        var lack = need.get();
        var wanted = new ItemStack(TownShop.goods(lack.good()).orElseThrow());
        Cue.glance(a.player(), at, Cue.Gauge.FILL, lack.fill(), wanted);
        return signal(a, Ask.line(TalkLines.MISSING, lack.missing(), wanted.getHoverName()));
    }

    /** {@link Marks.Source}: a "?" over everyone the player was pointed at, until it ends. */
    static Marks.Mark mark(ServerPlayer player, Entity who) {
        Map<UUID, Long> mine = POINTED.get(player.getUUID());
        Long until = mine == null ? null : mine.get(who.getUUID());
        if (until == null) return Marks.Mark.NONE;
        if (player.serverLevel().getGameTime() <= until) return Marks.Mark.READY;
        mine.remove(who.getUUID());
        if (mine.isEmpty()) POINTED.remove(player.getUUID());
        return Marks.Mark.NONE;
    }

    private record Match(Entity body, MerchantOffer bid, MerchantOffer sale, ItemStack sample) {
        static Match inspect(Entity body, MerchantOffers offers, ItemStack held) {
            MerchantOffer bid = null, sale = null;
            ItemStack sample = ItemStack.EMPTY;
            for (MerchantOffer o : offers) {
                if (o.isOutOfStock()) continue;
                if (ShopPrice.buysFromPlayer(o)) {
                    if (bid == null && !held.isEmpty() && o.getItemCostA().test(held)) bid = o;
                } else {
                    if (sample.isEmpty()) sample = o.getResult();
                    if (sale == null && ItemStack.isSameItem(o.getResult(), held)) sale = o;
                }
            }
            return new Match(body, bid, sale, sample);
        }
    }

    /** Each shop is priced once. Point out the nearest open options, including the person being asked. */
    private static Component honest(Ask a, ItemStack held) {
        List<Match> shops = new ArrayList<>();
        TownShop.visit(a.player(), a.town(), (body, offers) -> shops.add(Match.inspect(body, offers, held)));
        shops.sort(Comparator.comparingDouble(m -> a.player().distanceToSqr(m.body())));
        if (shops.isEmpty()) return signal(a, Ask.line(TalkLines.SHUT));
        if (held.isEmpty()) {
            Match first = shops.stream().filter(m -> !m.sample().isEmpty()).findFirst().orElse(shops.getFirst());
            ItemStack icon = first.sample().isEmpty() ? bead() : first.sample();
            point(a, icon, List.of(first.body()));
            Component where = Ask.line(TalkLines.HERE, bearing(a.player(), first.body()), first.body().getDisplayName(),
                    Math.round(a.player().distanceTo(first.body())));
            return signal(a, where);
        }
        List<Match> buyers = shops.stream().filter(m -> m.bid() != null).limit(MOST).toList();
        List<Match> sellers = shops.stream().filter(m -> m.sale() != null).limit(MOST).toList();
        // Every open market counter takes tagged goods even without a posted buying lot.
        if (buyers.isEmpty() && EconomyData.commodityFor(held).isPresent()) buyers = List.of(shops.getFirst());
        var matches = new java.util.LinkedHashSet<Entity>();
        buyers.forEach(m -> matches.add(m.body()));
        sellers.forEach(m -> matches.add(m.body()));
        if (matches.isEmpty()) return signal(a, Ask.line(TalkLines.TRADES_NONE));
        point(a, held, List.copyOf(matches));
        var prices = Component.empty();
        if (!buyers.isEmpty()) {
            Match m = buyers.getFirst();
            prices.append(m.bid() == null ? Ask.line(TalkLines.COUNTER, m.body().getDisplayName())
                    : Ask.line(TalkLines.BID, m.body().getDisplayName(), m.bid().getCostA().getCount(),
                            Coins.format(ShopPrice.payout(m.bid()))));
        }
        if (!sellers.isEmpty()) {
            Match m = sellers.getFirst();
            if (!buyers.isEmpty()) prices.append("   ");
            prices.append(Ask.line(TalkLines.SALE, m.body().getDisplayName(), m.sale().getResult().getCount(),
                    Coins.format(ShopPrice.coins(m.sale()))));
        }
        a.player().displayClientMessage(prices, true);
        if (matches.size() == 1 && matches.contains(a.entity())) return Ask.line(TalkLines.TRADES_SELF);
        if (buyers.isEmpty()) return Ask.line(TalkLines.TRADES_SELLS, sellers.getFirst().body().getDisplayName());
        if (sellers.isEmpty()) return Ask.line(TalkLines.TRADES_BUYS, buyers.getFirst().body().getDisplayName());
        return Ask.line(TalkLines.TRADES_BOTH, buyers.getFirst().body().getDisplayName(), sellers.getFirst().body().getDisplayName());
    }

    /** The gesture points relative to the viewer at the instant of asking. */
    private static String bearing(ServerPlayer viewer, Entity to) {
        double yaw = Math.toDegrees(Math.atan2(viewer.getX() - to.getX(), to.getZ() - viewer.getZ()));
        int step = Math.floorMod((int) Math.round((yaw - viewer.getYRot()) / 45), 8);
        return "↑↗→↘↓↙←↖".substring(step, step + 1);
    }

    private static Component signal(Ask a, Component line) {
        a.player().displayClientMessage(line, true);
        return line;
    }

    /** Marked goods: guards won't hear of it; a friend names the fence and points them out. */
    private static Component fence(Ask a, ItemStack held) {
        if (a.entity().isGuard()) return Ask.line(TalkLines.STOLEN_GUARD);
        Optional<UUID> fence = Fences.fenceIn(a.level(), a.townId());
        if (fence.isEmpty()) return Ask.line(TalkLines.STOLEN_NONE);
        if (fence.get().equals(a.entity().getUUID())) return Ask.line(TalkLines.STOLEN_SELF);
        if (a.regard() < Relationship.Level.FRIENDLY.from) return Ask.line(TalkLines.STOLEN_HONEST);
        Entity body = a.level().getEntity(fence.get());
        if (body == null) return Ask.line(TalkLines.STOLEN_AWAY);
        point(a, held, List.of(body));
        return Ask.line(TalkLines.STOLEN_FENCE, body.getDisplayName());
    }

    /** A "?" over each for a minute, and a ghost of the thing over their head now. */
    private static void point(Ask a, ItemStack held, List<Entity> bodies) {
        if (bodies.isEmpty()) return;
        a.entity().swing(InteractionHand.MAIN_HAND);
        long until = a.level().getGameTime() + POINT_TICKS;
        Map<UUID, Long> mine = POINTED.computeIfAbsent(a.player().getUUID(), k -> new ConcurrentHashMap<>());
        for (Entity body : bodies) {
            mine.put(body.getUUID(), until);
            Cue.show(a.player(), body.getEyePosition().add(0, 0.65, 0), held);
        }
    }
}
