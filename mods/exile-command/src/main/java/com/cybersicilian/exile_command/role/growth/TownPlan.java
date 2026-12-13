package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.growth.VillageGrowth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;

/**
 * Where a settlement's first buildings stand (#131 on the Millénaire layouts, #2508): Kinniken's village start, the
 * hall at the middle and the layout's first buildings round it, worked out before a block is laid, from the ground's
 * heights alone, so a structure start can plan it at generation. The hall (the layout's {@code centre} slot) stands at
 * the origin when the settlement has one; a steading starts from its first homestead instead. A settlement with a hall
 * lays a street (#2804): a {@link Districts#NARROW} road from the hall's door out, up to {@link #STREET} long, bending
 * with the ground as a walked road does ({@link StreetLine}, #2816), and each other building takes a lot beside it, nearest the hall first, front to the street, as town growth does
 * ({@link Sites#edges}, {@link Sites#beside}); the street is cut back to its last house, worn into the ground as a dirt
 * path at generation ({@link StreetPiece}, #2808) and drawn as the town's road when it is founded
 * ({@link SettlementFounding}), for its road gang to pave. A hub whose street is full opens a cross street (#2808): a
 * second narrow road square across it past its last house, {@link #CROSS} each way, each arm bending as the street
 * does (#2826), and its later buildings line that.
 * A building with no lot by a street
 * spirals out from the hall over {@link Sites#ring} with a seeded stride, turned to face the hall ({@link Sites#facing}).
 * Every building is kept {@link Sites#MARGIN} clear of the others and off the street, on ground that rises and falls no
 * more than {@link Sites#MAX_LEVEL} and is not under water; its level is the footprint's median height, as town growth
 * levels it ({@link Sites#level}). A building that finds no ground is left out: growth raises it later, where the town
 * has room.
 */
public final class TownPlan {
    /** How far from the hall a first building may stand, and how many spots one building tries. */
    static final int REACH = 72, TRIES = 260;
    /** Ground samples across a footprint, each way: the corners, the middle and the edges' midpoints. */
    static final int SAMPLES = 3;
    /** How far a street runs from the hall's door at most, and at least once a building stands on it. */
    static final int STREET = 56, MIN_STREET = 8;
    /** How far a hub's cross street runs each way from where it meets the street, and how far past the street's end it may meet it. */
    static final int CROSS = 28, CROSS_PAST = 24;

    private TownPlan() {
    }

    /** The ground at generation: the first open block over the land, and whether water stands there. */
    public interface Ground {
        int surface(int x, int z);

        boolean wet(int x, int z);

        /**
         * The first solid block over the column's ground, what a building there must stay under (#2829): a cavern's roof;
         * {@link Integer#MAX_VALUE} under open sky, the default.
         */
        default int roof(int x, int z) {
            return Integer.MAX_VALUE;
        }

        /**
         * How far out from a footprint the ground must also be dry ({@link #dry}): {@link #SHORE} on the surface, none in
         * a cavern, whose walls read as wet and must not push its buildings off them.
         */
        default int shore() {
            return SHORE;
        }
    }

    /** Level, dry ground whose first open block is at {@code y} everywhere: a cavern's floor, or a test's field. */
    public static Ground flat(int y) {
        return new Ground() {
            @Override
            public int surface(int x, int z) {
                return y;
            }

            @Override
            public boolean wet(int x, int z) {
                return false;
            }
        };
    }

    /**
     * {@code ground} read once a column (#3439, #3457): a layout tries each building at up to a few hundred places, and
     * the tries overlap, so the same column's height and water were read (two noise reads each at generation) again
     * and again. The memo lives for one layout; ground that is already a memo is returned as it is.
     */
    static Ground memo(Ground ground) {
        if (ground instanceof Memo) return ground;
        return new Memo(ground);
    }

    private static final class Memo implements Ground {
        private final Ground ground;
        private final Map<Long, Integer> surface = new HashMap<>();
        private final Map<Long, Boolean> wet = new HashMap<>();
        private final Map<Long, Integer> roof = new HashMap<>();

