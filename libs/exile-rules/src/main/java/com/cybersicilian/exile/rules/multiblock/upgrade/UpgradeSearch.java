package com.cybersicilian.exile.rules.multiblock.upgrade;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Finds the upgrades on a machine of any shape: Oritech's addon search ({@code MachineAddonController.getAllAddons}),
 * made pack-wide. The machine is its {@code footprint}, the cells it occupies; upgrades stand against it from outside.
 *
 * <ol>
 *   <li><b>Base slots.</b> Every cell touching the footprint face to face is a slot. Oritech lists a few fixed slots
 *   per machine; a pack machine of any shape has its whole outside instead, so the first {@code baseSlots} holding an
 *   upgrade count, in a fixed order (bottom up, then north to south, then west to east), and the same build always
 *   reads the same.</li>
 *   <li><b>Extenders</b>, as Oritech's default (non-layered) rule: the search runs {@code quality + 1} rings, and at
 *   most {@code quality} extenders count. Each opens the cells around it for the next ring and adds
 *   {@link #EXTENDER_SLOTS} to the budget.</li>
 * </ol>
 * {@code quality} is the machine's core quality ({@link #coreQuality}): the average of its core blocks', as Oritech
 * averages its machine cores, or the machine's own when it has none ({@link #quality} of its act). {@code upgradeAt}
 * gives the upgrade standing in a cell, or null for none (and for one another machine already uses).
 */
public final class UpgradeSearch {
    /** Slots an extender adds to the machine's budget. */
    public static final int EXTENDER_SLOTS = 2;

    /** A cell, in whatever frame the caller uses (offsets from a controller, or world positions). */
    public record Pos(int x, int y, int z) {
        List<Pos> neighbours() {
            return List.of(new Pos(x, y - 1, z), new Pos(x, y + 1, z), new Pos(x, y, z - 1), new Pos(x, y, z + 1),
                    new Pos(x - 1, y, z), new Pos(x + 1, y, z));
        }
    }

    /** One upgrade that counts, and where it stands. */
    public record Found(Pos pos, Upgrade upgrade) {}

    /**
     * The upgrades that count, their summed stats, the empty slots (for a ghost cue), and the upgrades the search
     * reached that stand above the machine's grade ({@code overGrade}: unlit, counting for nothing; the why-mark's
     * subject, #2602).
     */
    public record Result(List<Found> found, UpgradeStats stats, List<Pos> open, List<Found> overGrade) {
        public static final Result NONE = new Result(List.of(), UpgradeStats.NONE, List.of(), List.of());

        public Result(List<Found> found, UpgradeStats stats, List<Pos> open) { this(found, stats, open, List.of()); }

        public int count(String kind) {
            int n = 0;
            for (Found f : found) if (f.upgrade().kind().equals(kind)) n++;
            return n;
        }
    }

    private static final Comparator<Pos> ORDER = Comparator.comparingInt(Pos::y).thenComparingInt(Pos::z).thenComparingInt(Pos::x);

    private UpgradeSearch() {}

    /** The core quality a machine or core block of act {@code act} has when its data names none: 1 through Act 2, then +1 every three acts. */
    public static int quality(int act) {
        return 1 + Math.max(0, Math.min(10, act)) / 3;
    }

    /** A frame's core quality: the average of its cores' qualities (rounded down, at least 1), or {@code fallback} without cores. */
    public static int coreQuality(List<Integer> coreQualities, int fallback) {
        if (coreQualities.isEmpty()) return fallback;
        int sum = 0;
        for (int q : coreQualities) sum += q;
        return Math.max(1, sum / coreQualities.size());
    }

    public static Result search(Set<Pos> footprint, int baseSlots, int quality, Function<Pos, Upgrade> upgradeAt) {
        return search(footprint, baseSlots, quality, ANY_GRADE, upgradeAt);
    }

    /** A grade above every upgrade's act: nothing is skipped for its grade. */
    public static final int ANY_GRADE = 10;

    /**
     * A machine's grade: the act of its build ({@code machineAct}), lifted by the highest act among its machine cores
     * (#2404: a core lets a frame take a later grade's upgrades). Cores with no act lift nothing.
     */
    public static int grade(int machineAct, List<Integer> coreActs) {
        int g = machineAct;
        for (int a : coreActs) g = Math.max(g, a);
        return Math.max(0, Math.min(ANY_GRADE, g));
    }

    /**
     * As {@link #search(Set, int, int, Function)}, for a machine of grade {@code grade} ({@link #grade}): an upgrade whose
     * act is above it stands there but counts for nothing (no slot, no effect, no extender reach) and is not an open
     * slot either ({@link Result#overGrade} lists it). An Act 1 kiln takes Act 1 upgrades, not Oritech's Act 7 addons, until a core lifts its grade.
     */
    public static Result search(Set<Pos> footprint, int baseSlots, int quality, int grade, Function<Pos, Upgrade> upgradeAt) {
        if (footprint.isEmpty() || baseSlots <= 0) return Result.NONE;
        Set<Pos> searched = new HashSet<>(footprint);
        List<Pos> ring = new ArrayList<>();
        for (Pos p : footprint) for (Pos n : p.neighbours()) if (searched.add(n)) ring.add(n);

        List<Found> found = new ArrayList<>();
        List<Pos> open = new ArrayList<>();
        List<Found> over = new ArrayList<>();
        int budget = baseSlots, extenders = 0, q = Math.max(1, quality);
        for (int depth = 0; depth < q + 1 && !ring.isEmpty(); depth++) {
            ring.sort(ORDER);
            List<Pos> next = new ArrayList<>();
            for (Pos p : ring) {
                Upgrade u = upgradeAt.apply(p);
                if (u == null) {
                    if (depth == 0) open.add(p);
                    continue;
                }
                if (u.act() > grade) {
                    over.add(new Found(p, u));
                    continue;
                }
                if (found.size() >= budget) continue;
                if (u.effect().extender()) {
                    if (extenders >= q) continue;
                    extenders++;
                    found.add(new Found(p, u));
                    budget += EXTENDER_SLOTS;
                    for (Pos n : p.neighbours()) if (searched.add(n)) next.add(n);
                } else {
                    found.add(new Found(p, u));
                }
            }
            ring = next;
        }
        List<UpgradeEffect> effects = new ArrayList<>(found.size());
        for (Found f : found) effects.add(f.upgrade().effect());
        return new Result(List.copyOf(found), UpgradeStats.of(effects), List.copyOf(open), List.copyOf(over));
    }
}
