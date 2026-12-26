package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Errand;
import com.cybersicilian.exile.rules.ask.Stars;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.town.Absences;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.ask.Errands;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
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

/**
 * Carries (#2726), the radiant errand whose slot is a person: a townsperson sends their town's spare goods to a named
 * townsperson in a nearby town that is short of them, both facts true in the economy. Taking it on hands the player the
 * goods out of the giver's town storage; the recipient takes them into their town's storage and pays from their own
 * purse. Only the recipient awards regard. The ask is the giver's, so it lapses and costs regard like any errand.
 */
final class TownCarries {
    private TownCarries() {
    }

    /** The carry {@code p} of {@code home} asks with form {@code t}, or empty when no nearby town needs what home spares. */
    static Optional<Errand> compile(ServerLevel level, SettlementData.Town home, Townsperson p, Errand.Template t, long today,
                                    Set<String> tags, int regard, Stars.Table stars) {
        long posted = Errand.posted(today, t.days());
        List<SettlementData.Town> near = new ArrayList<>();
        SettlementData data = SettlementData.get(level.getServer());
        Errands book = Errands.get(level.getServer());
        if (home.returning != null || !t.open(tags, regard)) return Optional.empty();
        for (SettlementData.Town o : data.towns()) {
            if (o != home && o.dimension.equals(home.dimension) && o.center.distSqr(home.center) <= TownErrands.NEAR * TownErrands.NEAR
                    && !o.settlement.people.isEmpty() && CarryRoute.room(data, book, home.settlement, o.settlement, today) > 0) near.add(o);
        }
        if (near.isEmpty()) return Optional.empty();
        Optional<Errand> provision = CarryRoute.provisions(level, home, near, p, t, today, tags, regard, stars);
        if (provision.isPresent()) return provision;
        Optional<SettlementData.Town> to = Errand.pick(near, p.id, posted, TownErrands.SPREAD);
        if (to.isEmpty()) return Optional.empty();
        SettlementData.Town other = to.get();
        List<Errand.Shortage> wanted = new ArrayList<>();
        Map<String, Integer> load = new java.util.HashMap<>();
        int room = CarryRoute.room(data, book, home.settlement, other.settlement, today);
        for (Errand.Shortage s : t.lacking(TownWants.shortages(other.settlement, DailyTick.goods, TownErrands.ANY_SHARE))) {
            Optional<Commodity> c = DailyTick.goods.get(s.good());
            if (c.isEmpty() || c.get().food()) continue;
            int units = Math.min(64, Math.min(Errand.units(t, s), room));
            units = Math.min(units, CarryRoute.spare(home.settlement, c.get()));
            units = Math.min(units, CarryRoute.gap(book, other.settlement, c.get(), today));
            if (units <= 0) continue;
            units = Math.min(units, CarryTransfer.available(level, home, s.good(), false).getCount());
            if (units <= 0) continue;
            wanted.add(s);
            load.put(s.good(), units);
        }
        Optional<Errand.Shortage> good = Errand.pick(wanted, p.id, posted, TownErrands.SPREAD);
        Optional<Townsperson> who = Errand.pick(other.settlement.people.stream()
                .filter(x -> !x.isChild(today) && !Absences.away(other.settlement, x)
                        && CarryRoute.pay(book, other.settlement, x, today) > 0).toList(),
                p.id, posted, 8);
        if (good.isEmpty() || who.isEmpty()) return Optional.empty();
        double travel = Math.sqrt(other.center.distSqr(home.center));
        return Errand.compileCarry(t, good.get(), p.id, home.settlement.id, other.settlement.id, who.get().id, travel,
                CarryRoute.pay(book, other.settlement, who.get(), today), today, tags, regard, stars, load.get(good.get().good()))
                .filter(x -> x.pay() > 0);
    }

    /** The carries {@code player} promised to bring to {@code recipient}, still standing. */
    static List<Map.Entry<String, Errands.Promise>> to(ServerPlayer player, UUID recipient) {
        long today = WorldCalendar.today(player.server);
        List<Map.Entry<String, Errands.Promise>> out = new ArrayList<>();
        for (Map.Entry<String, Errands.Promise> e : Errands.get(player.server).promises(Characters.id(player)).entrySet()) {
            if (recipient.equals(e.getValue().to()) && e.getValue().ask().stands(today)) out.add(e);
        }
        out.sort(java.util.Comparator.<Map.Entry<String, Errands.Promise>, Boolean>comparing(
                e -> !CarryTransfer.ready(player, e.getValue())).thenComparingLong(e -> e.getValue().due())
                .thenComparing(Map.Entry::getKey));
        return out;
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