        Memo(Ground ground) {
            this.ground = ground;
        }

        private static long key(int x, int z) {
            return ((long) x << 32) | (z & 0xFFFFFFFFL);
        }

        @Override
        public int surface(int x, int z) {
            return surface.computeIfAbsent(key(x, z), k -> ground.surface(x, z));
        }

        @Override
        public boolean wet(int x, int z) {
            return wet.computeIfAbsent(key(x, z), k -> ground.wet(x, z));
        }

        @Override
        public int roof(int x, int z) {
            return roof.computeIfAbsent(key(x, z), k -> ground.roof(x, z));
        }

        @Override
        public int shore() {
            return ground.shore();
        }
    }

    /** One building laid out: its blueprint, variant, first stage, where its footprint starts and its turn. */
    public record Lot(ResourceLocation blueprint, String variant, Blueprint.Stage stage, BlockPos origin, Rotation rotation,
                      VillageGrowth.Tier tier) {
        /** The middle of its footprint, on its floor. */
        public BlockPos middle() {
            int[] fp = StageSteps.footprint(stage.size(), rotation);
            return new BlockPos(origin.getX() + fp[0] / 2, origin.getY() - stage.ground(), origin.getZ() + fp[1] / 2);
        }

        Sites.Rect rect() {
            int[] fp = StageSteps.footprint(stage.size(), rotation);
            return new Sites.Rect(origin.getX(), origin.getZ(), origin.getX() + fp[0], origin.getZ() + fp[1]);
        }
    }

    /**
     * A settlement laid out: its lots, the hall first, and its streets' lines ({x, z} points each): the street from the
     * hall's door first, then a hub's cross street when it has one; empty with none.
     */
    public record Plan(List<Lot> lots, List<List<int[]>> streets) {
        static final Plan NONE = new Plan(List.of(), List.of());

        /** The street from the hall's door; empty with none. */
        public List<int[]> street() {
            return streets.isEmpty() ? List.of() : streets.get(0);
        }
    }

    /** The cells of a street drawn along {@code line} as the founded road will be: {@link Districts#NARROW}, over anything. */
    static Cells cells(List<int[]> line) {
        return new Districts().road(line, Districts.NARROW, (x, z) -> true, line.get(0)[0], line.get(0)[1]).orElseThrow().cells;
    }

    /** The lots of {@link #layout}. */
    public static List<Lot> plan(Blueprints.Layout layout, Settlements.Size size, int x, int z, int act, long seed,
                                 Function<String, Optional<Blueprint>> lookup, Ground ground) {
        return layout(layout, size, x, z, act, seed, lookup, ground).lots();
    }

    /**
     * A settlement of {@code size} laid out from {@code layout} round ({@code x}, {@code z}), keeping to stages of
     * {@code act} or earlier; no lots when its first building (the hall, or a steading's homestead) finds no ground, so
     * the start gives up there.
     */
    public static Plan layout(Blueprints.Layout layout, Settlements.Size size, int x, int z, int act, long seed,
                              Function<String, Optional<Blueprint>> lookup, Ground given) {
        Ground ground = memo(given); // each column's height and water read once for the whole layout
        SplittableRandom rng = new SplittableRandom(seed);
        List<VillageGrowth.Slot> chosen = choose(layout.growth(), size, rng, lookup);
        if (chosen.isEmpty()) return Plan.NONE;
        List<Lot> lots = new ArrayList<>();
        int[] hall = {x, z};
        Street street = null;
        for (VillageGrowth.Slot slot : chosen) {
            Optional<Blueprint> bp = lookup.apply(slot.blueprint());
            if (bp.isEmpty()) continue;
            if (lots.isEmpty()) {
                Optional<Lot> lot = first(bp.get(), slot.tier(), x, z, act, rng, ground);
                if (lot.isEmpty()) return Plan.NONE; // nowhere for the hall: no settlement here
                lots.add(lot.get());
                BlockPos m = lot.get().middle();
                hall = new int[] {m.getX(), m.getZ()};
                if (size.hall) street = bp.get().variant(lot.get().variant())
                        .map(hv -> new Street(lot.get(), hv.orientation(), size == Settlements.Size.HUB, ground, seed)).orElse(null);
                if (size.hall) townHall(bp.get(), act, rng, lookup, lots, hall, street, ground).ifPresent(lots::add);
                continue;
            }
            Optional<Blueprint.Variant> v = variant(bp.get(), act, rng);
            if (v.isEmpty()) continue;
            List<Sites.Rect> taken = new ArrayList<>();
            for (Lot l : lots) taken.add(l.rect());
            Optional<Lot> lot = street == null ? Optional.empty() : street.lot(bp.get(), v.get(), slot.tier(), taken, ground);
            if (lot.isEmpty()) lot = around(bp.get(), v.get(), slot.tier(), hall, taken, street == null ? List.of() : street.roads(), rng, ground);
            lot.ifPresent(lots::add);
        }
        return new Plan(List.copyOf(lots), street == null ? List.of() : street.lines());
    }

