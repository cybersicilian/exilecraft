package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.ask.Errands;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Handing an errand in and what it pays, by its stars (2026-12-07, {@code Stars}): goods into the town's storage (or a
 * hunt's heads checked), coin from the giver's purse, regard with the giver, and from three stars a gift of the giver's
 * own goods out of the town's storage (what their trade makes, else what the town holds most of), and from four stars
 * regard with the rest of their town. Nothing is made from nothing: a gift the town can't cover is smaller or none.
 */
final class ErrandRewards {
    private ErrandRewards() {
    }

    /** What a hand-in gave, for the giver's thanks: the coin paid and the gift handed over (empty for none). */
    record Paid(long coin, ItemStack gift) {
    }

    /** Hands an errand in for {@code player}; empty when it can't be now (goods short, no room, heads not taken). */
    static Optional<Paid> handIn(ServerPlayer player, TownspersonEntity giver, Errand e) {
        if (e.to() != null) return Optional.empty(); // Only a named recipient can accept a consignment.
        ServerLevel level = player.serverLevel();
        Optional<SettlementData.Town> town = giver.talkTown(level);
        Optional<Townsperson> person = town.flatMap(t -> t.settlement.person(giver.getUUID()));
        if (person.isEmpty()) return Optional.empty();
        UUID who = Characters.id(player);
        Errands book = Errands.get(player.server);
        if (book.met(who, e.ask().id())) return Optional.empty();
        if (e.ask().kind() == Ask.Kind.HUNT || e.ask().kind() == Ask.Kind.CLEAR) {
            if (book.progress(who, e.ask().id()) < e.ask().amount()) return Optional.empty();
        } else if (!takeGoods(player, level, town.get(), e)) {
            return Optional.empty();
        }
        // Claim after the goods are accepted, before any reward callback can repeat the hand-in.
        book.done(who, e);
        Townsperson p = person.get();
        TownHaggle.memory(p, who, town.get().settlement.day).helped = true;
        long pay = Math.min(e.pay(), p.purse);   // never money from nowhere: only what they hold now
        p.purse -= pay;
        if (pay > 0) Purse.add(player, pay);
        ItemStack gift = gift(level, town.get(), p, e.gift(), Acts.of(player));
        if (!gift.isEmpty()) player.getInventory().placeItemBackInInventory(gift.copy());
        double roll = ThreadLocalRandom.current().nextDouble();
        p.relationships.put(who, Regard.move(p.relationship(who), e.regard(), Relationship.warmth.applyAsDouble(who), roll));
        Relationship.witness.felt(p, who, Relationship.Event.WORK_ORDER_DONE);
        if (e.townRegard() > 0) {
            for (Townsperson other : town.get().settlement.people) {
                if (other == p) continue;
                other.relationships.put(who, Regard.move(other.relationship(who), e.townRegard(), 0, 0));
            }
        }
        com.cybersicilian.exile_core.ask.ErrandPrizes.give(player, e.onDone());   // a prize in kind: a fishing errand pays in tackle
        SettlementData.get(player.server).setDirty();
        com.cybersicilian.exile_core.ledger.Diary.delivered(player, e.ask(), giver.getName(),
                TownErrands.subject(player, e.ask()), pay);
        return Optional.of(new Paid(pay, gift));
    }

    /** Takes the errand's goods from the player into the town's storage; false when short or there is no room. */
    private static boolean takeGoods(ServerPlayer player, ServerLevel level, SettlementData.Town town, Errand e) {
        Optional<Item> item = TownShop.goods(e.ask().want());
        TagKey<Item> tag = EconomyData.tag(e.ask().want()).orElse(null);
        int units = e.ask().remaining();
        if (item.isEmpty() || tag == null || TownErrands.held(player, e.ask().want()) < units) return false;
        if (!TownStock.put(level, town, new ItemStack(item.get(), units), true).isEmpty()) return false;
        int left = units;
        for (int i = 0; i < player.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (!s.is(tag)) continue;
            int n = Math.min(left, s.getCount());
            s.shrink(n);
            left -= n;
        }
        TownStock.put(level, town, new ItemStack(item.get(), units), false);
        return true;
    }

    /**
     * The giver's gift worth up to {@code budget} copper, taken from the town's storage: the first of their own goods
     * the town holds (their trade's product, then the town's best-stocked good), as many as the budget buys.
     */
    static ItemStack gift(ServerLevel level, SettlementData.Town town, Townsperson p, long budget, int act) {
        if (budget <= 0) return ItemStack.EMPTY;
        Settlement s = town.settlement;
        for (String good : giftGoods(s, p, act)) {
            Optional<Commodity> c = DailyTick.goods.get(good);
            if (c.isEmpty() || !c.get().canSupply(s.tier, act)) continue;
            long unit = Math.max(1, s.market.price(c.get(), s.target(c.get())));
            int units = (int) Math.min(64, budget / unit);
            if (units < 1) continue;
            ItemStack taken = TownStock.takeStack(level, town, good, units, act);
            if (!taken.isEmpty()) return taken;
        }
        return ItemStack.EMPTY;
    }

    /** What a giver gives from: what their trade makes, then the goods the town holds most of past its needs. */
    private static List<String> giftGoods(Settlement s, Townsperson p, int act) {
        List<String> out = new ArrayList<>();
        Profession trade = p.profession == null ? null : DailyTick.professions.get(p.profession);
        if (trade != null && trade.product() != null) out.add(trade.product());
        DailyTick.goods.all().stream()
                .filter(c -> c.canSupply(s.tier, act) && s.market.stock(c.id()) > s.target(c))
                .sorted((a, b) -> Double.compare(s.market.stock(b.id()) - s.target(b), s.market.stock(a.id()) - s.target(a)))
                .limit(3).map(Commodity::id).filter(id -> !out.contains(id)).forEach(out::add);
        return out;
    }
}
