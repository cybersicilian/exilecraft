package com.cybersicilian.exile_commons.law.talk;

import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.law.fence.Fences;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Marks;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * "Who trades in this?" (docs/crime/talk.md § Who trades in this): with something in hand, the townsperson names who in
 * town buys it and who sells it, and each of them wears a "?" for a minute with a ghost of the thing over their head.
 * Marked goods are another matter: a friend points you at the town's fence; anyone else says nobody honest buys them.
 * Shops are only read ({@link TownShop#open} for the player's prices), never changed.
 */
final class Trades {
    static final String TRADES = LawTalk.PREFIX + "trades";
    /** How long a pointed-at person wears their mark: a minute. */
    static final long POINT_TICKS = 1200;
    /** Buyers and sellers named and marked at most, each. */
    static final int MOST = 3;
    /** Who each player has been pointed at (account UUID to person UUID to the game time it ends). */
    private static final Map<UUID, Map<UUID, Long>> POINTED = new ConcurrentHashMap<>();

    private Trades() {}

    /** Shown while the player holds something, with its icon. */
    static Optional<Talk.Option> option(Ask a) {
        ItemStack held = a.held();
        return held.isEmpty() ? Optional.empty()
                : Optional.of(new Talk.Option(TRADES, Ask.line(TalkLines.TRADES), List.of(held.copyWithCount(1))));
    }

    static Component ask(Ask a) {
        ItemStack held = a.held();
        if (held.isEmpty()) return Ask.line(TalkLines.ANYTHING);
        return Law.stolen(held) ? fence(a, held) : honest(a, held);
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

    /** Everyone in town, in the world now and keeping a shop, whose stall buys or sells the held thing. */
    private static Component honest(Ask a, ItemStack held) {
        List<Entity> buyers = new ArrayList<>(), sellers = new ArrayList<>();
        boolean self = false;
        for (Townsperson p : a.town().settlement.people) {
            Entity body = a.level().getEntity(p.id);
            if (body == null || !TownShop.keeps(a.level(), p.id)) continue;
            boolean buys = false, sells = false;
            for (MerchantOffer o : TownShop.open(a.level(), p.id, a.player()).offers()) {
                if (ItemStack.isSameItem(o.getCostA(), held) && Purse.value(o.getResult()) > 0) buys = true;
                if (ItemStack.isSameItem(o.getResult(), held)) sells = true;
            }
            if (p.id.equals(a.entity().getUUID())) self = buys || sells;
            else {
                if (buys && buyers.size() < MOST) buyers.add(body);
                if (sells && sellers.size() < MOST) sellers.add(body);
            }
        }
        point(a, held, buyers);
        point(a, held, sellers);
        if (!buyers.isEmpty() && !sellers.isEmpty()) {
            return Ask.line(TalkLines.TRADES_BOTH, buyers.get(0).getDisplayName(), sellers.get(0).getDisplayName());
        }
        if (!buyers.isEmpty()) return Ask.line(TalkLines.TRADES_BUYS, buyers.get(0).getDisplayName());
        if (!sellers.isEmpty()) return Ask.line(TalkLines.TRADES_SELLS, sellers.get(0).getDisplayName());
        return Ask.line(self ? TalkLines.TRADES_SELF : TalkLines.TRADES_NONE);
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
        long until = a.level().getGameTime() + POINT_TICKS;
        Map<UUID, Long> mine = POINTED.computeIfAbsent(a.player().getUUID(), k -> new ConcurrentHashMap<>());
        for (Entity body : bodies) {
            mine.put(body.getUUID(), until);
            Cue.show(a.player(), BlockPos.containing(body.getEyePosition()).above(), held);
        }
    }
}
