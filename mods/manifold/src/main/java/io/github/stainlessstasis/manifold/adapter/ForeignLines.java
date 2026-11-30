package io.github.stainlessstasis.manifold.adapter;

import io.github.stainlessstasis.manifold.factory_component.container.Container;
import io.github.stainlessstasis.manifold.factory_power.GridEnergyBuffer;
import io.github.stainlessstasis.manifold.factory_power.grid_interface.GridInterfaceBlockEntity;
import io.github.stainlessstasis.manifold.rules.EdgeGrouping;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * Adapters for other mods' machines (#1144; docs/simulation-engine.md, "What we change in it", item 5). A foreign
 * mod's code never runs while its chunk is unloaded; instead:
 * <ul>
 *   <li><b>Loaded</b>, the engine counts what crosses its own edges as it happens (items through a container's item
 *       handler, FE through a grid interface), into a moving mean per edge ({@link ForeignEdge}).</li>
 *   <li><b>Grouping.</b> Edges in one dimension within {@code radius} blocks of each other on every axis, chained, serve
 *       one line ({@link EdgeGrouping}). No clicks. It fails safe: a line split in two leaves a half that only takes
 *       and a half whose items come from nothing, and neither replays; two lines merged share one input limit.</li>
 *   <li><b>Stopped</b> at every edge (its chunks no longer tick block entities), the group is one {@link AdaptedLine}
 *       on the factory clock that replays the frozen records, input-limited.</li>
 * </ul>
 * The grid interface's FE store lives here, not in its block entity, so an unloaded interface keeps its energy on the
 * grid and an adapted line can draw from it and fill it.
 */
public final class ForeignLines {
    public static final int DEFAULT_LINE_RADIUS = 8;

    private final Function<GlobalPos, Container> containers;
    private final Runnable structureChanged;
    private final Runnable saveNeeded;
    private final Map<GlobalPos, ForeignEdge> edges = new LinkedHashMap<>();
    private final Map<GlobalPos, GridEnergyBuffer> energy = new HashMap<>();
    private final Set<GlobalPos> simulatedUnload = new HashSet<>();
    private Map<List<ForeignEdge>, AdaptedLine> lines = new LinkedHashMap<>();
    private boolean regroup = true;
    private int groupedRadius = -1;
    private boolean recheck = true;
    private long nextCheck = Long.MIN_VALUE;
    private long lastTick;
    private int version;

    /**
     * @param containers       the network's containers by position
     * @param structureChanged an edge came or went: regroup (the network re-sorts its clock) and save
     * @param saveNeeded       state changed that only needs saving
     */
    public ForeignLines(Function<GlobalPos, Container> containers, Runnable structureChanged, Runnable saveNeeded) {
        this.containers = containers;
        this.structureChanged = structureChanged;
        this.saveNeeded = saveNeeded;
    }

    // --- counting at the edges ---

    /** The listener an edge at {@code pos} calls when something really crosses it. */
    public EdgeFlows flowsAt(GlobalPos pos, LongSupplier gameTime) {
        return (resource, amount, intoEngine) -> record(pos, resource, amount, intoEngine, gameTime.getAsLong());
    }

    public void record(GlobalPos pos, ResourceLocation resource, double amount, boolean intoEngine, long now) {
        ForeignEdge edge = edges.get(pos);
        if (edge == null) {
            edge = new ForeignEdge(pos, Map.of(), true, now);
            edges.put(pos, edge);
            regroup = true;
            structureChanged.run();
        }
        edge.add(new Flow(resource, intoEngine), amount, now);
    }

    /**
     * The grid interface's FE store at {@code pos}, made (holding {@code seedFe}, a pre-adapter save's block entity
     * value) when the network has none. Its crossings are counted with {@code gameTime}.
     */
    public GridEnergyBuffer energyBuffer(GlobalPos pos, double seedFe, LongSupplier gameTime) {
        GridEnergyBuffer buffer = energy.computeIfAbsent(pos, unused -> {
            GridEnergyBuffer made = newEnergyBuffer();
            made.setStoredFe(seedFe);
            saveNeeded.run();
            return made;
        });
        buffer.setFlows(flowsAt(pos, gameTime));
        return buffer;
    }

    /** Every FE store, for the network to put back on the grid after loading. */
    public Map<GlobalPos, GridEnergyBuffer> energyBuffers() {
        return Collections.unmodifiableMap(energy);
    }

    /** The edge's block is gone: forget its record and its store. */
    public void removeEdge(GlobalPos pos) {
        boolean hadEdge = edges.remove(pos) != null;
        boolean hadStore = energy.remove(pos) != null;
        simulatedUnload.remove(pos);
        if (hadEdge) regroup = true;
        if (hadEdge || hadStore) structureChanged.run();
    }

    // --- running or stopped ---

    /** Ask every edge again on the next update (a chunk loaded or unloaded). */
    public void invalidate() {
        recheck = true;
    }