    /**
     * A generated settlement's street: a {@link Districts#NARROW} road from the hall's door ({@link Sites#ahead}, a
     * {@link Sites#GAP} doorstep out) on for {@link #STREET}, bending round the ground's rises ({@link StreetLine}, #2816),
     * rasterised as a drawn road is, so the lots beside it are the ones the founded road has. Its lots are its two flanks' {@link Sites#edges}, nearest the hall first.
     * A hub's street, once no lot is left on its flanks, opens a cross street ({@link #open}, #2808) and lines that.
     */
    static final class Street {
        final int side;
        final int[] start;
        final int[] hall;
        /** The street's bends, planned out past {@link #STREET} to where a cross street may meet it (#2816). */
        final StreetLine line;
        /** Whether a full street opens a cross street (a hub's). */
        final boolean crosses;
        Cells cells;
        final List<int[]> flanks;
        /** How far along the street its last house stands, once one does. */
        int reach;
        boolean used;
        /** The cross street once opened: how far along the street it meets it, its two arms' bends (#2826), cells and flanks. */
        int junction = -1;
        StreetLine left, right;
        Cells cross;
        List<int[]> crossFlanks = List.of();
        /** How far each way across from the junction the cross street's last houses stand (lo &le; 0 &le; hi). */
        int lo, hi;
        /** The ground and seed the cross street's arms are bent by. */
        final Ground ground;
        final long seed;

        Street(Lot hall, int orientation, boolean crosses, Ground ground, long seed) {
            this.ground = ground;
            this.seed = seed;
            side = Sites.faces(orientation, hall.rotation());
            start = Sites.ahead(hall.rect(), side, 1 + Sites.GAP + Districts.NARROW / 2);
            this.crosses = crosses;
            line = StreetLine.plan(start, side, STREET + CROSS_PAST, ground, seed ^ 0x5DEECE66DL);
            cells = TownPlan.cells(line.line(STREET));
            BlockPos m = hall.middle();
            this.hall = new int[] {m.getX(), m.getZ()};
            flanks = Sites.edges(List.of(cells), this.hall).stream()
                    .filter(e -> e[2] != side && e[2] != (side + 2) % 4).toList();
        }

        /** The street and the cross street once it is open: what lots keep off. */
        List<Cells> roads() {
            return cross == null ? List.of(cells) : List.of(cells, cross);
        }

        /**
         * A lot beside the street for the variant, front to it, clear of {@code taken} and level enough; on a hub, once
         * the street has none left, beside its cross street. Empty when none.
         */
        Optional<Lot> lot(Blueprint bp, Blueprint.Variant v, VillageGrowth.Tier tier, List<Sites.Rect> taken, Ground ground) {
            Optional<Lot> lot = lot(flanks, false, bp, v, tier, taken, ground);
            if (lot.isPresent() || !crosses) return lot;
            if (cross == null && !open(taken)) return Optional.empty();
            return lot(crossFlanks, true, bp, v, tier, taken, ground);
        }

