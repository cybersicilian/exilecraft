package com.cybersicilian.exile.rules.work.goal;

import com.cybersicilian.exile.rules.district.DistrictKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * One kind of work a townsperson can choose (#2508), read from {@code data/<ns>/work_goals/*.json}. Adapted from
 * Millénaire's goal model: a goal has a priority with a random part, a window of the day it may run in, a delay before
 * it may come round again, town stock limits past which it is not worth doing, caps on how many work it at once, and a
 * stuck delay after which the walker tries to recover. What the goal does is its {@link #handler}: a district kind's
 * verb ({@code fell}, {@code sow}, {@code dig}, {@code raise}, {@code pave}), {@code station} (work a station that trains
 * the skill in {@link #place}, or the worker's own trade skill when it says {@code trade}) or {@code visit} (walk to
 * {@link #place} and linger, a leisure goal) or {@code lamps} (walk the town's lamps, a lamplighter's round; a duty, so
 * in the first step with district work).
 *
 * @param trades        professions that may choose it; empty means anyone
 * @param actionTicks   base ticks between strokes at level 1 (scaled by level); 0 keeps the hand's own pace
 * @param reoccurTicks  ticks after a start before the goal may start again
 * @param stuckTicks    ticks without getting nearer before the walker tries to recover
 * @param townLimits    item id or {@code #tag} to the stock above which the goal is not chosen
 * @param maxPerPlace   most workers on one district or station at once (0: no cap)
 * @param maxInTown     most workers on this goal in one town at once (0: no cap)
 * @param tool          a tool category ({@code work_tools}) the worker takes; empty keeps the district kind's tool
 * @param lingerTicks   for a visit, how long they stay
 */
public record WorkGoal(String id, String handler, String place, Set<String> trades, int priority, int priorityRandom,
                       int actionTicks, int reoccurTicks, int stuckTicks, double range, Hours hours,
                       Map<String, Integer> townLimits, int maxPerPlace, int maxInTown, boolean leisure,
                       Optional<String> tool, int lingerTicks) {
    public static final String STATION = "station", VISIT = "visit", TRADE = "trade";
    /** Walk the town's lamps and turn each to the hour (a lamplighter's round, #2758): no place, the town's own lamps. */
    public static final String LAMPS = "lamps";
    /** Draw a yard cart on a town errand ({@code hand_cart}) or an inter-town delivery ({@code supply_cart}, #1859). */
    public static final String CART = "cart";
    /** Make what the town's building works lack, at a bench, from the stores (docs/commissions.md § Craftsfolk, #3621). */
    public static final String BUILD_CRAFT = "build_craft";
    /** Millénaire's defaults: ten seconds stuck before a recovery, three blocks of reach. */
    public static final int STUCK_TICKS = 200;
    public static final double RANGE = 3.0;

    public WorkGoal {
        trades = Set.copyOf(trades);
        townLimits = Map.copyOf(townLimits);
    }

    /** The district kind a district goal works, by its verb; empty for station and visit goals. */
    public Optional<DistrictKind> districtKind() {
        for (DistrictKind k : DistrictKind.values()) if (k.verb.equals(handler)) return Optional.of(k);
        return Optional.empty();
    }

    /** The order step it belongs to when nobody hired them: own district first, then own station, then leisure. */
    public int step() {
        if (leisure || handler.equals(VISIT)) return 2;
        return districtKind().isPresent() || handler.equals(LAMPS) ? 0 : 1;
    }

    /** Whether {@code profession} may choose it. */
    public boolean forTrade(Optional<String> profession) {
        return trades.isEmpty() || profession.map(trades::contains).orElse(false);
    }

    /** What is wrong with it, for the loader's log; empty when it is sound. */
    public List<String> problems() {
        List<String> out = new ArrayList<>();
        if (!handler.equals(STATION) && !handler.equals(VISIT) && !handler.equals(LAMPS) && !handler.equals(CART)
                && !handler.equals(BUILD_CRAFT) && districtKind().isEmpty()) {
            out.add("unknown handler " + handler);
        }
        if ((handler.equals(STATION) || handler.equals(VISIT) || handler.equals(CART)) && place.isBlank()) {
            out.add(handler + " needs a place");
        }
        if (priority < 0 || priorityRandom < 0) out.add("negative priority");
        if (actionTicks < 0 || reoccurTicks < 0 || stuckTicks <= 0 || lingerTicks < 0) out.add("negative or zero timing");
        if (range <= 0) out.add("range must be positive");
        if (maxPerPlace < 0 || maxInTown < 0) out.add("negative cap");
        if (!hours.day() && !hours.night()) out.add("neither day nor night");
        return out;
    }

    /**
     * When in the day a goal may run: by day, by night, and between two times of day (ticks 0-23999, -1 for no
     * bound). Night is the vanilla dark span, 13000 to 23000.
     */
    public record Hours(boolean day, boolean night, int from, int to) {
        public static final Hours DAYTIME = new Hours(true, false, -1, -1);
        public static final int DUSK = 13000, DAWN = 23000;

        public static boolean isNight(int timeOfDay) {
            int t = Math.floorMod(timeOfDay, 24000);
            return t >= DUSK && t < DAWN;
        }

        public boolean allows(int timeOfDay) {
            int t = Math.floorMod(timeOfDay, 24000);
            boolean night = isNight(t);
            if (night ? !this.night : !this.day) return false;
            if (from >= 0 && t < from) return false;
            return to < 0 || t <= to;
        }
    }
}
