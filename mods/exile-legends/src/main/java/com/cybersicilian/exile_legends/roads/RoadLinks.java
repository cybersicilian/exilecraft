package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Which towns are joined by a link: the links Commons keeps and builds ({@link SettlementData#links()}, #171), as
 * far as they carry anything today ({@link Transport.Link#inRange()}), with the kind actually built. {@link #source}
 * stays swappable for tests. {@link #route} gives the road a traveler walks between two linked towns.
 */
public final class RoadLinks {
    @FunctionalInterface
    public interface Source {
        List<RoadPlanner.LinkView> links(SettlementData data);
    }

    public static volatile Source source = RoadLinks::saved;

    private RoadLinks() {
    }

    /**
     * The road between two towns as walked from {@code from}: the link's route turned to start there, or null when
     * the towns have no link or it has no route yet (the traveler walks the straight line).
     */
    @javax.annotation.Nullable
    public static Route route(SettlementData data, java.util.UUID from, java.util.UUID to) {
        if (from == null || to == null || from.equals(to)) return null;
        for (Transport.Link link : data.links()) {
            if (link.route == null || !(link.a.equals(from) && link.b.equals(to) || link.a.equals(to) && link.b.equals(from))) continue;
            return link.a.equals(from) ? link.route : REVERSED.computeIfAbsent(link.route, Route::reversed);
        }
        return null;
    }

    /**
     * Each link route walked backwards, made once (#2872). Keyed by the route itself, by identity ({@link Route} keeps
     * Object's equality): routes are immutable and a road edit sets a new one on the link, so an edit is a new key and
     * the old pair is dropped with its route. Never holds a route alive.
     */
    private static final Map<Route, Route> REVERSED = Collections.synchronizedMap(new WeakHashMap<>());

    public static List<RoadPlanner.LinkView> saved(SettlementData data) {
        List<RoadPlanner.LinkView> out = new ArrayList<>();
        for (Transport.Link link : data.links()) {
            if (!link.inRange()) continue;
            out.add(new RoadPlanner.LinkView(link.a, link.b, link.length,
                    link.built.name().toLowerCase(Locale.ROOT), link.built.cargoPerDay));
        }
        return out;
    }
}
