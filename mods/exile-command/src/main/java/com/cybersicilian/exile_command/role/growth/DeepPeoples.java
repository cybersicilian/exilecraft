package com.cybersicilian.exile_command.role.growth;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Who settles a cavern town, by its site (#2662, docs/cavern-towns.md § The deep peoples): the six deep species of the
 * creation sheet, each weighted by what its site scored ({@link SiteScore.Score#marks}). The town's mix is drawn from
 * these weights ({@code Folk.weighted}, through {@code CommonsTowns.people}); townsfolk then take the kind their town is
 * furthest short of, and Peoples names them as it names anyone. No new species.
 *
 * <table>
 * <tr><th>Species</th><th>Drawn to</th><th>Weight</th></tr>
 * <tr><td>runehand (Brokkar)</td><td>ore, heat, magma</td><td>1, +4 with lava by the floor</td></tr>
 * <tr><td>myrmid (Formici)</td><td>long tunnel systems</td><td>1, +4 at a crossing</td></tr>
 * <tr><td>sporeling (Myconi)</td><td>damp caves, underground water</td><td>1, +4 by water; 0 with lava and no water (they dry out)</td></tr>
 * <tr><td>kobold</td><td>ore and shiny things</td><td>1, +2 with lava; kin to a faction, so never leads</td></tr>
 * <tr><td>gnawling (Skritchi)</td><td>anywhere crowded</td><td>2, +1 a hamlet, +3 a hub</td></tr>
 * <tr><td>graven (Lithari)</td><td>old cut stone, delve-ruins</td><td>1, +4 with a ruin</td></tr>
 * </table>
 */
public final class DeepPeoples {
    public static final String RUNEHAND = "runehand", MYRMID = "myrmid", SPORELING = "sporeling", KOBOLD = "kobold",
            GNAWLING = "gnawling", GRAVEN = "graven";
    /** What a site's draw adds to a people's weight of 1. */
    static final int DRAW = 4;

    private DeepPeoples() {
    }

    /** Each deep species' weight at a site of these marks, for a settlement of this size. */
    public static Map<String, Integer> weights(int marks, Settlements.Size size) {
        boolean water = (marks & SiteScore.Score.WATER) != 0, crossing = (marks & SiteScore.Score.CROSSING) != 0,
                shelter = (marks & SiteScore.Score.SHELTER) != 0, heat = (marks & SiteScore.Score.HEAT) != 0;
        Map<String, Integer> w = new LinkedHashMap<>();
        w.put(RUNEHAND, 1 + (heat ? DRAW : 0));
        w.put(MYRMID, 1 + (crossing ? DRAW : 0));
        w.put(SPORELING, heat && !water ? 0 : 1 + (water ? DRAW : 0));
        w.put(KOBOLD, 1 + (heat ? 2 : 0));
        w.put(GNAWLING, 2 + switch (size) {
            case STEADING -> 0;
            case HAMLET -> 1;
            case HUB -> 3;
        });
        w.put(GRAVEN, 1 + (shelter ? DRAW : 0));
        return w;
    }

    /**
     * The people who lead a cavern town of these marks, drawn by {@link #weights} at generation (#2759), so its kit is
     * cut in their style before anyone arrives; the founding then draws the rest of the mix round them
     * ({@code CommonsTowns.people} with a lead). Kobolds are kin to a faction and never lead. Same seed, same lead.
     */
    public static String lead(int marks, Settlements.Size size, long seed) {
        Map<String, Integer> w = weights(marks, size);
        w.remove(KOBOLD);
        int sum = 0;
        for (int v : w.values()) sum += Math.max(0, v);
        if (sum <= 0) return GNAWLING;
        int r = new java.util.SplittableRandom(seed ^ 0x2759L).nextInt(sum);
        for (Map.Entry<String, Integer> e : w.entrySet()) {
            r -= Math.max(0, e.getValue());
            if (r < 0) return e.getKey();
        }
        return GNAWLING;
    }
}
