package io.github.stainlessstasis.manifold.adapter;

import io.github.stainlessstasis.manifold.factory_component.consumer.Consumer;
import io.github.stainlessstasis.manifold.factory_component.container.Container;
import io.github.stainlessstasis.manifold.factory_component.container.ContainerTank;
import io.github.stainlessstasis.manifold.factory_power.GridEnergyBuffer;
import io.github.stainlessstasis.manifold.factory_power.grid_interface.GridInterfaceBlockEntity;
import io.github.stainlessstasis.manifold.research.ManifoldResearch;
import io.github.stainlessstasis.manifold.rules.EdgeGrouping;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;

/**
 * Adapters for other mods' machines (#1144; docs/simulation-engine.md, "What we change in it", item 5). A foreign
 * mod's code never runs while its chunk is unloaded; instead:
 * <ul>
 *   <li><b>Loaded</b>, the engine counts what crosses its own edges as it happens (items through a container's item
 *       handler or a lab's item edge, fluid in mB through its tank, FE through a grid interface), into a moving mean
 *       per edge ({@link ForeignEdge}).</li>
 *   <li><b>Grouping.</b> Edges in one dimension within {@code radius} blocks of each other on every axis, chained, serve
 *       one line ({@link EdgeGrouping}). No clicks. It fails safe: a line split in two leaves a half that only takes
 *       and a half whose items come from nothing, and neither replays; two lines merged share one input limit.</li>
 *   <li><b>Stopped</b> at every edge (its chunks no longer tick block entities), the group is one {@link AdaptedLine}
 *       on the factory clock that replays the frozen records, input-limited.</li>
 * </ul>
 * The grid interface's FE store and the container's tank (#1272) live here, not in their block entities, so an
 * unloaded interface keeps its energy on the grid, an unloaded tank keeps its fluid, and an adapted line can draw from
 * and fill both. Labs act as item sinks only (#3257): replayed kits go to {@link ManifoldResearch#fed}, never withdrawn.
 */
public final class ForeignLines {
    public static final int DEFAULT_LINE_RADIUS = 8;
    private static final double LAB_REPLAY_ROOM = 1_000_000.0;

