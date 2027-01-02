package com.hbm.ntm.rbmk;

import com.hbm.ntm.api.ContaminationSink;
import com.hbm.ntm.api.ReactorUpgrades;
import com.hbm.ntm.rbmk.sim.Boost;
import com.hbm.ntm.rbmk.sim.ColumnState;
import com.hbm.ntm.rbmk.sim.ColumnType;
import com.hbm.ntm.rbmk.sim.RbmkSim;
import com.hbm.ntm.rbmk.sim.Rod;
import com.hbm.ntm.rbmk.sim.RodSpec;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/**
 * A running RBMK: the grid of columns a formed reactor covers, stepped as one ({@link RbmkSim}) every tick its console
 * ticks. Whoever forms the reactor opens it ({@link RbmkReactors#open}) with the column cells and its saved controls,
 * ticks it, and saves {@link #save} back when {@link #dirty()}; in the pack that is Exile Core's formed-machine adapter
 * (#2298, #2525). The console's world panel (lever, AZ-5, keypad, gauges) and the cooling tower find it by
 * {@link RbmkReactors#near}.
 *
 * <p>Controls: the lever sets the manual rods' target; the AZ-5 drives every rod in and holds them there until the lever
 * is moved; the keypad sets the automatic rods' heat band. A column over its heat limit melts the core down
 * ({@link Meltdown}).
 */
public final class RbmkReactor {
    /** How the reactor stands, for gauges and the pack's panel. */
    public enum Status { COLD, RUNNING, HOT, SCRAMMED, TOO_BIG, MELTED }

    /** Ticks between re-reading the columns from the world, and the upgrades. */
    static final int REFRESH = 20, BOOST_EVERY = 100;
    /** Contamination per unit of flux that met an open column (lid off). */
    static final double LEAK = 4e-5;
    /** Water a cooling tower gets back per Create heater level per tick a wet boiler column boils, in mB (Create draws 10). */
    static final int CONDENSE_PER_LEVEL = 9;
    /** Most condensate the loop holds, in mB. */
    public static final int CONDENSATE_MAX = 16_000;
    /** Share of the heat limit at which it reads hot. */
    static final double HOT_SHARE = 0.8;

    final ServerLevel level;
    final BlockPos console;
    private final List<BlockPos> cells;
    final int minX, minZ, width, depth;
    final RbmkSim.Grid grid;
    private final ColumnBlockEntity[] columns;
    private final ReactorActivity activity = new ReactorActivity();

    /** Optional consumer view. No subscription, inventory or saved motion state. */
    public ReactorActivity activity() { return activity; }

    private double manual;
    private boolean scram;
    private RbmkSim.Band band = RbmkSim.Band.DEFAULT;
    private int condensate;
    private Boost boost = Boost.NONE;
    private RbmkSim.Result last = new RbmkSim.Result(-1, 0, 20, 0);
    private double leaked;
    private boolean dirty, melted;
    long lastTick = Long.MIN_VALUE;
    private long boostRead = Long.MIN_VALUE;

    RbmkReactor(ServerLevel level, BlockPos console, Collection<BlockPos> columnCells, CompoundTag saved) {
        this.level = level;
        this.console = console.immutable();
        this.cells = new ArrayList<>(columnCells.size());
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (BlockPos p : columnCells) {
            cells.add(p.immutable());
            x0 = Math.min(x0, p.getX());
            z0 = Math.min(z0, p.getZ());
            x1 = Math.max(x1, p.getX());
            z1 = Math.max(z1, p.getZ());
        }
        this.minX = cells.isEmpty() ? 0 : x0;
        this.minZ = cells.isEmpty() ? 0 : z0;
        this.width = cells.isEmpty() ? 0 : x1 - x0 + 1;
        this.depth = cells.isEmpty() ? 0 : z1 - z0 + 1;
        this.grid = new RbmkSim.Grid(width, depth);
        this.columns = new ColumnBlockEntity[width * depth];
        load(saved);
        refresh();
    }

    /** Re-reads the column block entities and whether each is lidded (and, for a boiler, wet). */
    void refresh() {
        for (BlockPos p : cells) {
            int i = index(p);
            ColumnBlockEntity be = level.isLoaded(p) && level.getBlockEntity(p) instanceof ColumnBlockEntity c ? c : null;
            columns[i] = be;
            grid.cells[i] = be == null ? null : be.state;
            if (be == null) continue;
            BlockPos above = p.above();
            be.state.lidded = level.getBlockState(above).is(RbmkRegistry.LID_LAYER);
            if (be.type() == ColumnType.BOILER) be.state.boilerWet = Boilers.wet(level, above);
        }
    }

