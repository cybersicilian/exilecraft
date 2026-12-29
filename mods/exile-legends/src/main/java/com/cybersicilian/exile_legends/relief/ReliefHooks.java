package com.cybersicilian.exile_legends.relief;

import com.cybersicilian.exile.rules.story.Blow;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Words;
import com.cybersicilian.exile_core.world.weather.WeatherEvents;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.Memory;
import com.cybersicilian.exile_legends.folk.Towns;
import com.cybersicilian.exile_legends.pace.PaceHooks;
import com.cybersicilian.exile_legends.pace.TownPace;
import com.cybersicilian.exile_legends.reeve.Ask;
import com.cybersicilian.exile_legends.reeve.ReeveData;
import com.cybersicilian.exile_legends.reeve.ReeveHooks;
import com.cybersicilian.exile_legends.relief.ReliefRules.Disaster;
import com.cybersicilian.exile_legends.roads.RoadLinks;
import com.cybersicilian.exile_legends.roads.RoadPlanner;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Disasters in the life of a town ({@link ReliefRules} has the numbers). Core's {@link WeatherEvents} say where fire,
 * flood and funnel go; when one reaches a town, the town loses stores and safety, its people remember it, the
 * Chronicle records it, and relief asks go up on its notice board. Relief brought is the warmest regard a town has
 * to give, and the towns linked to it by road hear of it; relief that never comes leaves the town feeling abandoned.
 */
public final class ReliefHooks implements TownEvents.Listener {
    public static final ReliefHooks INSTANCE = new ReliefHooks();
    /** Players within this many blocks of a struck town's hall hear of it. */
    static final int HEARD_WITHIN = 384;

    private ReliefHooks() {}

    public static void init() {
        WeatherEvents.listen(ReliefHooks::heard);
        TownEvents.register(INSTANCE);
        com.cybersicilian.exile_commons.town.Migration.ties =
                (a, b) -> Towns.server().map(s -> TownTies.get(s).standing(a, b)).orElse(0);
    }

    static Optional<Disaster> disaster(WeatherEvents.Kind kind) {
        return switch (kind) {
            case WILDFIRE_LIT, WILDFIRE_BURNS -> Optional.of(Disaster.WILDFIRE);
            case FLOOD_RISES -> Optional.of(Disaster.FLOOD);
            case TORNADO -> Optional.of(Disaster.TORNADO);
            default -> Optional.empty();
        };
    }

    static void heard(WeatherEvents.Event e) {
        Optional<Disaster> d = disaster(e.kind());
        if (d.isEmpty()) return;
        MinecraftServer server = e.level().getServer();
        SettlementData.get(server).townAt(e.level(), e.pos()).ifPresent(t -> strike(server, t, d.get(), e.size()));
    }

    /** A disaster reaches a town. False when the town is still reeling from one of the same kind. */
    public static boolean strike(MinecraftServer server, SettlementData.Town town, Disaster d, int size) {
        Settlement s = town.settlement;
        ReeveData data = ReeveData.get(server);
        long day = Towns.day(server);
        String key = s.id + "/" + d.word;
        if (!ReliefRules.fresh(data.struck().get(key), day)) return false;
        data.struck().put(key, day);
        ReliefRules.Struck hit = ReliefRules.strike(d, size, s.market.stockView(), s.population());
        hit.lost().forEach((c, n) -> s.market.addStock(c, -n));
        SettlementData.get(server).incident(town, com.cybersicilian.exile_commons.finance.Perils.Cause.valueOf(d.name()),
                server.overworld().getDayTime()/24000L,hit.lost().values().stream().mapToLong(Integer::longValue).sum());
        s.safety = Math.max(0, s.safety - hit.safetyHit());
        SettlementData.get(server).setDirty();
        if (d != Disaster.SACK) { // a sack's pace is its invasion's, counted when it ends
            TownPace pace = TownPace.get(server); // counted, never held (#1718)
            pace.blow(s.id, Blow.DISASTER, d.word);
            pace.hurt(s.id, PaceHooks.DISASTER);
        }
        FolkData folk = FolkData.get(server);
        for (Folk f : folk.ofTown(s.id)) f.remember(new Memory("disaster", -3, day, 6, null, d.word), day);
        folk.setDirty();
        for (ReliefRules.Need n : hit.relief()) {
            data.asks().add(new Ask(data.newId(), s.id, n.commodity(), n.amount(), day, day + ReliefRules.RELIEF_DAYS, d.word));
        }
        data.setDirty();
        Towns.chronicle(server, town, "disaster_" + d.word, Map.of("town", s.name), List.of(), true);
        neighboursAid(server, town, data.relief(s.id));
        tell(server, town, s.name, Component.translatable("exile_legends.relief.struck." + d.word, s.name));
        return true;
    }

