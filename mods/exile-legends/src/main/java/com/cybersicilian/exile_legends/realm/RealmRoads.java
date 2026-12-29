package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile.rules.world.FeederTree;
import com.cybersicilian.exile_commons.world.RegionalRoads;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownLinks;
import com.cybersicilian.exile_commons.world.TownRealms;
import com.cybersicilian.exile_core.sim.SimEvents;
import java.util.ArrayList;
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
 * so the roads follow each season's wars, revolts and new lieges. Each land first gathers its own
 * settlements under a founded capital or its largest town. Its chief connects to the holding's seat, directly or
 * through another chief. Unheld lands use Commons' local roads.
 */
final class RealmRoads {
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

    private static Optional<RegionalRoads> realm(Index ix, Holding h, Map<LandId, List<SettlementData.Town>> byLand,
                                                  Set<UUID> placed) {
        LandId seat = ix.seat(h);
        Optional<RegionalRoads> atSeat = Optional.empty();
        List<RegionalRoads> parts = new ArrayList<>();
        for (LandId land : h.lands()) {
            List<SettlementData.Town> towns = new ArrayList<>();
            for (SettlementData.Town t : byLand.getOrDefault(land, List.of())) {
                if (placed.add(t.settlement.id)) towns.add(t);
            }
            if (towns.isEmpty()) continue;
            RegionalRoads part = RegionalRoads.local(towns);
            parts.add(part);
            if (seat.equals(land)) atSeat = Optional.of(part);
        }
        for (Holding v : ix.vassals(h)) {
            Optional<RegionalRoads> part = realm(ix, v, byLand, placed);
            part.ifPresent(parts::add);
            if (atSeat.isEmpty() && part.isPresent() && ix.lands(v).contains(seat)) atSeat = part;
        }
        return parts.isEmpty() ? Optional.empty() : Optional.of(RegionalRoads.join(parts, atSeat));
    }
}
