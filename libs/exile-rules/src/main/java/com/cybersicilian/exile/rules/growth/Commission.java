package com.cybersicilian.exile.rules.growth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A building commissioned by its outline (docs/commissions.md): the keeper draws a rectangle on the town's ground and
 * the town decides what goes up there and in what. Three choices, each a pure rule:
 *
 * <ol>
 *   <li>{@link #choose}: which kind of building, from who in town wants a workplace of that kind and how skilled they
 *       are, how short the town is of beds, and whether its stores are full;</li>
 *   <li>{@link #fit}: how much of the outline the building takes, from the sizes the planner can raise;</li>
 *   <li>{@link #dress}: which materials, from the families the stores hold most of.</li>
 * </ol>
 *
 * Nothing here knows a block, a town or the planner: ids are strings, so any settlement game can ask the same questions.
 */
public final class Commission {
    private Commission() {}

    /**
     * A kind of building: the trades it gives a workplace, whether it is a home (answers a lack of beds) or a store
     * (answers full stores), and the least ground it stands on.
     */
    public record Kind(String id, List<String> trades, boolean home, boolean store, int minWidth, int minDepth) {
        public Kind {
            trades = List.copyOf(trades);
        }
    }

    /**
     * What a town is short of: per trade, the people who want a workplace and have none ({@code wanting}: unfilled
     * posts, people beyond the seats their work room has, the jobless whose best skill is the trade's) and the best
     * level anyone in town has in the trade's skill; the beds it lacks; whether its stores are full.
     */
    public record Demand(Map<String, Integer> wanting, Map<String, Integer> skill, int bedsShort, boolean storesFull) {
        public Demand {
            wanting = Map.copyOf(wanting);
            skill = Map.copyOf(skill);
        }
    }

    /** The kind chosen, its score, and the trade that tipped it ("" for a home or a store). */
    public record Pick(Kind kind, double score, String trade) {}

    /** A seat wanted counts as much as this many skill levels: need comes first, skill breaks ties between needs. */
    static final double SEAT = 100;
    /** Each bed short counts this much toward a home; full stores count this much toward a storehouse. */
    static final double BED = 60, FULL = 80;

    /**
     * The kind an outline of {@code width} by {@code depth} becomes: the one that fits it and scores highest, kinds
     * listed first winning ties. Workplaces score by the seats wanted in their trades, then by the town's skill in
     * them (a town of good smiths with nowhere to work gets a smithy before a middling weaver gets a loom). With
     * nobody wanting anything, the first home that fits goes up. Empty when no kind fits the outline.
     */
    public static Optional<Pick> choose(List<Kind> kinds, Demand d, int width, int depth) {
        Pick best = null, home = null;
        for (Kind k : kinds) {
            if (!fits(k, width, depth)) continue;
            double score = 0;
            String lead = "";
            double leadScore = 0;
            for (String t : k.trades()) {
                int want = d.wanting().getOrDefault(t, 0);
                double s = want > 0 ? want * SEAT + Math.min(SEAT - 1, d.skill().getOrDefault(t, 0)) : 0;
                score += s;
                if (s > leadScore) {
                    leadScore = s;
                    lead = t;
                }
            }
            if (k.home()) {
                score += Math.max(0, d.bedsShort()) * BED;
                if (home == null) home = new Pick(k, 0, "");
            }
            if (k.store() && d.storesFull()) score += FULL;
            if (score > 0 && (best == null || score > best.score())) best = new Pick(k, score, lead);
        }
        return Optional.ofNullable(best != null ? best : home);
    }

    /** Whether the kind stands on an outline of this size, either way round. */
    public static boolean fits(Kind k, int width, int depth) {
        return (width >= k.minWidth() && depth >= k.minDepth()) || (width >= k.minDepth() && depth >= k.minWidth());
    }

    /**
     * The ground a building takes of an outline: the widest of {@code widths} and deepest of {@code depths} that are no
     * more than the outline's; empty when the outline is under the smallest of either.
     */
    public static Optional<int[]> fit(int width, int depth, int[] widths, int[] depths) {
        int w = most(widths, width), d = most(depths, depth);
        return w < 0 || d < 0 ? Optional.empty() : Optional.of(new int[] {w, d});
    }

    private static int most(int[] sizes, int limit) {
        int best = -1;
        for (int s : sizes) if (s <= limit && s > best) best = s;
        return best;
    }

    /**
     * A family of building material in the stores: its id, whether it is wood (frames and roofs are wood) and how much
     * of it the stores hold, counted in blocks it would make (a log as four planks).
     */
    public record Family(String id, boolean wood, long units) {}

    /** The families a building is dressed in; "" keeps the tradition's own for that part. */
    public record Dress(String wall, String frame, String roof, String floor) {
        public static final Dress OWN = new Dress("", "", "", "");
    }

    /** A family is used only when the stores hold at least this much of it: a handful is not "commonly in stock". */
    public static final long COMMON = 64;

    /**
     * Dresses a building in what the stores hold most of: walls in the commonest family of any sort, frame and roof in
     * the commonest wood, floors in the second wood when there is one (so floor and frame differ), else the first. A
     * part whose family is under {@link #COMMON} keeps the tradition's own, so an empty town still builds in its style.
     */
    public static Dress dress(List<Family> stock) {
        List<Family> common = new ArrayList<>();
        for (Family f : stock) if (f.units() >= COMMON) common.add(f);
        common.sort(Comparator.comparingLong(Family::units).reversed().thenComparing(Family::id));
        List<Family> woods = common.stream().filter(Family::wood).toList();
        String wall = common.isEmpty() ? "" : common.get(0).id();
        String frame = woods.isEmpty() ? "" : woods.get(0).id();
        String floor = woods.size() > 1 ? woods.get(1).id() : frame;
        return new Dress(wall, frame, frame, floor);
    }

    /** One line of a bill of materials: an item, how many the building needs, how many the stores hold for it. */
    public record Line(String item, int need, long have) {
        public int lacking() {
            return (int) Math.max(0, need - Math.max(0, have));
        }
    }

    /** A way to make an item from others: what one batch takes and how many it gives. */
    public record Recipe(Map<String, Integer> inputs, int gives) {
        public Recipe {
            inputs = Map.copyOf(inputs);
        }
    }

    /**
     * Resolve interchangeable ingredient slots against remaining stock. When the shelf is empty, prefer
     * a material the same workshop can make from local inputs. An unresolved slot invalidates the batch.
     */
    public static Optional<Recipe> ingredients(List<List<String>> slots, int output,
            java.util.function.ToLongFunction<String> stock, java.util.function.Predicate<String> canMake) {
        if (slots.isEmpty() || output <= 0) return Optional.empty();
        var inputs = new LinkedHashMap<String, Integer>();
        for (List<String> slot : slots) {
            if (slot.isEmpty()) return Optional.empty();
            String chosen = slot.getFirst();
            long most = 0;
            for (String item : slot) {
                long left = stock.applyAsLong(item) - inputs.getOrDefault(item, 0);
                if (left > most) {
                    most = left;
                    chosen = item;
                }
            }
            if (most == 0 && slot.size() > 1) chosen = slot.stream().filter(canMake).findFirst().orElse(chosen);
            inputs.merge(chosen, 1, Integer::sum);
        }
        return Optional.of(new Recipe(inputs, output));
    }

    /**
     * Plan at most two intermediate crafts, enough to saw boards, whittle sticks and then make lights.
     * Each request is the shortfall for one product. Shared inputs use the largest single request and are
     * reconsidered after the next real trip. Never unpack part of the output just to make it again.
     */
    public static Map<String, Integer> supplies(Map<String, Integer> orders, java.util.function.ToLongFunction<String> stock,
            java.util.function.Function<String, Optional<Recipe>> find) {
        return supplies(orders, stock, find, 2);
    }

    /** A deeper chain may be needed for bedding. Cycles are excluded at every level. */
    public static Map<String, Integer> supplies(Map<String, Integer> orders, java.util.function.ToLongFunction<String> stock,
            java.util.function.Function<String, Optional<Recipe>> find, int depth) {
        var needs = new LinkedHashMap<>(orders);
        var queue = new LinkedHashMap<>(orders);
        var seen = new java.util.HashSet<String>();
        for (int pass = 0; pass < depth && !queue.isEmpty(); pass++) {
            var next = new LinkedHashMap<String, Integer>();
            seen.addAll(queue.keySet());
            for (var step : queue.entrySet()) {
                Recipe recipe = find.apply(step.getKey()).orElse(null);
                if (recipe == null || recipe.gives <= 0 || step.getValue() <= 0) continue;
                long batches = Math.ceilDiv((long) step.getValue(), recipe.gives);
                for (var in : recipe.inputs.entrySet()) {
                    var id = in.getKey();
                    long missing = batches * in.getValue() - Math.max(0, stock.applyAsLong(id));
                    if (missing <= 0 || seen.contains(id)) continue;
                    var part = find.apply(id).orElse(null);
                    if (part == null || part.inputs.containsKey(id) || part.inputs.keySet().stream().anyMatch(seen::contains)) continue;
                    next.merge(id, (int) Math.min(Integer.MAX_VALUE, missing), Math::max);
                }
            }
            needs.putAll(next);
            queue = next;
        }
        return needs;
    }

    /** One batch run: the item made, how many batches, and what they took and gave. */
    public record Made(String item, int batches, Map<String, Integer> took, int gave) {}

    /**
     * What the town's craftsfolk make of a bill's lack in one round: for each lacking item with a recipe, as many
     * batches as cover the lack, the stock allows and the round's {@code batches} budget has left (one craftsperson
     * manages a few a round). Stock is spent as it goes, so two items never share the same log. An item whose inputs
     * the stores lack is left for the keeper to supply; nothing is made beyond the lack.
     */
    public static List<Made> craft(Map<String, Integer> lacking, Map<String, Recipe> recipes, Map<String, Long> stock, int batches) {
        Map<String, Long> left = new LinkedHashMap<>(stock);
        List<Made> out = new ArrayList<>();
        List<String> items = new ArrayList<>(lacking.keySet());
        items.sort(Comparator.naturalOrder());
        for (String item : items) {
            Recipe r = recipes.get(item);
            int lack = lacking.get(item);
            if (r == null || r.gives() <= 0 || lack <= 0 || batches <= 0 || r.inputs().isEmpty()) continue;
            int n = Math.min(batches, Math.ceilDiv(lack, r.gives()));
            for (Map.Entry<String, Integer> in : r.inputs().entrySet()) {
                n = (int) Math.min(n, left.getOrDefault(in.getKey(), 0L) / Math.max(1, in.getValue()));
            }
            if (n <= 0) continue;
            Map<String, Integer> took = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> in : r.inputs().entrySet()) {
                took.put(in.getKey(), in.getValue() * n);
                left.merge(in.getKey(), (long) -in.getValue() * n, Long::sum);
            }
            batches -= n;
            out.add(new Made(item, n, took, n * r.gives()));
        }
        return out;
    }
}