        private Optional<Lot> lot(List<int[]> edges, boolean across, Blueprint bp, Blueprint.Variant v, VillageGrowth.Tier tier,
                                  List<Sites.Rect> taken, Ground ground) {
            Blueprint.Stage st = v.stage(0).orElseThrow();
            for (int[] e : edges) {
                Sites.Beside b = Sites.beside(e, v.orientation(), st.size());
                if (taken.stream().anyMatch(t -> t.overlaps(b.rect(), Sites.MARGIN + 1)) || Sites.onRoad(b.rect(), roads())) continue;
                Optional<Integer> y = origin(b.rect(), ground, st);
                if (y.isEmpty()) continue;
                if (across) {
                    lo = Math.min(lo, across(e));
                    hi = Math.max(hi, across(e));
                } else {
                    reach = used ? Math.max(reach, along(e)) : along(e);
                    used = true;
                }
                return Optional.of(new Lot(bp.id(), v.name(), st, new BlockPos(b.rect().x0(), y.get(), b.rect().z0()), b.rotation(), tier));
            }
            return Optional.empty();
        }

        /**
         * Opens the cross street: square across the street, {@link #CROSS} each way, each arm bending with the ground as
         * the street does ({@link StreetLine}, #2826), at the first point past its last house where it runs clear of
         * every building and its doorstep; the street runs on to meet it when that is past its end. False when no such
         * point lies within {@link #CROSS_PAST} of the end.
         */
        boolean open(List<Sites.Rect> taken) {
            for (int at = Math.max(MIN_STREET, reach + 1); at <= STREET + CROSS_PAST; at++) {
                int[] j = point(at);
                long s = seed ^ 0x2826L ^ ((long) at << 20);
                StreetLine l = StreetLine.plan(j, (side + 3) % 4, CROSS, ground, s), r = StreetLine.plan(j, (side + 1) % 4, CROSS, ground, ~s);
                Cells c = TownPlan.cells(arms(l, r, CROSS, CROSS));
                if (taken.stream().anyMatch(t -> Sites.onRoad(new Sites.Rect(t.x0() - Sites.GAP, t.z0() - Sites.GAP,
                        t.x1() + Sites.GAP, t.z1() + Sites.GAP), List.of(c)))) continue;
                junction = at;
                left = l;
                right = r;
                cross = c;
                if (at > STREET) cells = TownPlan.cells(line.line(at));
                Cells main = cells;
                crossFlanks = Sites.edges(List.of(main, c), hall).stream()
                        .filter(e -> !main.contains(e[0], e[1]) && (e[2] == side || e[2] == (side + 2) % 4)).toList();
                return true;
            }
            return false;
        }

        int along(int[] cell) {
            return (cell[0] - start[0]) * Sites.DX[side] + (cell[1] - start[1]) * Sites.DZ[side];
        }

        /** How far across from the junction a cross street cell is, positive a quarter turn clockwise of the street. */
        int across(int[] cell) {
            int[] j = point(junction);
            int perp = (side + 1) % 4;
            return (cell[0] - j[0]) * Sites.DX[perp] + (cell[1] - j[1]) * Sites.DZ[perp];
        }

        /** The point {@code n} along the street from its start, on its bends. */
        int[] point(int n) {
            return line.point(n);
        }

        /** The cross street as one line: the left arm from {@code back} out in to the junction, then the right arm out to {@code on}. */
        static List<int[]> arms(StreetLine left, StreetLine right, int back, int on) {
            List<int[]> out = new ArrayList<>(left.line(back).reversed());
            List<int[]> r = right.line(on);
            out.addAll(r.subList(1, r.size()));
            return out;
        }