    /** Treats these edges as unloaded until {@link #clearSimulatedUnload}: for GameTests and debugging. */
    public void simulateUnload(Collection<GlobalPos> positions) {
        simulatedUnload.addAll(positions);
        recheck = true;
    }

    public void clearSimulatedUnload() {
        simulatedUnload.clear();
        recheck = true;
    }

    /**
     * Once a step (or after {@link #invalidate}): an edge whose foreign mod stopped freezes its record, one that runs
     * again starts watching afresh, and each line replays while the mod runs at none of its edges.
     *
     * @param running whether the foreign mod's block entities run at a position (its chunk ticks them)
     */
    public void update(long now, int stepTicks, Predicate<GlobalPos> running) {
        lastTick = now;
        if (!recheck && now < nextCheck) return;
        recheck = false;
        nextCheck = now + stepTicks;
        boolean frozen = false;
        for (ForeignEdge edge : edges.values()) {
            boolean runs = !simulatedUnload.contains(edge.pos()) && running.test(edge.pos());
            if (runs == edge.running()) continue;
            if (runs) edge.start(now);
            else frozen |= edge.stop(now);
        }
        if (frozen) {
            version++;
            saveNeeded.run();
        }
        for (AdaptedLine line : lines.values()) line.refreshReplaying();
    }

    /** The adapted lines, regrouped when edges came or went or the radius changed. */
    public Collection<AdaptedLine> lines(int radius) {
        if (regroup || radius != groupedRadius) {
            regroup = false;
            groupedRadius = radius;
            List<List<ForeignEdge>> groups = EdgeGrouping.group(new ArrayList<>(edges.values()), (a, b) -> near(radius, a, b));
            Map<List<ForeignEdge>, AdaptedLine> next = new LinkedHashMap<>();
            for (List<ForeignEdge> group : groups) {
                AdaptedLine line = lines.get(group);
                if (line == null) line = new AdaptedLine(this, group);
                line.refreshReplaying();
                next.put(line.members(), line);
            }
            lines = next;
        }
        return Collections.unmodifiableCollection(lines.values());
    }

    private static boolean near(int radius, ForeignEdge a, ForeignEdge b) {
        if (!a.pos().dimension().equals(b.pos().dimension())) return false;
        BlockPos p = a.pos().pos(), q = b.pos().pos();
        return EdgeGrouping.within(radius, p.getX(), p.getY(), p.getZ(), q.getX(), q.getY(), q.getZ());
    }

    // --- for AdaptedLine ---

    int version() { return version; }
    void saveNeeded() { saveNeeded.run(); }
    @Nullable Container containerAt(GlobalPos pos) { return containers.apply(pos); }
    @Nullable GridEnergyBuffer energyAt(GlobalPos pos) { return energy.get(pos); }

    // --- counts for /manifold stats ---

    public int edgeCount() { return edges.size(); }
    public int lineCount() { return lines.size(); }
    public int replayingCount() {
        int count = 0;
        for (AdaptedLine line : lines.values()) if (line.isReplaying() && line.isAdapted()) count++;
        return count;
    }

    // --- saved data ---

    public AdapterData save() {
        List<AdapterData.Edge> savedEdges = new ArrayList<>(edges.size());
        for (ForeignEdge edge : edges.values()) {
            List<AdapterData.Rate> rates = new ArrayList<>();
            edge.recordForSave(lastTick).forEach((flow, rate) ->
                    rates.add(new AdapterData.Rate(flow.resource(), flow.intoEngine(), rate)));
            savedEdges.add(new AdapterData.Edge(edge.pos(), rates));
        }
        List<AdapterData.Energy> savedEnergy = new ArrayList<>(energy.size());
        energy.forEach((pos, buffer) -> savedEnergy.add(new AdapterData.Energy(pos, buffer.storedFe())));
        return new AdapterData(savedEdges, savedEnergy);
    }

    /** Loads saved records (as stopped: the first update finds out what runs) and FE stores. */
    public void restore(AdapterData data) {
        for (AdapterData.Edge saved : data.edges()) {
            Map<Flow, Double> record = new HashMap<>();
            for (AdapterData.Rate rate : saved.rates()) record.put(new Flow(rate.resource(), rate.intoEngine()), rate.perTick());
            edges.put(saved.pos(), new ForeignEdge(saved.pos(), record, false, 0));
        }
        for (AdapterData.Energy saved : data.energy()) {
            GridEnergyBuffer buffer = newEnergyBuffer();
            buffer.setStoredFe(saved.storedFe());
            energy.put(saved.pos(), buffer);
        }
        regroup = true;
        recheck = true;
    }

    private static GridEnergyBuffer newEnergyBuffer() {
        return new GridEnergyBuffer(GridInterfaceBlockEntity.CAPACITY_FE, GridInterfaceBlockEntity.MAX_FE_PER_TICK);
    }
}