    int cellCount() { return cells.size(); }

    int index(BlockPos p) { return (p.getX() - minX) + (p.getZ() - minZ) * width; }

    BlockPos posOf(int index) {
        return new BlockPos(minX + index % width, cells.isEmpty() ? console.getY() : cells.get(0).getY(), minZ + index / width);
    }

    /** One tick; returns the step's result. Does nothing once melted. */
    public RbmkSim.Result tick() {
        if (melted) return last;
        long now = level.getGameTime();
        lastTick = now;
        if (now % REFRESH == 0) refresh();
        if (boostRead == Long.MIN_VALUE || now - boostRead >= BOOST_EVERY || now < boostRead) {
            boost = ReactorUpgrades.get().read(level, console);
            boostRead = now;
        }
        if (tooBig()) return last;

        for (ColumnState s : grid.cells)
            if (s != null && s.type == ColumnType.CONTROL) s.drive(scram ? 0 : manual);
        int[] boilerBefore = boilerLevels();
        last = RbmkSim.step(grid, boost, scram ? new RbmkSim.Band(-2, -1) : band);

        for (int i = 0; i < grid.cells.length; i++) {
            ColumnState s = grid.cells[i];
            if (s == null) continue;
            leaked += s.leaked;
            if (s.outgasDone > 0 && columns[i] != null) {
                var column = columns[i];
                int before = column.outgasOut().getCount();
                column.finishOutgas(s.outgasDone);
                var product = column.outgasOut();
                if (product.getCount() > before)
                    activity.moved(ReactorActivity.Kind.SEALED, now, 20, posOf(i), posOf(i),
                            null, -1, product, product.getCount() - before);
            }
            if (s.type == ColumnType.BOILER) {
                if (s.boilerLevel != boilerBefore[i]) Boilers.changed(level, posOf(i).above());
                if (s.boiled > 0) condensate = Math.min(CONDENSATE_MAX, condensate + s.boilerLevel * CONDENSE_PER_LEVEL);
            }
        }
        if (now % REFRESH == 0) {
            if (leaked > 0) ContaminationSink.get().contaminate(level, centre(), ContaminationSink.Kind.SPILL, leaked * LEAK);
            leaked = 0;
            for (ColumnBlockEntity c : columns) if (c != null) c.setChanged();
        }
        if (last.meltdown()) {
            melted = true;
            Meltdown.run(this, last.meltdownAt());
            RbmkReactors.close(level, console);
        }
        return last;
    }

    private int[] boilerLevels() {
        int[] out = new int[grid.cells.length];
        for (int i = 0; i < out.length; i++) out[i] = grid.cells[i] == null ? -1 : grid.cells[i].boilerLevel;
        return out;
    }

    /** The grid's middle column, where the land takes the core's spills. */
    public BlockPos centre() { return posOf((width / 2) + (depth / 2) * width); }

    /** Wider than the console addresses with the chambers it has. */
    public boolean tooBig() { return Math.max(width, depth) > boost.maxGrid(); }

    // ---- controls (the world panel) ----

    /** The lever: manual rods to {@code withdrawn} (0 in, 1 out); moving it lifts an AZ-5 hold. */
    public void lever(double withdrawn) {
        manual = Math.max(0, Math.min(1, withdrawn));
        scram = false;
        dirty = true;
    }

    /** AZ-5: every rod in, held until the lever moves. */
    public void scram() {
        scram = true;
        dirty = true;
    }

    /** The keypad: the automatic rods' band, each end 20 to 3,000 °C. */
    public void band(double low, double high) {
        band = new RbmkSim.Band(clampHeat(low), clampHeat(high));
        dirty = true;
    }

    private static double clampHeat(double v) { return Math.max(20, Math.min(3000, v)); }

    /** Water drained by a cooling tower, up to {@code max} mB; returns what it got. */
    public int drainCondensate(int max, boolean simulate) {
        int got = Math.min(max, condensate);
        if (!simulate && got > 0) {
            condensate -= got;
            dirty = true;
        }
        return got;
    }

    // ---- readings ----

    public double manual() { return manual; }

    public boolean scrammed() { return scram; }

    public RbmkSim.Band band() { return band; }

    public int condensate() { return condensate; }