        /**
         * The streets' lines: the street cut back to its last house (at least {@link #MIN_STREET}), or run on to the
         * cross street; then the cross street cut back to its last house each way (at least {@link #MIN_STREET} on an arm
         * with one). Empty when no house stands on either.
         */
        List<List<int[]>> lines() {
            boolean crossed = cross != null && (lo < 0 || hi > 0);
            if (!used && !crossed) return List.of();
            int len = crossed ? junction : Math.max(MIN_STREET, Math.min(STREET, reach));
            List<List<int[]>> out = new ArrayList<>();
            out.add(line.line(len));
            if (crossed) {
                out.add(arms(left, right, lo < 0 ? Math.max(-lo, MIN_STREET) : 0, hi > 0 ? Math.max(hi, MIN_STREET) : 0));
            }
            return out;
        }
    }

    /**
     * The slots a settlement of {@code size} starts with, in order: the hall first when it has one, then that many of
     * the layout's {@code start} buildings and of its {@code core} ones, drawn without repeats. A steading takes one
     * homestead, a start building with beds before one without, so somebody lives there.
     */
    static List<VillageGrowth.Slot> choose(VillageGrowth.Layout layout, Settlements.Size size, SplittableRandom rng,
                                           Function<String, Optional<Blueprint>> lookup) {
        List<VillageGrowth.Slot> out = new ArrayList<>();
        List<VillageGrowth.Slot> starts = new ArrayList<>(), cores = new ArrayList<>();
        for (VillageGrowth.Slot s : layout.slots()) {
            if (layout.never().contains(s.blueprint())) continue;
            switch (s.tier()) {
                case CENTRE -> {
                    if (size.hall && out.isEmpty()) out.add(s);
                }
                case START -> starts.add(s);
                case CORE -> cores.add(s);
                default -> {
                }
            }
        }
        if (size.hall && out.isEmpty()) return List.of(); // a layout with no hall cannot start a hamlet or hub
        shuffle(starts, rng);
        shuffle(cores, rng);
        if (!size.hall) {
            starts.sort((a, b) -> Boolean.compare(beds(b, lookup) > 0, beds(a, lookup) > 0)); // stable: the shuffle holds within each
            if (!starts.isEmpty()) out.add(starts.get(0));
            return out;
        }
        out.addAll(starts.subList(0, Math.min(size.starts, starts.size())));
        out.addAll(cores.subList(0, Math.min(size.cores, cores.size())));
        return out;
    }

    static int beds(VillageGrowth.Slot s, Function<String, Optional<Blueprint>> lookup) {
        return lookup.apply(s.blueprint()).flatMap(b -> b.variants().stream().findFirst()).flatMap(v -> v.stage(0))
                .map(Blueprint.Stage::beds).orElse(0);
    }

    /** A style's Town Hall room blueprint: {@code <style>/town_hall} beside its other buildings. */
    static final String TOWN_HALL = "town_hall";

    /**
     * The style's Town Hall room (Ian, 2026-12-11: the Town Ledger "should have its own room"): a one-room hall with the
     * Town Ledger on its floor ({@code tools/command/town_hall_rooms.py}), on the first lot by the street, else round
     * the hall, so the town's book is indoors from the first day while the style's own hall grows stage by stage. Empty
     * when the style has none or no ground is found; the hall then carries the ledger ({@link SettlementPiece#ledger}).
     */
    static Optional<Lot> townHall(Blueprint hallBp, int act, SplittableRandom rng, Function<String, Optional<Blueprint>> lookup,
                                  List<Lot> lots, int[] hall, Street street, Ground ground) {
        Optional<Blueprint> bp = lookup.apply(hallBp.id().getNamespace() + ":" + hallBp.style() + "/" + TOWN_HALL);
        if (bp.isEmpty()) return Optional.empty();
        Optional<Blueprint.Variant> v = variant(bp.get(), act, rng);
        if (v.isEmpty()) return Optional.empty();
        List<Sites.Rect> taken = new ArrayList<>();
        for (Lot l : lots) taken.add(l.rect());
        Optional<Lot> lot = street == null ? Optional.empty() : street.lot(bp.get(), v.get(), VillageGrowth.Tier.START, taken, ground);
        return lot.isPresent() ? lot
                : around(bp.get(), v.get(), VillageGrowth.Tier.START, hall, taken, street == null ? List.of() : street.roads(), rng, ground);
    }

