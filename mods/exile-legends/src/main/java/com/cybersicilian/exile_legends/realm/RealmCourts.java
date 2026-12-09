package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.crime.RealmLaw;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile_commons.law.Courts;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The courts over a town, read from the realms' records for Commons' law ({@link Courts}, docs/crime/realm.md): the
 * barony whose land the town stands on, then each liege above it, up to {@link RealmLaw#MAX_DEPTH}. A court is a
 * holding: its id is fixed by the holding's, its name the holding's rank and seat land ("the Duchy of Velmark"), its
 * seat the most peopled town on that land, where its dungeon is dug. Read again whenever a season's records arrive.
 * Without a history or a simulation every town stands alone, as before.
 */
final class RealmCourts implements Courts.Provider {
    static final RealmCourts INSTANCE = new RealmCourts();

    /** The records the caches below were read from. */
    private Index built;
    private final Map<UUID, List<Courts.Court>> byTown = new HashMap<>();
    private final Map<LandId, List<Courts.Court>> byLand = new HashMap<>();
    /** Each town's land: fixed for a world, so kept across seasons. */
    private final Map<UUID, Optional<LandId>> townLand = new HashMap<>();

    private RealmCourts() {}

    static void init() {
        Courts.install(INSTANCE);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> INSTANCE.reset());
    }

    @Override
    public synchronized List<Courts.Court> over(ServerLevel level, UUID town) {
        MinecraftServer server = level.getServer();
        Optional<Index> ix = fresh(server);
        if (ix.isEmpty()) return List.of();
        List<Courts.Court> known = byTown.get(town);
        if (known != null) return known;
        List<Courts.Court> out = landOf(server, town).map(l -> onLand(server, ix.get(), l)).orElse(List.of());
        byTown.put(town, out);
        return out;
    }

    @Override
    public synchronized List<Courts.Court> at(ServerLevel level, BlockPos pos) {
        MinecraftServer server = level.getServer();
        Optional<Index> ix = fresh(server);
        if (ix.isEmpty()) return List.of();
        return RealmTrade.landAt(server, level, pos).map(l -> onLand(server, ix.get(), l.id())).orElse(List.of());
    }

    /** The records now, the caches dropped when they are a new season's. */
    private Optional<Index> fresh(MinecraftServer server) {
        Optional<Index> ix = RealmTrade.index(server);
        if (ix.isPresent() && ix.get() != built) {
            built = ix.get();
            byTown.clear();
            byLand.clear();
        }
        return ix;
    }

    /** The barony holding {@code land} and its lieges, nearest first. */
    private List<Courts.Court> onLand(MinecraftServer server, Index ix, LandId land) {
        List<Courts.Court> known = byLand.get(land);
        if (known != null) return known;
        List<Courts.Court> out = new ArrayList<>(RealmLaw.MAX_DEPTH);
        Optional<Holding> h = ix.barony(land);
        for (int depth = 1; h.isPresent() && depth <= RealmLaw.MAX_DEPTH; depth++) {
            out.add(court(server, ix, h.get(), depth));
            h = h.get().liege().map(ix::holding);
        }
        List<Courts.Court> kept = List.copyOf(out);
        byLand.put(land, kept);
        return kept;
    }

    private Courts.Court court(MinecraftServer server, Index ix, Holding h, int depth) {
        UUID id = UUID.nameUUIDFromBytes(("exile_legends:court/" + h.id().v()).getBytes(StandardCharsets.UTF_8));
        LandId seat = ix.seat(h);
        Component name = Component.translatable("exile_legends.court." + h.rank().name().toLowerCase(Locale.ROOT),
                landName(server, seat));
        return new Courts.Court(id, name, depth, seatTown(server, seat));
    }

    private static String landName(MinecraftServer server, LandId land) {
        return RealmData.get(server).made().flatMap(m -> m.survey().lands().stream()
                .filter(l -> l.id().equals(land)).findFirst()).map(Land::name).orElse("?");
    }

    /** The most peopled town in the overworld on {@code land}: where the court sits and keeps its dungeon. */
    private Optional<UUID> seatTown(MinecraftServer server, LandId land) {
        SettlementData.Town best = null;
        for (SettlementData.Town t : SettlementData.get(server).towns()) {
            if (landOf(server, t.settlement.id).filter(land::equals).isEmpty()) continue;
            if (best == null || t.settlement.population() > best.settlement.population()) best = t;
        }
        return Optional.ofNullable(best).map(t -> t.settlement.id);
    }

    private Optional<LandId> landOf(MinecraftServer server, UUID town) {
        return townLand.computeIfAbsent(town, id -> {
            String overworld = Level.OVERWORLD.location().toString();
            return SettlementData.get(server).town(id).filter(t -> t.dimension.equals(overworld))
                    .flatMap(t -> RealmTrade.landAt(server, server.overworld(), t.center)).map(Land::id);
        });
    }

    private synchronized void reset() {
        built = null;
        byTown.clear();
        byLand.clear();
        townLand.clear();
    }
}
