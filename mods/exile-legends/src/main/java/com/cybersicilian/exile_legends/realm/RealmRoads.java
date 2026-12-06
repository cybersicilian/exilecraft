package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile.rules.world.FeederTree;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownLinks;
import com.cybersicilian.exile_commons.world.TownRealms;
import com.cybersicilian.exile_core.sim.SimEvents;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Realm roads in play (Ian, 2026-12-03: "Settlements in the same realm should be generally connected to each other,
 * feeding in to the capital of the parent"). While a world with a history is open, Commons reads the realms over its
 * towns from here ({@link TownRealms}) and joins each realm's towns by roads that run to the capital above them: a
 * barony's towns to its capital, the baronies' capitals to their duchy's, the duchies' to the crown's. A town stands in
 * the barony whose land it is on, read from the records the simulation last sent (as {@link RealmTrade} reads them),
 * so the roads follow each season's wars, revolts and new lieges. A holding's capital is its most-peopled town on its
 * seat's land, else the capital of the vassal that holds its seat, else its most-peopled town or vassal capital. Towns
 * on land no realm holds are in none and keep the links their reach gives them.
 */
final class RealmRoads {
    /** Most people first; between equals, the lower id. */
    private static final Comparator<SettlementData.Town> PEOPLED = Comparator
            .comparingInt((SettlementData.Town t) -> t.settlement.people.size())
            .thenComparing(t -> t.settlement.id, Comparator.reverseOrder());

    private RealmRoads() {}

    static void init() {
        SimEvents.register(new SimEvents.Listener() {
            @Override
            public void opened(MinecraftServer server, SimService.Opened o) {
                TownLinks.realms = data -> realms(server, data);
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> TownLinks.realms = TownRealms.NONE);
    }

    /** The independent realms over Commons' towns, from the records; none without a history or a simulation. */
    static List<FeederTree.Group<UUID>> realms(MinecraftServer server, SettlementData data) {
        Optional<Index> ix = RealmTrade.index(server);
        if (ix.isEmpty()) return List.of();
        Map<LandId, List<SettlementData.Town>> byLand = new HashMap<>();
        for (SettlementData.Town t : data.towns()) {
            RealmTrade.land(server, t.settlement.id).ifPresent(l -> byLand.computeIfAbsent(l, k -> new ArrayList<>()).add(t));
        }
        List<FeederTree.Group<UUID>> out = new ArrayList<>();
        Set<UUID> placed = new HashSet<>(); // a town is in one holding, even if two records claim its land
        for (Holding top : ix.get().tops()) realm(ix.get(), top, byLand, placed).ifPresent(r -> out.add(r.group()));
        return out;
    }

    /** A holding's towns as a group under its capital, with its capital's people; empty when it holds no town. */
    private record Realm(Holding holding, FeederTree.Group<UUID> group, int people) {}

    private static Optional<Realm> realm(Index ix, Holding h, Map<LandId, List<SettlementData.Town>> byLand,
                                         Set<UUID> placed) {
        List<SettlementData.Town> own = new ArrayList<>();
        for (LandId l : h.lands()) {
            for (SettlementData.Town t : byLand.getOrDefault(l, List.of())) if (placed.add(t.settlement.id)) own.add(t);
        }
        List<Realm> parts = new ArrayList<>();
        for (Holding v : ix.vassals(h)) realm(ix, v, byLand, placed).ifPresent(parts::add);
        if (own.isEmpty() && parts.isEmpty()) return Optional.empty();

        LandId seat = ix.seat(h);
        Optional<SettlementData.Town> atSeat = byLand.getOrDefault(seat, List.of()).stream().filter(own::contains)
                .max(PEOPLED);
        UUID capital;
        int people;
        if (atSeat.isPresent()) {
            capital = atSeat.get().settlement.id;
            people = atSeat.get().settlement.people.size();
        } else {
            Optional<Realm> seatPart = parts.stream().filter(p -> ix.lands(p.holding()).contains(seat)).findFirst();
            Optional<SettlementData.Town> bigTown = own.stream().max(PEOPLED);
            Optional<Realm> bigPart = parts.stream().max(Comparator.comparingInt(Realm::people));
            if (seatPart.isPresent()) {
                capital = seatPart.get().group().capital();
                people = seatPart.get().people();
            } else if (bigTown.isPresent() && (bigPart.isEmpty()
                    || bigTown.get().settlement.people.size() >= bigPart.get().people())) {
                capital = bigTown.get().settlement.id;
                people = bigTown.get().settlement.people.size();
            } else {
                capital = bigPart.get().group().capital();
                people = bigPart.get().people();
            }
        }
        List<UUID> places = own.stream().map(t -> t.settlement.id).toList();
        List<FeederTree.Group<UUID>> groups = parts.stream().map(Realm::group).toList();
        return Optional.of(new Realm(h, new FeederTree.Group<>(capital, places, groups), people));
    }
}