    private final Function<GlobalPos, Container> containers;
    private final Function<GlobalPos, Consumer> consumers;
    private final Runnable structureChanged;
    private final Runnable saveNeeded;
    private Predicate<ResourceLocation> labWants = ManifoldResearch::wants;
    private ObjIntConsumer<ResourceLocation> labFed = ManifoldResearch::fed;
    private final EdgeStore labSink = new EdgeStore() {
        @Override
        public double available(ResourceLocation resource) { return 0; }

        @Override
        public double room(ResourceLocation resource) { return labWants.test(resource) ? LAB_REPLAY_ROOM : 0; }

        @Override
        public void withdraw(ResourceLocation resource, double amount) {}

        @Override
        public void deposit(ResourceLocation resource, double amount) {
            int n = (int) Math.floor(amount + 1e-9);
            if (n > 0) labFed.accept(resource, n);
        }
    };
    private final Map<GlobalPos, ForeignEdge> edges = new LinkedHashMap<>();
    private final Map<GlobalPos, GridEnergyBuffer> energy = new HashMap<>();
    private final Map<GlobalPos, ContainerTank> tanks = new HashMap<>();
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
        this(containers, pos -> null, structureChanged, saveNeeded);
    }

    /**
     * @param containers       the network's containers by position
     * @param consumers        the network's consumers (including labs) by position (#3257)
     * @param structureChanged an edge came or went: regroup (the network re-sorts its clock) and save
     * @param saveNeeded       state changed that only needs saving
     */
    public ForeignLines(Function<GlobalPos, Container> containers, Function<GlobalPos, Consumer> consumers,
                        Runnable structureChanged, Runnable saveNeeded) {
        this.containers = containers;
        this.consumers = consumers;
        this.structureChanged = structureChanged;
        this.saveNeeded = saveNeeded;
    }

    /** Overrides the research sink for unit tests without a running server; null restores {@link ManifoldResearch}. */
    public void setLabResearch(@Nullable Predicate<ResourceLocation> wants, @Nullable ObjIntConsumer<ResourceLocation> fed) {
        this.labWants = wants == null ? ManifoldResearch::wants : wants;
        this.labFed = fed == null ? ManifoldResearch::fed : fed;
    }

    // --- counting at the edges ---

    /** The listener an edge at {@code pos} calls when something really crosses it. */
    public EdgeFlows flowsAt(GlobalPos pos, LongSupplier gameTime) {
        return (kind, resource, amount, intoEngine) -> record(pos, kind, resource, amount, intoEngine, gameTime.getAsLong());
    }

    public void record(GlobalPos pos, Flow.Kind kind, ResourceLocation resource, double amount, boolean intoEngine, long now) {
        ForeignEdge edge = edges.get(pos);
        if (edge == null) {
            edge = new ForeignEdge(pos, Map.of(), true, now);
            edges.put(pos, edge);
            regroup = true;
            structureChanged.run();
        }
        edge.add(new Flow(kind, resource, intoEngine), amount, now);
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

    /** The container tank at {@code pos}, made empty when the network has none; its crossings are counted with {@code gameTime}. */
    public ContainerTank fluidTank(GlobalPos pos, LongSupplier gameTime) {
        ContainerTank tank = tanks.computeIfAbsent(pos, unused -> new ContainerTank(ContainerTank.CAPACITY_MB));
        tank.bind(gameTime, flowsAt(pos, gameTime), saveNeeded);
        return tank;
    }

    /** The edge's block is gone: forget its record and its stores. */
    public void removeEdge(GlobalPos pos) {
        boolean hadEdge = edges.remove(pos) != null;
        boolean hadStore = energy.remove(pos) != null | tanks.remove(pos) != null;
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
            lines.values().forEach(AdaptedLine::checkpoint);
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

    /** The store an adapted line replays a flow of {@code kind} against at the edge {@code pos}; null if it is gone. */
    @Nullable EdgeStore storeAt(GlobalPos pos, Flow.Kind kind) {
        return switch (kind) {
            case ITEM -> {
                Container c = containers.apply(pos);
                if (c != null) yield c;
                Consumer consumer = consumers.apply(pos);
                yield consumer != null && consumer.isLab() ? labSink : null;
            }
            case FLUID -> tankHeld.test(pos) ? null : tankAt(pos); // a handed lumen's tank is the keeper's (#3366)
            case ENERGY -> energy.get(pos);
        };
    }

    /** Tanks whose count is with the factory engine (a handed lumen's fluid lane, #3366): adapted lines leave them be. */
    private static volatile Predicate<GlobalPos> tankHeld = p -> false;

    /** Installs the test of whether a container's tank is held by the engine (Exile Compat's {@code ManifoldLumens}). */
    public static void holdTanks(Predicate<GlobalPos> held) {
        tankHeld = held;
    }

    /** The tank at a container, for a line's export (#3366); null where there is no container. */
    public @Nullable ContainerTank tank(GlobalPos pos) {
        return tankAt(pos);
    }

    /** The tank at a container, made empty if its block entity has not loaded since the server started. */
    private @Nullable ContainerTank tankAt(GlobalPos pos) {
        ContainerTank tank = tanks.get(pos);
        if (tank != null || containers.apply(pos) == null) return tank;
        tank = new ContainerTank(ContainerTank.CAPACITY_MB);
        tanks.put(pos, tank);
        return tank;
    }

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
        lines.values().forEach(AdaptedLine::checkpoint);
        List<AdapterData.Edge> savedEdges = new ArrayList<>(edges.size());
        for (ForeignEdge edge : edges.values()) {
            List<AdapterData.Rate> rates = new ArrayList<>();
            edge.recordForSave(lastTick).forEach((flow, rate) ->
                    rates.add(new AdapterData.Rate(flow.kind(), flow.resource(), flow.intoEngine(), rate, edge.remainder(flow))));
            savedEdges.add(new AdapterData.Edge(edge.pos(), rates));
        }
        List<AdapterData.Energy> savedEnergy = new ArrayList<>(energy.size());
        energy.forEach((pos, buffer) -> savedEnergy.add(new AdapterData.Energy(pos, buffer.storedFe())));
        List<AdapterData.Tank> savedTanks = new ArrayList<>();
        tanks.forEach((pos, tank) -> {
            if (tank.fluid() != null) savedTanks.add(new AdapterData.Tank(pos, tank.fluid(), tank.amountMb()));
        });
        return new AdapterData(savedEdges, savedEnergy, savedTanks);
    }

    /** Loads saved records (as stopped: the first update finds out what runs), FE stores and tanks. */
    public void restore(AdapterData data) {
        for (AdapterData.Edge saved : data.edges()) {
            Map<Flow, Double> record = new HashMap<>();
            for (AdapterData.Rate rate : saved.rates()) record.put(rate.flow(), rate.perTick());
            ForeignEdge edge = new ForeignEdge(saved.pos(), record, false, 0);
            for (AdapterData.Rate rate : saved.rates()) edge.remember(rate.flow(), rate.remainder());
            edges.put(saved.pos(), edge);
        }
        for (AdapterData.Energy saved : data.energy()) {
            GridEnergyBuffer buffer = newEnergyBuffer();
            buffer.setStoredFe(saved.storedFe());
            energy.put(saved.pos(), buffer);
        }
        for (AdapterData.Tank saved : data.tanks()) {
            ContainerTank tank = new ContainerTank(ContainerTank.CAPACITY_MB);
            tank.set(saved.fluid(), saved.amountMb());
            tanks.put(saved.pos(), tank);
        }
        regroup = true;
        recheck = true;
    }

    private static GridEnergyBuffer newEnergyBuffer() {
        return new GridEnergyBuffer(GridInterfaceBlockEntity.CAPACITY_FE, GridInterfaceBlockEntity.MAX_FE_PER_TICK);
    }
}