    /** Whether a lot is a style's Town Hall room, which brings its own Town Ledger. */
    static boolean townHall(ResourceLocation blueprint) {
        return blueprint.getPath().endsWith("/" + TOWN_HALL);
    }

    /** The first building: centred on (x, z) as near as its ground allows, in any turn its draw gives it. */
    static Optional<Lot> first(Blueprint bp, VillageGrowth.Tier tier, int x, int z, int act, SplittableRandom rng, Ground ground) {
        Optional<Blueprint.Variant> v = variant(bp, act, rng);
        if (v.isEmpty()) return Optional.empty();
        Blueprint.Stage st = v.get().stage(0).orElseThrow();
        Rotation r = Rotation.values()[rng.nextInt(4)];
        int[] fp = StageSteps.footprint(st.size(), r);
        for (int ring = 0; ring <= 4; ring++) {
            for (int[] at : Sites.ring(x - fp[0] / 2, z - fp[1] / 2, ring * Sites.STRIDE * 2)) {
                Sites.Rect rect = new Sites.Rect(at[0], at[1], at[0] + fp[0], at[1] + fp[1]);
                Optional<Integer> y = origin(rect, ground, st);
                if (y.isPresent()) return Optional.of(new Lot(bp.id(), v.get().name(), st, new BlockPos(at[0], y.get(), at[1]), r, tier));
            }
        }
        return Optional.empty();
    }

    /** A further building: spiralling out from the hall with a seeded start angle, facing it, clear of the others and the street. */
    static Optional<Lot> around(Blueprint bp, Blueprint.Variant v, VillageGrowth.Tier tier, int[] hall, List<Sites.Rect> taken,
                                List<Cells> roads, SplittableRandom rng, Ground ground) {
        Blueprint.Stage st = v.stage(0).orElseThrow();
        int tries = 0;
        int startRing = 2 + rng.nextInt(3); // irregular gaps: not every building hugs the one before
        for (int ring = startRing; ring * Sites.STRIDE <= REACH && tries < TRIES; ring++) {
            List<int[]> spots = Sites.ring(hall[0], hall[1], ring * Sites.STRIDE);
            int turn = rng.nextInt(Math.max(1, spots.size()));
            for (int i = 0; i < spots.size() && tries < TRIES; i++, tries++) {
                int[] at = spots.get((i + turn) % spots.size());
                BlockPos hallPos = new BlockPos(hall[0], 0, hall[1]);
                for (Rotation r : Sites.facing(at, hallPos, v.orientation())) {
                    int[] fp = StageSteps.footprint(st.size(), r);
                    Sites.Rect rect = new Sites.Rect(at[0], at[1], at[0] + fp[0], at[1] + fp[1]);
                    if (taken.stream().anyMatch(t -> t.overlaps(rect, Sites.MARGIN + 1)) || Sites.onRoad(rect, roads)) continue;
                    Optional<Integer> y = origin(rect, ground, st);
                    if (y.isPresent()) return Optional.of(new Lot(bp.id(), v.name(), st, new BlockPos(at[0], y.get(), at[1]), r, tier));
                    break; // the ground here suits no turn better than the first: move on
                }
            }
        }
        return Optional.empty();
    }

    /** One of the blueprint's variants whose first stage is of {@code act} or earlier, drawn by the seed. */
    static Optional<Blueprint.Variant> variant(Blueprint bp, int act, SplittableRandom rng) {
        List<Blueprint.Variant> ok = new ArrayList<>();
        for (Blueprint.Variant v : bp.variants()) if (v.stage(0).filter(s -> s.act() <= act).isPresent()) ok.add(v);
        return ok.isEmpty() ? Optional.empty() : Optional.of(ok.get(rng.nextInt(ok.size())));
    }

