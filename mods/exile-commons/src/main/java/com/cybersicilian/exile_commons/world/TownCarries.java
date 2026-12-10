package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.ask.Stars;
import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.ask.Errands;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Carries (#2726), the radiant errand whose slot is a person: a townsperson sends their town's spare goods to a named
 * townsperson in a nearby town that is short of them, both facts true in the economy. Taking it on hands the player the
 * goods out of the giver's town storage; the recipient takes them into their town's storage and pays from their own
 * purse, and both think better of the player. The ask is the giver's, so it lapses and costs regard like any errand.
 */
final class TownCarries {
    private TownCarries() {
    }

    /** The carry {@code p} of {@code home} asks with form {@code t}, or empty when no nearby town needs what home spares. */
    static Optional<Errand> compile(ServerLevel level, SettlementData.Town home, Townsperson p, Errand.Template t, long today,
                                    Set<String> tags, int regard, Stars.Table stars) {
        long posted = Errand.posted(today, t.days());
        List<SettlementData.Town> near = new ArrayList<>();
        for (SettlementData.Town o : SettlementData.get(level.getServer()).towns()) {
            if (o != home && o.dimension.equals(home.dimension) && o.center.distSqr(home.center) <= TownErrands.NEAR * TownErrands.NEAR
                    && !o.settlement.people.isEmpty()) near.add(o);
        }
        Optional<SettlementData.Town> to = Errand.pick(near, p.id, posted, TownErrands.SPREAD);
        if (to.isEmpty()) return Optional.empty();
        SettlementData.Town other = to.get();
        List<Errand.Shortage> wanted = new ArrayList<>();
        for (Errand.Shortage s : t.lacking(TownWants.shortages(other.settlement, DailyTick.goods, TownErrands.ANY_SHARE))) {
            Optional<Commodity> c = DailyTick.goods.get(s.good());
            if (c.isPresent() && home.settlement.market.stock(s.good()) > home.settlement.target(c.get())) wanted.add(s);
        }
        Optional<Errand.Shortage> good = Errand.pick(wanted, p.id, posted, TownErrands.SPREAD);
        Optional<Townsperson> who = Errand.pick(other.settlement.people.stream().filter(x -> !x.isChild(today)).toList(),
                p.id, posted, 8);
        if (good.isEmpty() || who.isEmpty()) return Optional.empty();
        double travel = Math.sqrt(other.center.distSqr(home.center));
        return Errand.compileCarry(t, good.get(), p.id, home.settlement.id, other.settlement.id, who.get().id, travel,
                who.get().purse, today, tags, regard, stars);
    }

    /** Taking a carry on: the giver hands the goods over from their town's storage (as many as it holds). */
    static void handOver(ServerPlayer player, SettlementData.Town home, Errand e) {
        ItemStack goods = TownStock.takeStack(player.serverLevel(), home, e.ask().want(), e.ask().amount());
        if (!goods.isEmpty() && !player.getInventory().add(goods.copy())) player.drop(goods.copy(), false);
    }

    /** The carries {@code player} promised to bring to {@code recipient}, still standing. */
    static List<Map.Entry<String, Errands.Promise>> to(ServerPlayer player, UUID recipient) {
        long today = WorldCalendar.today(player.server);
        List<Map.Entry<String, Errands.Promise>> out = new ArrayList<>();
        for (Map.Entry<String, Errands.Promise> e : Errands.get(player.server).promises(Characters.id(player)).entrySet()) {
            if (recipient.equals(e.getValue().to()) && e.getValue().ask().stands(today)) out.add(e);
        }
        return out;
    }

    /** Hands a carry in to its recipient: goods into their town's storage, their pay, regard with them; false if short. */
    static boolean handIn(ServerPlayer player, TownspersonEntity recipient, Errands.Promise p) {
        ServerLevel level = player.serverLevel();
        Optional<SettlementData.Town> town = recipient.talkTown(level);
        Optional<Townsperson> person = town.flatMap(t -> t.settlement.person(recipient.getUUID()));
        Ask a = p.ask();
        Optional<Item> item = TownShop.goods(a.want());
        TagKey<Item> tag = EconomyData.tag(a.want()).orElse(null);
        if (person.isEmpty() || item.isEmpty() || tag == null || TownErrands.held(player, a.want()) < a.remaining()) return false;
        if (!TownStock.put(level, town.get(), new ItemStack(item.get(), a.remaining()), true).isEmpty()) return false;
        int left = a.remaining();
        for (int i = 0; i < player.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (!s.is(tag)) continue;
            int n = Math.min(left, s.getCount());
            s.shrink(n);
            left -= n;
        }
        TownStock.put(level, town.get(), new ItemStack(item.get(), a.remaining()), false);
        Townsperson r = person.get();
        long price = DailyTick.goods.get(a.want()).map(c -> town.get().settlement.market.price(c, town.get().settlement.target(c))).orElse(0L);
        long pay = Math.min(r.purse, Math.round(a.remaining() * price * (1 + 0.1 * a.stars())));
        r.purse -= pay;
        if (pay > 0) Purse.add(player, pay);
        UUID who = Characters.id(player);
        r.relationships.put(who, Regard.move(r.relationship(who), 2 + a.stars(), 0, 0));
        Errands.get(player.server).done(who, new Errand(a, p.from(), p.to(), 0, 2 + a.stars(), p.penalty(), 0, 0, null,
                List.of(), p.onFailed()));
        SettlementData.get(player.server).setDirty();
        return true;
    }

    /** The recipient's name as the player would know them: their entity's name when loaded, else their trade. */
    static Component name(MinecraftServer server, UUID person, UUID town) {
        for (ServerLevel l : server.getAllLevels()) {
            net.minecraft.world.entity.Entity e = l.getEntity(person);
            if (e != null) return e.getName();
        }
        String trade = SettlementData.get(server).town(town).flatMap(t -> t.settlement.person(person))
                .map(x -> x.profession == null ? "townsperson" : x.profession).orElse("townsperson");
        return Component.translatableWithFallback("exile_commons.errand.the_trade", "the " + trade.replace('_', ' '), trade);
    }
}
