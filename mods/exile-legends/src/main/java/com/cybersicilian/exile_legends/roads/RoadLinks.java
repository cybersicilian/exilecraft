package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Which towns are joined by a link. Commons' {@link Transport} decides kinds, ranges and cargo but does not save
 * links yet, so this derives them: every pair of towns in one dimension whose path (straight line plus a fifth for
 * the way roads bend) is within the range of the best kind the two could have. Replace {@link #source} once Commons
 * keeps its links.
 */
public final class RoadLinks {
    /** Paths wind; a link's length is the straight distance times this. */
    public static final double DETOUR = 1.2;

    @FunctionalInterface
    public interface Source {
        List<RoadPlanner.LinkView> links(SettlementData data);
    }

    public static volatile Source source = RoadLinks::derive;

    private RoadLinks() {
    }

    public static List<RoadPlanner.LinkView> derive(SettlementData data) {
        List<SettlementData.Town> towns = new ArrayList<>();
        data.towns().forEach(towns::add);
        List<RoadPlanner.LinkView> out = new ArrayList<>();
        for (int i = 0; i < towns.size(); i++) {
            for (int j = i + 1; j < towns.size(); j++) {
                SettlementData.Town a = towns.get(i), b = towns.get(j);
                if (!a.dimension.equals(b.dimension)) continue;
                double dist = Math.hypot(a.center.getX() - b.center.getX(), a.center.getZ() - b.center.getZ());
                int length = (int) Math.round(dist * DETOUR);
                Transport.Link link = new Transport.Link(a.settlement.id, b.settlement.id, length);
                Transport.Kind kind = Transport.best(link, new Transport.Ends(a.settlement.tier, a.settlement.features,
                        b.settlement.tier, b.settlement.features, 0, false));
                if (length > kind.range) continue;
                out.add(new RoadPlanner.LinkView(a.settlement.id, b.settlement.id, length,
                        kind.name().toLowerCase(Locale.ROOT), kind.cargoPerDay));
            }
        }
        return out;
    }
}