    /**
     * A lost invasion sacks the town (docs/invasions-and-defense.md, Sacked; #555, #1909): handled like a disaster, a
     * share of every store taken and two relief asks on its notice board, so friends can rally to it.
     */
    public static boolean sacked(MinecraftServer server, SettlementData.Town town) {
        return strike(server, town, Disaster.SACK, 1);
    }

    /** After Commons' daily step: relief that has run out of time closes, met or not. */
    @Override
    public void dayStepped(Settlement s, Settlement.DayReport report) {
        Optional<MinecraftServer> server = Towns.server();
        if (server.isEmpty()) return;
        Optional<SettlementData.Town> town = Towns.town(server.get(), s);
        if (town.isEmpty()) return;
        ReeveData data = ReeveData.get(server.get());
        long day = Towns.day(server.get());
        for (Ask a : data.relief(s.id)) {
            if (!a.expired(day)) continue;
            data.asks().remove(a);
            data.setDirty();
            closed(server.get(), town.get(), a, false);
        }
    }

    /**
     * A relief ask closes, met (from the notice board) or lapsed: every giver is thanked by the share they brought;
     * met relief is remembered by name and travels down the roads; lapsed relief that got little leaves the town
     * feeling left to it and lowers its standing with each road neighbour.
     */
    public static void closed(MinecraftServer server, SettlementData.Town town, Ask ask, boolean met) {
        Settlement s = town.settlement;
        long day = Towns.day(server);
        String what = ReeveHooks.what(ask);
        List<UUID> relievers = new ArrayList<>();
        for (Map.Entry<UUID, Integer> g : ask.givers.entrySet()) {
            Optional<Relationship.Event> ev = ReliefRules.reward(met, g.getValue(), ask.amount);
            if (ev.isEmpty()) continue;
            for (Townsperson p : s.people) p.feel(g.getKey(), ev.get());
            if (ev.get() == Relationship.Event.RELIEF) relievers.add(g.getKey());
        }
        FolkData folk = FolkData.get(server);
        if (met) {
            if (ReeveData.get(server).relief(s.id).isEmpty()) TownPace.get(server).relieved(s.id);
            for (UUID who : relievers) {
                for (Folk f : folk.ofTown(s.id)) f.remember(new Memory("relief", 6, day, 10, who, ask.relief), day);
                for (SettlementData.Town n : neighbours(server, town)) {
                    for (Townsperson p : n.settlement.people) p.feel(who, Relationship.Event.LIKED_GIFT);
                }
            }
            Towns.chronicle(server, town, "relief_brought", Map.of("who", names(server, relievers), "town", s.name,
                    "disaster", ask.relief, "what", what), relievers, true);
        } else if (ReliefRules.abandoned(ask.delivered, ask.amount)) {
            for (Folk f : folk.ofTown(s.id)) f.remember(new Memory("relief_unmet", -4, day, 8, null, ask.relief), day);
            s.community = Math.max(0, s.community - ReliefRules.COMMUNITY_HIT);
            TownPace.get(server).hurt(s.id, PaceHooks.RELIEF_LAPSED);
            TownTies ties = TownTies.get(server); // the road neighbours let it down
            for (SettlementData.Town n : neighbours(server, town)) ties.lower(s.id, n.settlement.id, ReliefRules.LAPSE_STANDING);
            Towns.chronicle(server, town, "relief_lapsed", Map.of("town", s.name, "disaster", ask.relief, "what", what),
                    List.of(), false);
        }
        folk.setDirty();
        SettlementData.get(server).setDirty();
    }

