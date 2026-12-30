package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.trade.TradeLaw;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import com.cybersicilian.exile.rules.sim.Prehistory;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_core.sim.SimEvents;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The realms' law on the roads in play (docs/realms.md R3; the rules' {@link TradeLaw}): while a world with a history
 * is open, Commons' trade between towns goes by it. Goods entering another realm pay its toll, a share of the price,
 * kept by the town they enter (the realm's customs post); a war or an embargo shuts the way; towns of one realm, allies
 * and land no realm holds trade free. Read from the records the simulation last sent, so it follows each season's wars
 * and pacts. Without a simulation or a history the roads stay free, as before.
 */
public final class RealmTrade {
    /** The towns the records were opened with, which the realms' standing is read on (until #1845). */
    private static Optional<WorldView> towns = Optional.empty();
    /** The lands and turn config of this world's history, built once it is first needed. */
    private static SimService.Spec spec;
    /** The records {@link #index} was built from: a new season's records build a new one. */
    private static RealmState read;
    private static Index index;
    /** Each Commons town's land, once found. */
    private static final Map<UUID, LandId> LANDS = new HashMap<>();

    private RealmTrade() {}

    /** The cached view includes player orders, which can change between simulation seasons. */
    static void ordersChanged() {
        index = null;
    }

    static void init() {
        SimEvents.register(new SimEvents.Listener() {
            @Override
            public void opened(MinecraftServer server, SimService.Opened o) {
                towns = Optional.of(o.towns());
                read = null;
                index = null;
                TownTrade.setLaw(new TownTrade.Law() {
                    @Override public TownTrade.Terms terms(TownTrade.Stall seller, TownTrade.Stall buyer) {
                        return RealmTrade.terms(server, seller, buyer);
                    }
                    @Override public boolean crownSeat(UUID town) {
                        return index(server).flatMap(ix -> land(server, town)
                                .map(id -> RealmCredit.crownSeat(ix, id))).orElse(false);
                    }
                });
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            TownTrade.setLaw(TownTrade.Law.FREE);
            towns = Optional.empty();
            spec = null;
            read = null;
            index = null;
            LANDS.clear();
        });
    }

    /** The terms for goods going from the seller's town into the buyer's. */
    static TownTrade.Terms terms(MinecraftServer server, TownTrade.Stall seller, TownTrade.Stall buyer) {
        Optional<Index> ix = index(server);
        Optional<LandId> from = land(server, seller.id());
        Optional<LandId> to = land(server, buyer.id());
        if (ix.isEmpty() || from.isEmpty() || to.isEmpty()) return TownTrade.Terms.FREE;
        TradeLaw.Passage p = TradeLaw.between(ix.get(), from.get(), to.get());
        return switch (p.kind()) {
            case OPEN -> TownTrade.Terms.FREE;
            case CLOSED -> TownTrade.Terms.CLOSED;
            case TOLLED -> new TownTrade.Terms(true, 0, p.tollPermille(), buyer.market());
        };
    }

    /** The records the simulation last sent, read on this world's lands; empty without a history or a simulation. */
    static Optional<Index> index(MinecraftServer server) {
        Optional<RealmState> records = ExileServices.sim().records();
        Optional<RealmData.Made> made = RealmData.get(server).made();
        Optional<Prehistory.Ages> ages = RealmPeoples.INSTANCE.ages();
        if (records.isEmpty() || made.isEmpty() || ages.isEmpty() || towns.isEmpty()) return Optional.empty();
        if (index == null || read != records.get()) {
            if (spec == null) spec = Prehistory.spec(server.overworld().getSeed(), made.get().survey(),
                    RealmPeoples.INSTANCE.peoples(), PeopleNames.peoples(), ages.get());
            WorldView w = new WorldView(spec.lands(), towns.get().towns(), towns.get().ties(), List.of(), List.of(),
                    RealmOrders.allQueued(), List.of());
            index = new Index(records.get(), w, Geo.of(spec.lands()), spec.config());
            read = records.get();
        }
        return Optional.of(index);
    }

    /** The land a Commons town stands on, if it is in the overworld the history surveyed. */
    public static Optional<LandId> land(MinecraftServer server, UUID town) {
        LandId known = LANDS.get(town);
        if (known != null) return Optional.of(known);
        String overworld = Level.OVERWORLD.location().toString();
        for (SettlementData.Town t : SettlementData.get(server).towns()) {
            if (!t.settlement.id.equals(town) || !t.dimension.equals(overworld)) continue;
            Optional<LandId> found = landAt(server, server.overworld(), t.center).map(Land::id);
            found.ifPresent(l -> LANDS.put(town, l));
            return found;
        }
        return Optional.empty();
    }

    /** The surveyed land at a place in the overworld; the Chronicle names places by it too ({@code PlaceNames}). */
    public static Optional<Land> landAt(MinecraftServer server, ServerLevel level, BlockPos at) {
        Optional<RealmData.Made> made = RealmData.get(server).made();
        if (made.isEmpty() || level.dimension() != Level.OVERWORLD) return Optional.empty();
        Optional<String> region = ExileServices.lands().regionAt(level, at);
        if (region.isEmpty()) return Optional.empty();
        return made.get().survey().lands().stream().filter(l -> l.regionKey().equals(region.get())).findFirst();
    }
}