    public Boost boost() { return boost; }

    public RbmkSim.Result last() { return last; }

    public int width() { return width; }

    public int depth() { return depth; }

    public BlockPos console() { return console; }

    public boolean melted() { return melted; }

    /** The column heat limit under the reactor's upgrades. */
    public double heatLimit() { return RbmkSim.MAX_HEAT * boost.capacity(); }

    public Status status() {
        if (melted) return Status.MELTED;
        if (tooBig()) return Status.TOO_BIG;
        if (scram) return Status.SCRAMMED;
        if (last.hottest() > heatLimit() * HOT_SHARE) return Status.HOT;
        return last.flux() > 0 ? Status.RUNNING : Status.COLD;
    }

    /** Fuel rods loaded, and their mean share left (0 to 1). */
    public double[] fuel() {
        int n = 0;
        double left = 0;
        for (ColumnState s : grid.cells)
            if (s != null && s.rod != null && s.rod.spec.fissile()) {
                n++;
                left += s.rod.enrichment();
            }
        return new double[] {n, n == 0 ? 0 : left / n};
    }

    /** One kind of breeder rod in the core (#2805): how many are loaded, and their mean share bred (0 to 1). */
    public record Breeding(RodSpec spec, int rods, double bred) {}

    /** The breeder rods loaded, one entry per kind present, in {@link RodSpec} order (#2805). */
    public List<Breeding> breeding() {
        List<Breeding> out = new ArrayList<>();
        for (RodSpec spec : RodSpec.values()) {
            if (!spec.breeder()) continue;
            int n = 0;
            double bred = 0;
            for (ColumnState s : grid.cells)
                if (s != null && s.rod != null && s.rod.spec == spec) {
                    n++;
                    bred += s.rod.bredShare();
                }
            if (n > 0) out.add(new Breeding(spec, n, bred / n));
        }
        return out;
    }

    /** The mean level of the control rods (0 in, 1 out), or −1 when it has none. */
    public double rods() {
        int n = 0;
        double sum = 0;
        for (ColumnState s : grid.cells)
            if (s != null && s.type.role == ColumnType.Role.CONTROL) {
                n++;
                sum += s.level;
            }
        return n == 0 ? -1 : sum / n;
    }

    /** Heater levels of the boiler columns, summed (what Create's boilers above read). */
    public int boilerHeat() {
        int sum = 0;
        for (ColumnState s : grid.cells) if (s != null && s.type == ColumnType.BOILER && s.boilerLevel > 0) sum += s.boilerLevel;
        return sum;
    }

    /** Hottest rod hull in the core, in °C. */
    public double hottestRod() {
        double h = 20;
        for (ColumnState s : grid.cells) if (s != null && s.rod != null) h = Math.max(h, s.rod.hull);
        return h;
    }

    /** Every column block entity it steps (null where a cell is empty). */
    ColumnBlockEntity[] columns() { return columns; }

    /** Columns that hold at least one rod. */
    int rodded() {
        int n = 0;
        for (ColumnState s : grid.cells) if (s != null && (s.rod != null || !s.stored.isEmpty())) n++;
        return n;
    }

    // ---- saving ----

    public boolean dirty() { return dirty; }

    public void save(CompoundTag tag) {
        tag.putDouble("manual", manual);
        tag.putBoolean("scram", scram);
        tag.putDouble("low", band.low());
        tag.putDouble("high", band.high());
        tag.putInt("condensate", condensate);
        dirty = false;
    }

    private void load(CompoundTag tag) {
        manual = tag.getDouble("manual");
        scram = tag.getBoolean("scram");
        band = tag.contains("low") ? new RbmkSim.Band(tag.getDouble("low"), tag.getDouble("high")) : RbmkSim.Band.DEFAULT;
        condensate = tag.getInt("condensate");
    }

    /** The reactor is no longer formed: every rod drops in (a fail-safe SCRAM) and it stops stepping. */
    public void unformed() {
        for (ColumnState s : grid.cells)
            if (s != null && s.type.role == ColumnType.Role.CONTROL) {
                s.level = 0;
                s.target = 0;
                s.startLevel = 0;
            }
        for (ColumnBlockEntity c : columns) if (c != null) c.setChanged();
    }

    /** For the GameTest: the rod in the column at {@code pos}, or null. */
    Rod rodAt(BlockPos pos) { return grid.cells[index(pos)] == null ? null : grid.cells[index(pos)].rod; }
}