    /**
     * Neighbours send aid (#511): each town on the road with stock above its own target sends part of its surplus
     * toward the struck town's relief asks, up to half of each ask, and the two towns' standing rises. Goods move
     * between the towns' market stocks at once; the carts are the road's own traffic.
     */
    static void neighboursAid(MinecraftServer server, SettlementData.Town town, List<Ask> asks) {
        Settlement s = town.settlement;
        TownTies ties = TownTies.get(server);
        for (SettlementData.Town n : neighbours(server, town)) {
            Settlement from = n.settlement;
            List<String> sent = new ArrayList<>();
            for (Ask a : asks) {
                Optional<com.cybersicilian.exile_commons.economy.Commodity> c = DailyTick.goods.get(a.commodity);
                if (c.isEmpty()) continue;
                int aided = a.delivered - a.givers.values().stream().mapToInt(Integer::intValue).sum();
                int amount = ReliefRules.aid(from.market.stock(a.commodity), from.target(c.get()), a.amount, aided);
                if (amount <= 0) continue;
                from.market.addStock(a.commodity, -amount);
                s.market.addStock(a.commodity, amount);
                a.delivered += amount;
                sent.add(amount + " " + a.commodity);
            }
            if (sent.isEmpty()) continue;
            ties.raise(s.id, from.id, ReliefRules.AID_STANDING);
            Towns.chronicle(server, town, "relief_sent", Map.of("from", from.name, "town", s.name,
                    "what", String.join(" and ", sent)), List.of(), false);
        }
        ReeveData.get(server).setDirty();
        SettlementData.get(server).setDirty();
    }

    /** The towns joined to this one by road, rail or river (Legends' road links). */
    static List<SettlementData.Town> neighbours(MinecraftServer server, SettlementData.Town town) {
        SettlementData data = SettlementData.get(server);
        UUID id = town.settlement.id;
        List<SettlementData.Town> out = new ArrayList<>();
        for (RoadPlanner.LinkView l : RoadLinks.source.links(data)) {
            UUID other = l.a().equals(id) ? l.b() : l.b().equals(id) ? l.a() : null;
            if (other != null) data.town(other).ifPresent(out::add);
        }
        return out;
    }

    static String names(MinecraftServer server, List<UUID> people) {
        List<String> out = new ArrayList<>();
        for (UUID u : people) {
            ServerPlayer online = Characters.awake(server, u);
            String name = online != null ? Characters.name(online)
                    : server.getProfileCache() == null ? null
                    : server.getProfileCache().get(u).map(GameProfile::getName).orElse(null);
            out.add(name == null ? "a traveller" : name);
        }
        if (out.isEmpty()) return "travellers";
        if (out.size() == 1) return out.get(0);
        return String.join(", ", out.subList(0, out.size() - 1)) + " and " + out.get(out.size() - 1);
    }

    /** News from a struck town: a sealed letter from its reeve to every player within reach (docs/feedback.md). */
    private static void tell(MinecraftServer server, SettlementData.Town town, String townName, Component line) {
        ServerLevel level = Towns.level(server, town);
        double r2 = (double) HEARD_WITHIN * HEARD_WITHIN;
        for (ServerPlayer p : level.players()) {
            if (p.blockPosition().distSqr(town.center) <= r2) Words.letter(p, townName, "The reeve of " + townName, line);
        }
    }
}