    /**
     * The origin's y for a building of {@code first} on the footprint: its {@link #level} plus the stage's ground, or empty
     * when no level is found or, at any of the samples, the ground's {@link Ground#roof} comes down into the building's
     * height, so generation leaves out a building that would cut a cavern's roof (#2847), as growth does ({@link Sites#origin}).
     */
    static Optional<Integer> origin(Sites.Rect r, Ground ground, Blueprint.Stage first) {
        return level(r, ground).map(base -> base + first.ground()).filter(y -> {
            int top = y + first.size().getY();
            for (int i = 0; i < SAMPLES; i++) {
                int x = r.x0() + (r.x1() - 1 - r.x0()) * i / (SAMPLES - 1);
                for (int j = 0; j < SAMPLES; j++) {
                    if (ground.roof(x, r.z0() + (r.z1() - 1 - r.z0()) * j / (SAMPLES - 1)) < top) return false;
                }
            }
            return true;
        });
    }

    /**
     * The level a footprint is built at from {@link #SAMPLES} x {@link #SAMPLES} samples of the ground: their median,
     * or empty when they rise and fall more than {@link Sites#MAX_LEVEL} or the footprint is not {@link #dry}.
     */
    static Optional<Integer> level(Sites.Rect r, Ground ground) {
        int[] heights = new int[SAMPLES * SAMPLES];
        int n = 0, lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int i = 0; i < SAMPLES; i++) {
            int x = r.x0() + (r.x1() - 1 - r.x0()) * i / (SAMPLES - 1);
            for (int j = 0; j < SAMPLES; j++) {
                int z = r.z0() + (r.z1() - 1 - r.z0()) * j / (SAMPLES - 1);
                if (ground.wet(x, z)) return Optional.empty();
                int y = ground.surface(x, z);
                lo = Math.min(lo, y);
                hi = Math.max(hi, y);
                if (hi - lo > Sites.MAX_LEVEL) return Optional.empty();
                heights[n++] = y;
            }
        }
        // The dry check last: it reads a hundred-odd columns, and on hills most tries fail the nine samples above first.
        if (!dry(r, ground, 2)) return Optional.empty();
        Arrays.sort(heights, 0, n);
        return Optional.of(heights[n / 2]);
    }

    /** How far from water a building's walls stand at least: a bank's edge, never over the river (Ian, 2026-12-12). */
    static final int SHORE = 2;

    /**
     * Whether a footprint stands clear of water: no wet column on a grid every {@code step} blocks over it (its far edges
     * always read), nor on the ring {@link Ground#shore} blocks out from it. Three by three samples let a house straddle a river
     * whose banks the samples happened to land on (Ian, 2026-12-12: "Why is it in the middle of the river").
     */
    static boolean dry(Sites.Rect r, Ground ground, int step) {
        for (int x = r.x0(); x < r.x1(); x = next(x, step, r.x1())) {
            for (int z = r.z0(); z < r.z1(); z = next(z, step, r.z1())) {
                if (ground.wet(x, z)) return false;
            }
        }
        int shore = ground.shore();
        if (shore <= 0) return true;
        int x0 = r.x0() - shore, z0 = r.z0() - shore, x1 = r.x1() - 1 + shore, z1 = r.z1() - 1 + shore;
        for (int x = x0; x <= x1; x++) {
            if (ground.wet(x, z0) || ground.wet(x, z1)) return false;
        }
        for (int z = z0 + 1; z < z1; z++) {
            if (ground.wet(x0, z) || ground.wet(x1, z)) return false;
        }
        return true;
    }

    /** The next sample after {@code at}, landing on the last column ({@code end - 1}) before passing it. */
    private static int next(int at, int step, int end) {
        return at == end - 1 ? end : Math.min(at + step, end - 1);
    }

    static <T> void shuffle(List<T> list, SplittableRandom rng) {
        for (int i = list.size() - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            T t = list.get(i);
            list.set(i, list.get(j));
            list.set(j, t);
        }
    }
}
