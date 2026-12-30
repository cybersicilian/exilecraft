package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.compat.CoreWork;
import com.cybersicilian.exile_command.role.work.WorkGoals;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * A raised workshop is fitted for its trade (#2451, docs/plans/districts.md § 6, the workshop quarter): at the first
 * stage's work point of a building that houses a trade a station work goal names a {@code fitting} for
 * ({@code work_goals/<id>.json}: the station block, and the sample chalked on its in crate), the builders also raise
 * that station beside the spot and an in and an out Work Crate against it, as the stage's last steps, paid from the
 * stores like every other step. A station of that block the building already sets beside the spot is used as it is. When
 * the stage stands, the in crate's lid is chalked with the sample ({@link #chalk}), so the town's haulers keep it stocked
 * from the stores and the tradesperson works the station ({@code TradeStations} finds it by the work spot).
 *
 * <p>Spots are chosen in plan coordinates from every stage of the variant at once: a spot is open when no stage sets a
 * block there and it lies inside the footprint at or above the first open level, and it has a floor when a stage sets a
 * solid block under it or it stands on the levelled ground. The work spot itself stays open (the worker stands there).
 * A work spot with no room for a station and two crates gets no fitting, and the trade keeps its daily figure.
 *
 * <p>A settlement laid out at generation gets the same fittings (#2750): {@code SettlementPiece} sets the plan's
 * {@link Plan#raised} steps straight after its template, and {@code SettlementFounding} chalks the crates when it founds
 * the town (a lid sample is an item display, which needs the loaded world). A site whose crates were in chunks not
 * loaded then is marked {@link TownBuilds.Site#unchalked} and chalked again on the town's work passes (#2796).
 */
public final class Fittings {
    /** One fitting in plan coordinates: the station, its in and out crates, the in crate's sample, and the out crate's order (#2749). */
    public record Fit(BlockPos station, BlockPos in, BlockPos out, Item sample, Optional<Item> order) {
    }

    /**
     * A stage's steps with its fittings appended, the fittings, and the steps the fittings add (in plan coordinates), which
     * a settlement laid out at generation sets straight after its template (#2750).
     */
    public record Plan(StageSteps.Steps steps, List<Fit> fits, List<StageSteps.Step> raised) {
    }

    private static final Direction[] AROUND = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private static final Map<String, Optional<Plan>> CACHE = new ConcurrentHashMap<>();

    private Fittings() {
    }

    /** Forgets every fitted stage (blueprints, structures or work goals were reloaded). */
    public static void forget() {
        CACHE.clear();
    }

    /** A stage's steps as builders take them: the structure's, then its fittings; empty when its structure is missing. */
    public static Optional<StageSteps.Steps> steps(ServerLevel level, Blueprint bp, Blueprint.Variant v, Blueprint.Stage st) {
        return plan(level, bp, v, st).map(Plan::steps);
    }

    /** A stage's steps and fittings; empty when its structure is missing. */
    public static Optional<Plan> plan(ServerLevel level, Blueprint bp, Blueprint.Variant v, Blueprint.Stage st) {
        return CACHE.computeIfAbsent(bp.id() + "/" + v.name() + "/" + st.n(), k -> StageSteps.of(level, st.structure())
                .map(base -> fitted(level, bp, v, st, base)));
    }

    private static Plan fitted(ServerLevel level, Blueprint bp, Blueprint.Variant v, Blueprint.Stage st, StageSteps.Steps base) {
        if (bp.tags().contains("first_shelter")) base = StageSteps.shelter(base);
        if (st.n() != 0 || !CoreWork.loaded()) return new Plan(base, List.of(), List.of());
        Optional<BlockState> inCrate = CoreWork.crate(true), outCrate = CoreWork.crate(false);
        Optional<BlockPos> work = workSpot(st);
        if (inCrate.isEmpty() || outCrate.isEmpty() || work.isEmpty()) return new Plan(base, List.of(), List.of());
        Ground g = Ground.of(level, v, st);
        List<StageSteps.Step> extra = new ArrayList<>();
        List<Fit> fits = new ArrayList<>();
        Set<BlockPos> taken = new HashSet<>();
        taken.add(work.get());
        for (WorkGoals.Fitting f : WorkGoals.fittings()) {
            if (f.trades().stream().noneMatch(bp.trades()::contains)) continue;
            Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(f.station());
            Optional<Item> sample = BuiltInRegistries.ITEM.getOptional(f.sample());
            if (block.isEmpty() || sample.isEmpty() || sample.get() == Items.AIR) continue;
            Optional<Item> order = f.order().flatMap(BuiltInRegistries.ITEM::getOptional).filter(i -> i != Items.AIR);
            if (f.order().isPresent() && order.isEmpty()) continue;   // an order nothing loaded makes: the station would stand idle
            Optional<Fit> fit = place(g, work.get(), block.get(), sample.get(), order, taken);
            if (fit.isEmpty()) continue;
            Fit got = fit.get();
            if (!block.get().equals(g.block(got.station()))) {
                extra.add(new StageSteps.Step(got.station(), facing(block.get().defaultBlockState(), got.station(), work.get()), StageSteps.Phase.LAST));
            }
            extra.add(new StageSteps.Step(got.in(), inCrate.get(), StageSteps.Phase.LAST));
            extra.add(new StageSteps.Step(got.out(), outCrate.get(), StageSteps.Phase.LAST));
            taken.add(got.station());
            taken.add(got.in());
            taken.add(got.out());
            fits.add(got);
        }
        if (extra.isEmpty()) return new Plan(base, List.of(), List.of());
        List<StageSteps.Step> steps = new ArrayList<>(base.steps());
        steps.addAll(extra);
        Map<Item, Integer> cost = new LinkedHashMap<>(base.cost());
        for (StageSteps.Step s : extra) if (s.cost() != Items.AIR) cost.merge(s.cost(), 1, Integer::sum);
        return new Plan(new StageSteps.Steps(List.copyOf(steps), Map.copyOf(cost)), List.copyOf(fits), List.copyOf(extra));
    }

    /** The stage's work spot: its first {@code work} point, else its first other work point (the furnace marker). */
    static Optional<BlockPos> workSpot(Blueprint.Stage st) {
        Optional<BlockPos> work = st.points().stream().filter(p -> p.kind().equals("work")).map(Blueprint.Point::pos).findFirst();
        return work.or(() -> st.points().stream().filter(p -> SitePoints.WORK.contains(p.kind())).map(Blueprint.Point::pos).findFirst());
    }

    /**
     * Where a station of {@code block} and its two crates go by the work spot {@code w}: a station of that block the
     * building sets within a block of it, else the first open floored spot beside it (sides first, then corners); the
     * crates on two open floored sides of the station, never on the work spot.
     */
    static Optional<Fit> place(Ground g, BlockPos w, Block block, Item sample, Optional<Item> order, Set<BlockPos> taken) {
        List<BlockPos> stations = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(w.offset(-1, -1, -1), w.offset(1, 1, 1))) {
            if (block.equals(g.block(p))) stations.add(p.immutable());
        }
        boolean built = !stations.isEmpty();
        if (!built) {
            for (Direction d : AROUND) stations.add(w.relative(d));
            for (Direction d : AROUND) stations.add(w.relative(d).relative(d.getClockWise()));
        }
        for (BlockPos s : stations) {
            if (!built && (taken.contains(s) || !g.free(s))) continue;
            List<BlockPos> crates = new ArrayList<>(2);
            for (Direction d : AROUND) {
                BlockPos c = s.relative(d);
                if (crates.size() < 2 && !c.equals(w) && !taken.contains(c) && g.free(c)) crates.add(c);
            }
            if (crates.size() == 2) return Optional.of(new Fit(s, crates.get(0), crates.get(1), sample, order));
        }
        return Optional.empty();
    }

    /** A station set facing the work spot, where its block has a horizontal facing. */
    private static BlockState facing(BlockState s, BlockPos station, BlockPos w) {
        if (!s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return s;
        int dx = w.getX() - station.getX(), dz = w.getZ() - station.getZ();
        Direction d = dx != 0 ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
        return s.setValue(BlockStateProperties.HORIZONTAL_FACING, d);
    }

    /**
     * After a stage stands: chalks the sample on each fitting's in crate that has none, so haulers stock it, and its
     * order on the out crate when it names one (#2749), so the station knows what to make, and readies the station for
     * that order (#2800: a grid station gets the cells its recipe needs). A crate the builders could not raise is passed over.
     * False when a spot's chunk was not loaded, so the site is chalked again later ({@link #chalk(ServerLevel, TownBuilds.Site)}).
     */
    static boolean chalk(ServerLevel level, TownBuilds.Site site, BuildWork.Job job) {
        return chalk(level, job.blueprint(), job.variant(), job.stage(), site.origin, site.rotation);
    }

    /**
     * Chalks a standing site's first-stage fittings again (#2796): a site whose crates were in chunks not loaded when its
     * stage stood or its town was founded ({@link TownBuilds.Site#unchalked}). True when nothing is left to chalk.
     */
    static boolean chalk(ServerLevel level, TownBuilds.Site s) {
        Optional<Blueprint> bp = Blueprints.INSTANCE.get(s.blueprint);
        Optional<Blueprint.Variant> v = bp.flatMap(b -> b.variant(s.variant));
        Optional<Blueprint.Stage> st = v.flatMap(x -> x.stage(0));
        return st.isEmpty() || chalk(level, bp.get(), v.get(), st.get(), s.origin, s.rotation);
    }

    /**
     * Chalks the fittings of {@code st} standing at {@code origin} turned by {@code rotation}: a raised stage's, or a
     * settlement building's when its town is founded (#2750). Spots in chunks not loaded are passed over, and then it
     * answers false (#2796); a crate already chalked keeps its sample, so chalking again is harmless.
     */
    static boolean chalk(ServerLevel level, Blueprint bp, Blueprint.Variant v, Blueprint.Stage st, BlockPos origin, Rotation rotation) {
        Optional<Plan> p = plan(level, bp, v, st);
        Optional<Blueprint.Stage> first = v.stage(0);
        if (p.isEmpty() || first.isEmpty()) return true;
        boolean all = true;
        for (Fit f : p.get().fits()) {
            BlockPos in = StageSteps.place(origin, rotation, first.get().size(), f.in());
            if (level.isLoaded(in)) CoreWork.chalk(level, in, new ItemStack(f.sample()));
            else all = false;
            if (f.order().isEmpty()) continue;
            BlockPos out = StageSteps.place(origin, rotation, first.get().size(), f.out());
            if (level.isLoaded(out)) CoreWork.chalk(level, out, new ItemStack(f.order().get()));
            else all = false;
            // the station comes ready for its order (#2800): a prep table gets the cell bread's row of three needs
            BlockPos station = StageSteps.place(origin, rotation, first.get().size(), f.station());
            if (level.isLoaded(station)) CoreWork.readyFor(level, station, new ItemStack(f.order().get()), new ItemStack(f.sample()));
            else all = false;
        }
        return all;
    }

    /** What every stage of a variant sets, as fittings read it: blocks by spot, the footprint, and the first open level. */
    record Ground(Map<BlockPos, BlockState> set, Set<BlockPos> cleared, BlockPos size, int open) {
        static Ground of(ServerLevel level, Blueprint.Variant v, Blueprint.Stage first) {
            Map<BlockPos, BlockState> set = new HashMap<>();
            Set<BlockPos> cleared = new HashSet<>();
            for (Blueprint.Stage st : v.stages()) {
                StageSteps.of(level, st.structure()).ifPresent(steps -> {
                    for (StageSteps.Step s : steps.steps()) {
                        if (s.state().isAir()) cleared.add(s.rel());
                        else set.put(s.rel(), s.state());
                    }
                });
            }
            return new Ground(set, cleared, first.size(), -first.ground());
        }

        Block block(BlockPos p) {
            BlockState s = set.get(p);
            return s == null ? null : s.getBlock();
        }

        boolean inside(BlockPos p) {
            return p.getX() >= 0 && p.getZ() >= 0 && p.getX() < size.getX() && p.getZ() < size.getZ() && p.getY() < size.getY();
        }

        /** Open (no stage sets a block there, inside, at or over the first open level) and floored. */
        boolean free(BlockPos p) {
            if (!inside(p) || p.getY() < open || set.containsKey(p)) return false;
            BlockPos b = p.below();
            BlockState under = set.get(b);
            if (under != null) return under.blocksMotion();
            return b.getY() < open && !cleared.contains(b);
        }
    }
}
