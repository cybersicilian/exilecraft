package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.compat.CommonsTowns;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * The spots a town's raised buildings give its people (#2519; Millénaire's building positions): a blueprint stage's
 * points, turned and set where its site stands. Three kinds are wired into the town: a store point's container counts
 * among the town's stores wherever the building stands ({@code TownGrowth.stores}); the stations by a work point are
 * worked by the town's tradespeople however far from the centre ({@code TradeStations}); and a stall point is where a
 * shopkeeper of the building's trade stands at the market hour when the town has no Market Hall
 * ({@code CommonsTowns.installStalls}). The hall fittings use the ledger and door.
 * Only stages that stand count: a stage going up gives nothing until it is finished.
 */
public final class SitePoints {
    /** Point kinds whose container is one of the town's stores (Millénaire's main and locked chests). */
    public static final Set<String> STORES = Set.of("store", "locked_store");
    /** Point kinds a tradesperson works at (his crafting spot, and the furnace marker the converter sets a campfire on). */
    public static final Set<String> WORK = Set.of("work", "furnace");
    /** Where a shopkeeper stands to sell (his selling spot). */
    public static final Set<String> STALL = Set.of("stall");

    private SitePoints() {
    }

    /** A point standing in the world: its kind, where it is, and the blueprint of the building it belongs to. */
    public record At(String kind, BlockPos pos, Blueprint blueprint) {
    }

    /**
     * The points of what stands of {@code site}: every stage raised so far, turned and set as the site is. {@code work}
     * is the site's work under way, if any: the stage it raises does not stand yet.
     */
    public static List<At> of(TownBuilds.Site site, @Nullable TownBuilds.Work work) {
        Optional<Blueprint> bp = Blueprints.INSTANCE.get(site.blueprint);
        Optional<Blueprint.Variant> v = bp.flatMap(b -> b.variant(site.variant));
        Optional<Blueprint.Stage> first = v.flatMap(x -> x.stage(0));
        if (first.isEmpty()) return List.of();
        int last = work != null && work.stage == site.stage ? site.stage - 1 : site.stage;
        List<At> out = new ArrayList<>();
        for (int n = 0; n <= last; n++) {
            Optional<Blueprint.Stage> st = v.get().stage(n);
            if (st.isEmpty()) break;
            for (Blueprint.Point p : st.get().points()) {
                out.add(new At(p.kind(), StageSteps.place(site.origin, site.rotation, first.get().size(), p.pos()), bp.get()));
            }
        }
        return out;
    }

    /** Dedicated Town Hall rooms can be down the street from the original hall. Use their rotated points. */
    static Optional<BlockPos> hall(TownBuilds.Town t, CommonsTowns.View town, String kind) {
        return t.sites.values().stream().filter(s -> s.complete && TownPlan.townHall(s.blueprint))
                .flatMap(s -> of(s, t.works.get(s.id)).stream())
                .filter(p -> p.kind().equals(kind)).map(At::pos)
                .filter(p -> town.contains(p.getX(), p.getZ()))
                .min(Comparator.comparingDouble(p -> p.distSqr(town.hall())));
    }

    /** Every point of one of {@code kinds} in a town's raised buildings. */
    public static List<At> of(TownBuilds.Town town, Set<String> kinds) {
        List<At> out = new ArrayList<>();
        for (TownBuilds.Site s : town.sites.values()) {
            for (At p : of(s, town.works.get(s.id))) if (kinds.contains(p.kind())) out.add(p);
        }
        return out;
    }

    /** Every point of one of {@code kinds} in the raised buildings of the town {@code town} in {@code level}. */
    public static List<At> of(ServerLevel level, UUID town, Set<String> kinds) {
        return TownBuilds.get(level).existing(town).map(t -> of(t, kinds)).orElse(List.of());
    }

    /** A selling spot in the town's raised market building (a storehouse with stalls, {@link Blueprint#STOREHOUSES}), if it has one. */
    public static Optional<BlockPos> market(ServerLevel level, UUID town) {
        return of(level, town, STALL).stream().filter(p -> Blueprint.STOREHOUSES.contains(p.blueprint().id().getPath()))
                .map(At::pos).findFirst();
    }

    /** The first stall in the town's raised buildings that houses one of {@code trades} (their Commons trade ids). */
    public static Optional<BlockPos> stall(ServerLevel level, UUID town, Collection<String> trades) {
        for (At p : of(level, town, STALL)) {
            for (String t : trades) if (p.blueprint().trades().contains(t)) return Optional.of(p.pos());
        }
        return Optional.empty();
    }
}
