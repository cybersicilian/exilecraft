package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.role.growth.SiteScore;
import com.cybersicilian.exile_commons.economy.trade.RegionalStaples;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.world.DailyTick;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The cave's side of a cavern town's inverted market (#2663, docs/cavern-towns.md § Delve). A cavern town grows
 * mushrooms and cave crops on shelf farms, mines and fishes, so each day its cave gives it its staples the way
 * {@link RegionalStaples} says a town's land does: {@link RegionalStaples#LAND_YIELD_DAYS} days of its own use of each.
 * Their stock sits above target and their price falls; what it has no cave for (grain, timber, cloth, lamp fuel) it
 * only buys, and its folk's {@code site:cavern} appetites lift those prices. No pricing code: the stock and the
 * appetites do it.
 *
 * <p>The cave's "land" is the town's own {@code cavern:} features, which say what its site scored:
 * <table>
 * <tr><th>Staple</th><th>From</th></tr>
 * <tr><td>produce (mushrooms, cave crops)</td><td>any cavern</td></tr>
 * <tr><td>ore</td><td>any cavern; more with heat</td></tr>
 * <tr><td>fish</td><td>water</td></tr>
 * <tr><td>gems (crystal)</td><td>heat or an old ruin</td></tr>
 * <tr><td>stone</td><td>a crossing of passages</td></tr>
 * </table>
 * The best three are taken. A town the economy's database runs ({@link Settlement#SIMULATED}) is left to it.
 */
public final class CavernStaples {
    /** The feature each site mark gives a cavern town ({@code SiteScore.Score#marks}). */
    public static final String ANY = "cavern:any", WATER = "cavern:water", CROSSING = "cavern:crossing",
            SHELTER = "cavern:shelter", HEAT = "cavern:heat";

    static final RegionalStaples CAVE = new RegionalStaples(List.of(
            new RegionalStaples.Source("produce", Set.of(ANY, WATER), Set.of()),
            new RegionalStaples.Source("ore", Set.of(ANY, HEAT), Set.of()),
            new RegionalStaples.Source("fish", Set.of(WATER), Set.of()),
            new RegionalStaples.Source("gems", Set.of(HEAT, SHELTER), Set.of()),
            new RegionalStaples.Source("stone", Set.of(CROSSING), Set.of())));

    private CavernStaples() {
    }

    /** Listens for each town's day (only once Commons is loaded). */
    public static void install() {
        TownEvents.register(new TownEvents.Listener() {
            @Override
            public void dayStepped(Settlement town, Settlement.DayReport report) {
                gather(town);
            }
        });
    }

    /** A cavern town's features for its site's marks: the site kind, any cavern, and each thing it scored. */
    public static Set<String> features(int marks) {
        Set<String> out = new LinkedHashSet<>(List.of(Settlement.CAVERN, ANY));
        if ((marks & SiteScore.Score.WATER) != 0) out.add(WATER);
        if ((marks & SiteScore.Score.CROSSING) != 0) out.add(CROSSING);
        if ((marks & SiteScore.Score.SHELTER) != 0) out.add(SHELTER);
        if ((marks & SiteScore.Score.HEAT) != 0) out.add(HEAT);
        return out;
    }

    /** The staples a cavern town of these features gets from its cave, best first. */
    public static RegionalStaples.Staples of(Set<String> features) {
        return CAVE.of(new RegionalStaples.Land(features, Set.of()), DailyTick.goods);
    }

    /** One day's gather into a cavern town's stock; 0 for any other town. Returns the units gathered. */
    public static double gather(Settlement town) {
        if (!town.features.contains(Settlement.CAVERN) || Settlement.SIMULATED.test(town)) return 0;
        return of(town.features).gather(town.market, DailyTick.goods, town.population());
    }
}
