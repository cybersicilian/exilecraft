package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.world.FeederTree;
import com.cybersicilian.exile_commons.world.SettlementData.Town;
import java.util.Comparator;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.Optional;
import java.util.UUID;

/** A region's local roads, or the roads joining its chiefs to a higher seat. */
public record RegionalRoads(Town chief, FeederTree.Group<UUID> group) {
    private static final Comparator<Town> PRIORITY = Comparator.comparing((Town t) -> t.capital)
            .thenComparingInt(t -> t.settlement.people.size())
            .thenComparing(t -> t.settlement.id, Comparator.reverseOrder());

    /** A founded capital takes precedence even while its households are still moving in. */
    public static RegionalRoads local(List<Town> towns) {
        Town chief = towns.stream().max(PRIORITY).orElseThrow();
        return new RegionalRoads(chief, FeederTree.Group.of(chief.settlement.id,
                towns.stream().map(t -> t.settlement.id).toList()));
    }

    /** Roads outside the recorded holdings. Pending region keys are retried on the next daily step. */
    static List<FeederTree.Group<UUID>> unheld(Iterable<Town> towns, Set<UUID> held,
                                              Function<Town, Optional<String>> lookup) {
        record Region(String dimension, String key) {}
        Map<Region, List<Town>> regions = new HashMap<>();
        for (Town t : towns) {
            if (held.contains(t.settlement.id)) continue;
            lookup.apply(t).ifPresent(key -> regions.computeIfAbsent(new Region(t.dimension, key),
                    k -> new ArrayList<>()).add(t));
        }
        return regions.values().stream().filter(group -> group.size() > 1)
                .map(RegionalRoads::local).map(RegionalRoads::group).toList();
    }

    /** Only chiefs join the next tier. The recorded seat wins whenever it has a living town. */
    public static RegionalRoads join(List<RegionalRoads> parts, Optional<RegionalRoads> seat) {
        Town chief = seat.map(RegionalRoads::chief)
                .orElseGet(() -> parts.stream().map(RegionalRoads::chief).max(PRIORITY).orElseThrow());
        return new RegionalRoads(chief, new FeederTree.Group<>(chief.settlement.id, List.of(),
                parts.stream().map(RegionalRoads::group).toList()));
    }
}
