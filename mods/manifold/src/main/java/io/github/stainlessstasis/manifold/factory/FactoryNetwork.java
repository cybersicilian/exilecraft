package io.github.stainlessstasis.manifold.factory;

import io.github.stainlessstasis.manifold.*;
import io.github.stainlessstasis.manifold.adapter.AdaptedLine;
import io.github.stainlessstasis.manifold.adapter.ForeignLines;
import io.github.stainlessstasis.manifold.factory_component.*;
import io.github.stainlessstasis.manifold.factory_component.belt.BeltLane;
import io.github.stainlessstasis.manifold.factory_component.belt.LanePort;
import io.github.stainlessstasis.manifold.factory_component.consumer.Consumer;
import io.github.stainlessstasis.manifold.factory_component.container.Container;
import io.github.stainlessstasis.manifold.factory_component.generator.Generator;
import io.github.stainlessstasis.manifold.factory_component.machine.Machine;
import io.github.stainlessstasis.manifold.factory_component.merger.Merger;
import io.github.stainlessstasis.manifold.factory_component.power_producer.PowerProducer;
import io.github.stainlessstasis.manifold.factory_component.producer.Producer;
import io.github.stainlessstasis.manifold.factory_component.splitter.Splitter;
import io.github.stainlessstasis.manifold.factory_power.network.PowerGrid;
import io.github.stainlessstasis.manifold.network.clientbound.BeltSyncPacket;
import io.github.stainlessstasis.manifold.network.clientbound.PowerGridSyncPacket;
import io.github.stainlessstasis.manifold.pollution.PollutionMeter;
import io.github.stainlessstasis.manifold.recipe.MachineRecipe;
import io.github.stainlessstasis.manifold.rules.ClockSettings;
import io.github.stainlessstasis.manifold.rules.FactoryLine;
import io.github.stainlessstasis.manifold.recipe.ManifoldMachineRecipes;
import io.github.stainlessstasis.manifold.util.FactoryUtils;
import io.github.stainlessstasis.manifold.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Predicate;
import java.util.function.Supplier;

public class FactoryNetwork extends SavedData {
    private static final int MAX_ENTRIES_PER_PACKET = 150; // for belt syncing

    private FactoryNetwork() {}

    public static FactoryNetwork create() {
        FactoryNetwork network = new FactoryNetwork();
        network.powerGrid.setDirtyListener(network::setDirty);
        return network;
    }

    // 1.21.1 port: 26.1's SavedDataType (id + codec) is a SavedData.Factory and a file name here; the codec is
    // upstream's, stored under one "network" key.
    public static final String DATA_NAME = Manifold.MODID + "_factory_network";
    private static final com.mojang.serialization.Codec<FactoryNetwork> CODEC =
            Persisted.Snapshot.CODEC.xmap(FactoryNetwork::fromSnapshot, FactoryNetwork::toSnapshot);
    public static final SavedData.Factory<FactoryNetwork> FACTORY =
            new SavedData.Factory<>(FactoryNetwork::create, FactoryNetwork::load, null);

    private static FactoryNetwork load(CompoundTag tag, HolderLookup.Provider registries) {
        if (!tag.contains("network")) return create();
        FactoryNetwork network = CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("network"))
                .resultOrPartial(error -> Manifold.LOGGER.error("Could not load the factory network: {}", error))
                .orElseGet(FactoryNetwork::create);
        network.handOff.load(tag.getCompound("handed"));
        return network;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), this)
                .resultOrPartial(error -> Manifold.LOGGER.error("Could not save the factory network: {}", error))
                .ifPresent(encoded -> tag.put("network", encoded));
        tag.put("handed", handOff.save());
        return tag;
    }

    public static final Port NO_OP_PORT = new Port() {
        @Override public boolean canAccept(Payload payload) { return false; }
        @Override public void accept(Payload payload) {}
    };

    private final Scheduler scheduler = new Scheduler();
    private final PowerGrid powerGrid = new PowerGrid();
    private final LaneManager laneManager = new LaneManager();

    private final Map<GlobalPos, Producer> producers = new HashMap<>();
    private final Map<GlobalPos, Consumer> consumers = new HashMap<>();
    private final Map<GlobalPos, Machine> machines = new HashMap<>();
    // Legacy saves without a bill cannot be interpreted until that exact id loads again.
    private final Map<GlobalPos, Persisted.Machine> unavailable = new HashMap<>();
    private final Map<GlobalPos, Container> containers = new HashMap<>();
    private final Map<GlobalPos, Splitter> splitters = new HashMap<>();
    private final Map<GlobalPos, Merger> mergers = new HashMap<>();
    private final Map<GlobalPos, Generator> generators = new HashMap<>();
    private final Map<GlobalPos, PowerProducer> powerProducers = new HashMap<>();
    private final ForeignLines adapters = new ForeignLines(containers::get, consumers::get, this::setDirty, this::markForSave);

    private final Map<GlobalPos, GlobalPos> producerOutputPos = new HashMap<>();
    // keyed by lane UUID rather than GlobalPos since a lane isn't a single position
    private final Map<UUID, GlobalPos> laneOutputPos = new HashMap<>();
    private final Map<GlobalPos, List<GlobalPos>> machineOutputPos = new HashMap<>();
    private final Map<GlobalPos, GlobalPos> containerOutputPos = new HashMap<>();
    private final Map<GlobalPos, List<GlobalPos>> splitterOutputPos = new HashMap<>();
    private final Map<GlobalPos, GlobalPos> mergerOutputPos = new HashMap<>();

    private final Map<ResourceKey<Level>, Map<ChunkPos, List<BeltSyncPacket.Entry>>> pendingBeltSyncsByDimension = new HashMap<>();
    private boolean tickOrderDirty = true;
    private final FactoryClock<List<GlobalPos>> clock = new FactoryClock<>(ClockSettings.DEFAULT, System::nanoTime);
    private final LoadedChunks loadedChunks = new LoadedChunks();

    private volatile boolean frozen = false;
    /** Lines handed elsewhere (#2215): off the clocks and the scheduler until resumed. */
    private final Set<String> suspendedLines = new HashSet<>();
    private final Set<Object> suspendedNodes = new HashSet<>();
    /** Lines nobody is near, handed to a keeper (#2216). */
    private final LineHandOff handOff = new LineHandOff();
    public boolean isFrozen() {
        return frozen;
    }
    public void setFrozen(boolean frozen) {
        this.frozen = frozen;
    }

    /**
     * Attached to the Overworld specifically, so there's one shared network
     * across all dimensions rather than a separate one per dimension.
     */
    public static FactoryNetwork get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public Scheduler getScheduler() {
        return scheduler;
    }

    public PowerGrid getPowerGrid() {
        return powerGrid;
    }

    public LaneManager getLaneManager() {
        return laneManager;
    }

    /** Adapters for other mods' machines (#1144): edge records, adapted lines, grid interface FE stores. */
    public ForeignLines getAdapters() {
        return adapters;
    }

    /** Marks the network for saving without re-sorting the clock (state changed, not structure). */
    public void markForSave() {
        super.setDirty(true);
    }

    private <T> T getOrCreate(Map<GlobalPos, T> registry, GlobalPos pos, Supplier<T> factory) {
        return registry.computeIfAbsent(pos, unused -> {
            setDirty();
            return factory.get();
        });
    }

    public Producer getOrCreateProducer(GlobalPos pos, Supplier<Producer> factory) {
        return getOrCreate(producers, pos, () -> {
            Producer producer = factory.get();
            producer.setRunMeter(new PollutionMeter(pos));
            return producer;
        });
    }

    public @Nullable Producer getProducer(GlobalPos pos) {
        return producers.getOrDefault(pos, null);
    }

    public Consumer getOrCreateConsumer(GlobalPos pos, Supplier<Consumer> factory) {
        return getOrCreate(consumers, pos, factory);
    }

    public Machine getOrCreateMachine(GlobalPos pos, Supplier<Machine> factory) {
        return getOrCreate(machines, pos, () -> {
            Machine machine = factory.get();
            if (unavailable.containsKey(pos)) machine.waitForRecipe(-1, true);
            machine.setRunMeter(new PollutionMeter(pos));
            return machine;
        });
    }

    public Container getOrCreateContainer(GlobalPos pos, Supplier<Container> factory) {
        return getOrCreate(containers, pos, factory);
    }

    public Splitter getOrCreateSplitter(GlobalPos pos, Supplier<Splitter> factory) {
        return getOrCreate(splitters, pos, factory);
    }

    public Merger getOrCreateMerger(GlobalPos pos, Supplier<Merger> factory) {
        return getOrCreate(mergers, pos, factory);
    }

    public Generator getOrCreateGenerator(GlobalPos pos, Supplier<Generator> factory) {
        return getOrCreate(generators, pos, () -> {
            Generator generator = factory.get();
            generator.setRunMeter(new PollutionMeter(pos));
            return generator;
        });
    }

    public @Nullable Generator getGenerator(GlobalPos pos) {
        return generators.getOrDefault(pos, null);
    }

    public PowerProducer getOrCreatePowerProducer(GlobalPos pos, Supplier<PowerProducer> factory) {
        return getOrCreate(powerProducers, pos, factory);
    }

    public @Nullable PowerProducer getPowerProducer(GlobalPos pos) {
        return powerProducers.getOrDefault(pos, null);
    }

    public Port getPortAt(GlobalPos pos, @Nullable Direction fromDirection) {
        BeltLane lane = laneManager.laneAt(pos);
        if (lane != null) return new LanePort(laneManager, pos);

        Consumer consumer = consumers.get(pos);
        if (consumer != null) {
            return (fromDirection == null || consumer.acceptsFrom(fromDirection)) ? consumer : null;
        }

        Generator generator = generators.get(pos);
        if (generator != null) {
            return (fromDirection == null || generator.acceptsFrom(fromDirection)) ? generator : null;
        }

        Container container = containers.get(pos);
        if (container != null) return container;

        Machine machine = machines.get(pos);
        if (machine != null && fromDirection != null) return machine.inputPortForFace(fromDirection.getOpposite());

        Merger merger = mergers.get(pos);
        if (merger != null && fromDirection != null) return merger.inputPortForFace(fromDirection.getOpposite());

        Splitter splitter = splitters.get(pos);
        if (splitter != null) return splitter.inputPort;

        return null;
    }

    // --- belt lanes ---

    @SuppressWarnings("UnusedReturnValue")
    public BeltLane attachBeltBlock(
            GlobalPos pos, double speed, double minGap, @Nullable GlobalPos inputNeighbor, @Nullable GlobalPos outputNeighbor
    ) {
        BeltLane lane = laneManager.attachBlock(pos, speed, minGap, inputNeighbor, outputNeighbor);
        setDirty();
        return lane;
    }

    public void linkLaneOutput(GlobalPos beltPos, GlobalPos outputPos, Direction outputDirection) {
        BeltLane lane = laneManager.laneAt(beltPos);
        if (lane == null || !beltPos.equals(lane.tailBlock())) return;

        Port port = getPortAt(outputPos, outputDirection);
        Port resolved = (port != null) ? port : NO_OP_PORT;
        boolean unchanged = resolved.equals(lane.getOutput()) && outputPos.equals(laneOutputPos.get(lane.getId()));
        if (unchanged) return;

        lane.setOutput(resolved);
        laneOutputPos.put(lane.getId(), outputPos);
        setDirty();
    }

    /**
     * @param gapFillerPort The Port which fills the gap left by the belt.
     *                      Will eventually be used for splitter and merger inlining (like in Satisfactory)
     */
    public void detachBeltBlock(ServerLevel level, GlobalPos pos, Port gapFillerPort) {
        LaneManager.LaneReference ref = laneManager.getReference(pos);
        UUID originalLaneId = (ref != null) ? ref.laneId() : null;

        laneManager.detachBlock(pos, gapFillerPort, (removedPos, ejected) -> dropEjectedItems(level, removedPos, ejected));

        if (originalLaneId != null) {
            laneOutputPos.remove(originalLaneId);
        }
        setDirty();
    }

    private void dropEjectedItems(ServerLevel level, GlobalPos removedPos, List<BeltLane.BeltItem> items) {
        if (ManifoldConfig.BELTS_DROP_ITEMS.isFalse()) return;

        BlockPos blockPos = removedPos.pos();
        for (BeltLane.BeltItem item : items) {
            Payload payload = item.getPayload();
            ItemStack stack = PayloadItems.toItemStack(payload.itemId(), payload.count());
            if (stack == null) continue;
            ItemEntity entity = new ItemEntity(
                    level, blockPos.getX() + 0.5, blockPos.getY() + 0.67, blockPos.getZ() + 0.5, stack);
            level.addFreshEntity(entity);
        }
    }

    // --- ok no more belt lanes ---

    /** Links the output of a single-slot component, e.g. Producer, Container, Merger */
    private <T extends FactoryComponent> void linkSingleOutput(
            Map<GlobalPos, T> registry, Map<GlobalPos, GlobalPos> outputPosMap,
            GlobalPos pos, GlobalPos outputPos, Direction outputDirection
    ) {
        T component = registry.get(pos);
        Port port = getPortAt(outputPos, outputDirection);
        if (component == null || port == null) return;

        component.setOutputPort(0, port);
        outputPosMap.put(pos, outputPos);
        setDirty();
    }

    /** Links one output slot of a multi-slot component, e.g. Machine, Splitter */
    private <T extends FactoryComponent> void linkSlotOutput(
            Map<GlobalPos, T> registry, Map<GlobalPos, List<GlobalPos>> outputPosMap,
            GlobalPos pos, int slotIndex, GlobalPos outputPos, Direction outputDirection
    ) {
        T component = registry.get(pos);
        Port port = getPortAt(outputPos, outputDirection);
        if (component == null || port == null) return;

        component.setOutputPort(slotIndex, port);
        List<GlobalPos> slots = outputPosMap.computeIfAbsent(pos, unused -> new ArrayList<>(component.outputSlotCount()));
        while (slots.size() <= slotIndex) slots.add(null);
        slots.set(slotIndex, outputPos);
        setDirty();
    }

    public void linkProducerOutput(GlobalPos producerPos, GlobalPos outputPos, Direction outputDirection) {
        linkSingleOutput(producers, producerOutputPos, producerPos, outputPos, outputDirection);
    }

    public void linkContainerOutput(GlobalPos containerPos, GlobalPos outputPos, Direction outputDirection) {
        linkSingleOutput(containers, containerOutputPos, containerPos, outputPos, outputDirection);
    }

    public void linkMachineOutput(GlobalPos machinePos, int slotIndex, GlobalPos outputPos, Direction outputDirection) {
        linkSlotOutput(machines, machineOutputPos, machinePos, slotIndex, outputPos, outputDirection);
    }

    public void linkSplitterOutput(GlobalPos splitterPos, int slotIndex, GlobalPos outputPos, Direction outputDirection) {
        linkSlotOutput(splitters, splitterOutputPos, splitterPos, slotIndex, outputPos, outputDirection);
    }

    public void linkMergerOutput(GlobalPos mergerPos, GlobalPos outputPos, Direction outputDirection) {
        linkSingleOutput(mergers, mergerOutputPos, mergerPos, outputPos, outputDirection);
    }

    private <T> void removeComponent(
            Map<GlobalPos, T> registry, @Nullable Map<GlobalPos, ?> outputPosMap,
            GlobalPos pos, @Nullable java.util.function.Consumer<T> onRemoved
    ) {
        clearReferencesTo(pos);
        T removed = registry.remove(pos);
        if (removed == null) return;

        if (onRemoved != null) onRemoved.accept(removed);
        if (outputPosMap != null) outputPosMap.remove(pos);
        setDirty();
    }

    public void removeProducer(GlobalPos pos) {
        removeComponent(producers, producerOutputPos, pos, Producer::cancelScheduledTask);
    }

    public void removeConsumer(GlobalPos pos) {
        removeComponent(consumers, null, pos, null);
        adapters.removeEdge(pos);
    }

    public void removeMachine(GlobalPos pos) {
        removeComponent(machines, machineOutputPos, pos, Machine::cancelScheduledTask);
    }

    public void removeContainer(GlobalPos pos) {
        removeComponent(containers, containerOutputPos, pos, null);
        adapters.removeEdge(pos);
    }

    public void removeSplitter(GlobalPos pos) {
        removeComponent(splitters, splitterOutputPos, pos, null);
    }

    public void removeMerger(GlobalPos pos) {
        removeComponent(mergers, mergerOutputPos, pos, null);
    }

    public void removeGenerator(GlobalPos pos) {
        removeComponent(generators, null, pos, Generator::cancelScheduledTask);
    }

    public void removePowerProducer(GlobalPos pos) {
        removeComponent(powerProducers, null, pos, null);
    }

    /** Unlinks any single-slot component whose output pointed at removedPos, then drops the entry */
    private <T extends FactoryComponent> void clearSingleOutputReferencesTo(
            Map<GlobalPos, T> registry, Map<GlobalPos, GlobalPos> outputPosMap, GlobalPos removedPos
    ) {
        for (var entry : outputPosMap.entrySet()) {
            if (!removedPos.equals(entry.getValue())) continue;
            T component = registry.get(entry.getKey());
            if (component != null) component.setOutputPort(0, NO_OP_PORT);
        }
        outputPosMap.entrySet().removeIf(e -> removedPos.equals(e.getValue()));
    }

    /** Unlinks any multi-slot component's slot(s) that pointed at removedPos, then clears those slots */
    private <T extends FactoryComponent> void clearSlotOutputReferencesTo(
            Map<GlobalPos, T> registry, Map<GlobalPos, List<GlobalPos>> outputPosMap, GlobalPos removedPos
    ) {
        for (var entry : outputPosMap.entrySet()) {
            List<GlobalPos> slots = entry.getValue();
            for (int i = 0; i < slots.size(); i++) {
                if (!removedPos.equals(slots.get(i))) continue;
                T component = registry.get(entry.getKey());
                if (component != null) component.setOutputPort(i, NO_OP_PORT);
                slots.set(i, null);
            }
        }
    }

    private void clearReferencesTo(GlobalPos removedPos) {
        laneOutputPos.entrySet().removeIf(entry -> {
            if (!removedPos.equals(entry.getValue())) return false;
            BeltLane lane = laneManager.getLane(entry.getKey());
            if (lane != null) lane.setOutput(NO_OP_PORT);
            return true;
        });

        clearSingleOutputReferencesTo(producers, producerOutputPos, removedPos);
        clearSingleOutputReferencesTo(containers, containerOutputPos, removedPos);
        clearSingleOutputReferencesTo(mergers, mergerOutputPos, removedPos);
        clearSlotOutputReferencesTo(machines, machineOutputPos, removedPos);
        clearSlotOutputReferencesTo(splitters, splitterOutputPos, removedPos);
    }

    @Override
    public void setDirty(boolean dirty) {
        super.setDirty(dirty);
        tickOrderDirty = true;
    }

    /** Set when any chunk loads or unloads; the clock asks its anchors again on the next tick. */
    private static volatile boolean chunksChanged = true;

    public static void onChunkLoadedOrUnloaded() {
        chunksChanged = true;
    }

    public void tickAll(ServerLevel level, long currentTick) {
        clock.setSettings(ManifoldConfig.clockSettings());
        if (chunksChanged) {
            chunksChanged = false;
            clock.invalidateLoaded();
            adapters.invalidate();
        }
        loadedChunks.reset(level.getServer());
        MinecraftServer server = level.getServer();
        tickEngine(currentTick, loadedChunks::isLoaded, pos -> runsBlockEntities(server, pos));
        if (currentTick % clock.settings().stepTicks() == 0) tickHandOff(currentTick, loadedChunks::isLoaded);

        for (var chunkMap : pendingBeltSyncsByDimension.values())
            for (var list : chunkMap.values()) list.clear();

        for (BeltLane lane : laneManager.getAllLanes().values()) {
            if (!lane.hasUnsyncedChanges(currentTick)) continue;

            GlobalPos headPos = lane.headBlock();
            ResourceKey<Level> dim = headPos.dimension();
            ServerLevel laneLevel = level.getServer().getLevel(dim);
            if (laneLevel == null) {
                lane.markSynced(currentTick);
                continue;
            }

            BlockPos pos = headPos.pos();
            ChunkPos chunkPos = new ChunkPos(pos);

            if (laneLevel.getChunkSource().chunkMap.getPlayers(chunkPos, false).isEmpty()) {
                lane.markSynced(currentTick);
                continue;
            }

            List<GlobalPos> blocks = lane.getBlocks();
            List<BlockPos> blockPositions = new ArrayList<>(blocks.size());
            for (GlobalPos globalPos : blocks) blockPositions.add(globalPos.pos());

            BeltSyncPacket.Entry entry = new BeltSyncPacket.Entry(
                    pos, blockPositions, currentTick, lane.getItemSnapshots(), lane.isFrontJammed()
            );

            pendingBeltSyncsByDimension
                    .computeIfAbsent(dim, unused -> new HashMap<>())
                    .computeIfAbsent(chunkPos, unused -> new ArrayList<>())
                    .add(entry);

            lane.markSynced(currentTick);
        }

        for (var dimEntry : pendingBeltSyncsByDimension.entrySet()) {
            ServerLevel targetLevel = level.getServer().getLevel(dimEntry.getKey());
            if (targetLevel == null) continue;

            for (var chunkEntry : dimEntry.getValue().entrySet()) {
                List<BeltSyncPacket.Entry> entries = chunkEntry.getValue();
                if (entries.isEmpty()) continue;

                for (int start = 0; start < entries.size(); start += MAX_ENTRIES_PER_PACKET) {
                    int end = Math.min(start + MAX_ENTRIES_PER_PACKET, entries.size());
                    BeltSyncPacket payload = new BeltSyncPacket(new ArrayList<>(entries.subList(start, end)));
                    PacketDistributor.sendToPlayersTrackingChunk(targetLevel, chunkEntry.getKey(), payload);
                }
            }
        }

        if (powerGrid.areEdgesDirtySinceSync()) {
            Set<PowerGrid.Edge> allEdges = powerGrid.getEdges();

            for (ServerLevel dimLevel : level.getServer().getAllLevels()) {
                List<PowerGridSyncPacket.Entry> dimEntries = new ArrayList<>();
                for (PowerGrid.Edge edge : allEdges) {
                    boolean sameDimension = edge.nodeA().dimension().equals(dimLevel.dimension())
                            && edge.nodeB().dimension().equals(dimLevel.dimension());
                    if (sameDimension) {
                        dimEntries.add(new PowerGridSyncPacket.Entry(edge.nodeA().pos(), edge.nodeB().pos()));
                    }
                }
                PacketDistributor.sendToPlayersInDimension(dimLevel, new PowerGridSyncPacket(dimEntries));
            }

            powerGrid.markEdgesSynced();
        }

    }

    /**
     * One engine tick without the client sync: power, the scheduler, then both clocks (docs/simulation-engine.md,
     * "Performance"). A component is live while any position it occupies is {@code loaded}, measured otherwise.
     */
    public void tickEngine(long currentTick, Predicate<GlobalPos> loaded) {
        tickEngine(currentTick, loaded, loaded);
    }

    /**
     * As {@link #tickEngine(long, Predicate)}; {@code foreignRunning} says where other mods' block entities run
     * (their chunk ticks them), which decides whether an adapted line is the mod's or the engine's to run (#1144).
     */
    public void tickEngine(long currentTick, Predicate<GlobalPos> loaded, Predicate<GlobalPos> foreignRunning) {
        long start = System.nanoTime();
        powerGrid.tick();
        scheduler.tick(currentTick);
        adapters.update(currentTick, clock.settings().stepTicks(), foreignRunning);

        if (tickOrderDirty) {
            clock.setOrder(computeTickOrder());
            tickOrderDirty = false;
        }
        clock.tick(currentTick, anchors -> {
            for (GlobalPos pos : anchors) if (loaded.test(pos)) return true;
            return false;
        });
        clock.stats().recordEngine(System.nanoTime() - start);
    }

    public FactoryClock<List<GlobalPos>> getClock() {
        return clock;
    }

    /** Downstream first, so a component's outputs have moved before it hands them items; one phase per line. */
    private List<FactoryClock.Entry<List<GlobalPos>>> computeTickOrder() {
        Set<Object> visited = new HashSet<>();
        List<Object> order = new ArrayList<>();

        Set<Object> allNodes = new LinkedHashSet<>();
        allNodes.addAll(producers.keySet());
        allNodes.addAll(laneManager.getAllLanes().keySet());
        allNodes.addAll(machines.keySet());
        allNodes.addAll(containers.keySet());
        allNodes.addAll(consumers.keySet());
        allNodes.addAll(splitters.keySet());
        allNodes.addAll(mergers.keySet());

        for (Object start : allNodes) {
            if (!visited.contains(start)) visitIterative(start, order, visited);
        }

        Map<Object, Integer> phases = linePhases(allNodes);
        Map<Object, FactoryClock.Entry<List<GlobalPos>>> entries = new LinkedHashMap<>();
        Map<Object, List<GlobalPos>> laneAnchors = new HashMap<>();
        for (Object node : order) {
            if (suspendedNodes.contains(node)) continue;
            int phase = phases.getOrDefault(node, 0);
            if (node instanceof UUID laneId) {
                BeltLane lane = laneManager.getLane(laneId);
                if (lane == null) continue;
                List<GlobalPos> anchors = new ArrayList<>(3);
                anchors.add(lane.headBlock());
                if (lane.size() > 1) anchors.add(lane.tailBlock());
                laneAnchors.put(node, anchors);
                entries.put(node, new FactoryClock.Entry<>(lane, anchors, phase));
                continue;
            }
            GlobalPos pos = (GlobalPos) node;
            Steppable target = steppableAt(pos);
            if (target != null) entries.put(node, new FactoryClock.Entry<>(target, List.of(pos), phase));
        }
        for (var entry : entries.entrySet()) {
            Object feeder = entry.getKey();
            for (Object out : outputsOf(feeder)) {
                FactoryClock.Entry<List<GlobalPos>> receiver = entries.get(out);
                if (receiver == null) continue;
                receiver.addFeeder(entry.getValue());
                // A lane is also live while whatever feeds it is loaded, so a live feeder never fills a still lane.
                List<GlobalPos> anchors = laneAnchors.get(out);
                if (anchors != null) {
                    anchors.add(feeder instanceof GlobalPos pos ? pos : ((BeltLane) entry.getValue().target()).tailBlock());
                }
            }
        }
        List<FactoryClock.Entry<List<GlobalPos>>> result = new ArrayList<>(entries.values());
        // Adapted lines (#1144) step after the engine's own components, in the phase of their first edge's line.
        for (AdaptedLine line : adapters.lines(ManifoldConfig.adapterLineRadius())) {
            result.add(new FactoryClock.Entry<>(line, line.anchors(), phases.getOrDefault(line.anchors().getFirst(), 0)));
        }
        return result;
    }

    /** Whether block entities run at {@code pos}: its chunk is in block-ticking range, so other mods' machines work. */
    private static boolean runsBlockEntities(MinecraftServer server, GlobalPos pos) {
        ServerLevel level = server.getLevel(pos.dimension());
        return level != null && level.shouldTickBlocksAt(pos.pos());
    }

    private @Nullable Steppable steppableAt(GlobalPos pos) {
        if (splitters.containsKey(pos)) return null; // splitters pass items straight through
        Producer producer = producers.get(pos);
        if (producer != null) return producer;
        Merger merger = mergers.get(pos);
        if (merger != null) return merger;
        Machine machine = machines.get(pos);
        if (machine != null) return machine;
        Container container = containers.get(pos);
        if (container != null) return container;
        return consumers.get(pos);
    }

    /** Numbers the connected lines (union-find over output links); a line's components share a measured phase. */
    private Map<Object, Integer> linePhases(Set<Object> nodes) {
        Map<Object, Object> parent = new HashMap<>();
        for (Object node : nodes) {
            for (Object out : outputsOf(node)) {
                Object a = findRoot(parent, node), b = findRoot(parent, out);
                if (!a.equals(b)) parent.put(a, b);
            }
        }
        for (LineBelts.Link link : LineBelts.links()) { // another mod's belt between two lines makes them one (#2626)
            Object head = nodeAmong(link.head(), nodes), tail = nodeAmong(link.tail(), nodes);
            if (head == null || tail == null) continue;
            Object a = findRoot(parent, head), b = findRoot(parent, tail);
            if (!a.equals(b)) parent.put(a, b);
        }
        Map<Object, Integer> rootPhase = new HashMap<>();
        Map<Object, Integer> phases = new HashMap<>(nodes.size());
        for (Object node : nodes) {
            phases.put(node, rootPhase.computeIfAbsent(findRoot(parent, node), unused -> rootPhase.size()));
        }
        return phases;
    }

    /** The connected lines as data (#2214, {@link LineExport}): each one's stores and measured stages. */
    public List<FactoryLine> exportLines(long time) {
        List<Object> order = nodeOrder();
        return LineExport.export(view(), order, linePhases(new LinkedHashSet<>(order)), time);
    }

    private LineExport.View view() {
        return new LineExport.View(producers, machines, containers, consumers, splitters, mergers, generators,
                laneManager, powerGrid, this::outputsOf, this::resolveNode, machineOutputPos, adapters::tank);
    }

    /** Each line's nodes by its id ({@link LineExport#lineId}). */
    private Map<String, List<Object>> lineNodes() {
        List<Object> order = nodeOrder();
        return LineExport.groups(view(), order, linePhases(new LinkedHashSet<>(order)));
    }

    /** Hands lines with no piece {@code loaded} to the keeper and takes back the rest ({@link LineHandOff}, #2216). */
    public void tickHandOff(long now, Predicate<GlobalPos> loaded) {
        handOff.tick(this, now, loaded);
    }

    public LineHandOff getHandOff() {
        return handOff;
    }

    /** The stores of a suspended line's data at its places, for the belts touching it ({@link LineBelts}, #2400). */
    LineBelts.Stores beltStores(FactoryLine line, List<GlobalPos> places) {
        return LineExport.stores(view(), line, places);
    }

    /** Every place each line occupies (its components' blocks and its belts), by line id. */
    Map<String, List<GlobalPos>> linePlaces() {
        Map<String, List<GlobalPos>> out = new LinkedHashMap<>();
        lineNodes().forEach((id, nodes) -> {
            List<GlobalPos> places = new ArrayList<>();
            for (Object node : nodes) {
                if (node instanceof GlobalPos pos) places.add(pos);
                else if (node instanceof UUID lane && laneManager.getLane(lane) != null) places.addAll(laneManager.getLane(lane).getBlocks());
            }
            if (!places.isEmpty()) out.put(id, places);
        });
        return out;
    }

    /** The ids of the lines now in the network. */
    public Set<String> lineIds() {
        return lineNodes().keySet();
    }

    public boolean isSuspended(String lineId) {
        return suspendedLines.contains(lineId);
    }

    /**
     * Takes a line off both clocks and the scheduler (#2215): it neither ticks nor schedules until {@link #resume}.
     * Returns the line as data at that moment, or null if there is no such line or it is already suspended.
     */
    public @Nullable FactoryLine suspend(String lineId, long time) {
        return suspend(lineId, time, null);
    }

    /**
     * As {@link #suspend(String, long)}, the line found by the {@code places} it had when it was handed (#2638): a belt
     * link learnt since may have joined it to another line or split it, so its id no longer names its own pieces.
     * Without places, the line now under {@code lineId}.
     */
    @Nullable FactoryLine suspend(String lineId, long time, @Nullable List<GlobalPos> places) {
        List<Object> nodes = places != null && !places.isEmpty() ? nodesAt(places) : lineNodes().get(lineId);
        if (nodes == null || nodes.isEmpty() || suspendedLines.contains(lineId)) return null;
        if (places == null) for (Object node : nodes) {
            Machine machine = machines.get(node);
            if (machine != null && !machine.available()) return null;
        }
        FactoryLine data = LineExport.exportLine(view(), nodes, time);
        for (Object node : nodes) {
            if (!(node instanceof GlobalPos pos)) continue;
            Producer producer = producers.get(pos);
            if (producer != null) producer.pauseForPowerLoss();
            Machine machine = machines.get(pos);
            if (machine != null) machine.handOver();
            Generator generator = generators.get(pos);
            if (generator != null) generator.suspend();
        }
        suspendedLines.add(lineId);
        suspendedNodes.addAll(nodes);
        tickOrderDirty = true;
        setDirty();
        return data;
    }

    /**
     * Writes a line replayed elsewhere back into its components and puts it on the clocks again (#2215); with no
     * replay ({@code null}), it goes on as it stood when suspended.
     */
    public void resume(String lineId, @Nullable FactoryLine replayed) {
        resume(lineId, replayed, null);
    }

    /** As {@link #resume(String, FactoryLine)}, the line found by the places it was handed with (#2638). */
    void resume(String lineId, @Nullable FactoryLine replayed, @Nullable List<GlobalPos> places) {
        List<Object> nodes = places != null && !places.isEmpty() ? nodesAt(places) : lineNodes().get(lineId);
        if (nodes == null || !suspendedLines.contains(lineId)) return;
        if (replayed != null && replayed.stages.stream().anyMatch(s -> s.craft != null)
                && !LineExport.compatible(view(), nodes, replayed)) return;
        if (replayed != null) LineExport.write(view(), nodes, replayed);
        suspendedLines.remove(lineId);
        for (Object node : nodes) {
            if (!(node instanceof GlobalPos pos)) continue;
            Producer producer = producers.get(pos);
            if (producer != null) producer.resumeFromPowerLoss();
            Machine machine = machines.get(pos);
            if (machine != null) machine.takeBack();
            Generator generator = generators.get(pos);
            if (generator != null) generator.resume();
        }
        suspendedNodes.removeAll(nodes);
        tickOrderDirty = true;
        setDirty();
    }

    /** Every node, downstream first (the clock's order), generators included. */
    List<Object> nodeOrder() {
        Set<Object> all = new LinkedHashSet<>();
        all.addAll(producers.keySet());
        all.addAll(laneManager.getAllLanes().keySet());
        all.addAll(machines.keySet());
        all.addAll(containers.keySet());
        all.addAll(consumers.keySet());
        all.addAll(splitters.keySet());
        all.addAll(mergers.keySet());
        all.addAll(generators.keySet());
        Set<Object> visited = new HashSet<>();
        List<Object> order = new ArrayList<>();
        for (Object start : all) if (!visited.contains(start)) visitIterative(start, order, visited);
        return order;
    }

    /** The nodes at {@code places} (a line's components and lane blocks), each once, in order. */
    private List<Object> nodesAt(List<GlobalPos> places) {
        Set<Object> out = new LinkedHashSet<>();
        for (GlobalPos p : places) {
            Object node = resolveNode(p);
            if (node != null) out.add(node);
        }
        return new ArrayList<>(out);
    }

    /** The first of {@code places} that is one of {@code nodes}, or null. */
    private @Nullable Object nodeAmong(List<GlobalPos> places, Set<Object> nodes) {
        for (GlobalPos p : places) {
            Object node = resolveNode(p);
            if (node != null && nodes.contains(node)) return node;
        }
        return null;
    }

        private static Object findRoot(Map<Object, Object> parent, Object node) {
        Object root = node;
        for (Object up = parent.get(root); up != null; up = parent.get(root)) root = up;
        for (Object at = node; !at.equals(root); ) { // path compression
            Object up = parent.get(at);
            parent.put(at, root);
            at = up;
        }
        return root;
    }

    private @Nullable Object resolveNode(GlobalPos pos) {
        LaneManager.LaneReference ref = laneManager.getReference(pos);
        if (ref != null) return ref.laneId();
        if (       producers.containsKey(pos)
                || machines.containsKey(pos)
                || containers.containsKey(pos)
                || consumers.containsKey(pos)
                || splitters.containsKey(pos)
                || mergers.containsKey(pos)
                || generators.containsKey(pos) // a burner fed by a lane is part of its line (#2214); it never steps
        ) {
            return pos;
        }
        return null;
    }

    private List<Object> outputsOf(Object node) {
        if (node instanceof UUID laneId) {
            GlobalPos out = laneOutputPos.get(laneId);
            if (out == null) return List.of();
            Object resolved = resolveNode(out);
            return resolved != null ? List.of(resolved) : List.of();
        }

        GlobalPos pos = (GlobalPos) node;
        // #1143: resolved like the others (upstream returned the raw position, which the DFS could not follow into
        // a lane, so producers and containers ticked before the lanes they feed).
        if (producers.containsKey(pos)) return resolvedOutput(producerOutputPos.get(pos));
        if (containers.containsKey(pos)) return resolvedOutput(containerOutputPos.get(pos));

        if (machines.containsKey(pos)) {
            List<GlobalPos> outs = machineOutputPos.get(pos);
            if (outs == null || outs.isEmpty()) return List.of();

            List<Object> resolvedOutputs = new ArrayList<>();
            for (GlobalPos outPos : outs) {
                if (outPos != null) {
                    Object resolved = resolveNode(outPos);
                    if (resolved != null) {
                        resolvedOutputs.add(resolved);
                    }
                }
            }
            return resolvedOutputs;
        }

        if (splitters.containsKey(pos)) {
            List<GlobalPos> outs = splitterOutputPos.get(pos);
            if (outs == null || outs.isEmpty()) return List.of();

            List<Object> resolvedOutputs = new ArrayList<>();
            for (GlobalPos outPos : outs) {
                if (outPos != null) {
                    Object resolved = resolveNode(outPos);
                    if (resolved != null) resolvedOutputs.add(resolved);
                }
            }
            return resolvedOutputs;
        }

        if (mergers.containsKey(pos)) {
            GlobalPos out = mergerOutputPos.get(pos);
            if (out == null) return List.of();
            Object resolved = resolveNode(out);
            return resolved != null ? List.of(resolved) : List.of();
        }

        return List.of();
    }

    private List<Object> resolvedOutput(@Nullable GlobalPos out) {
        Object resolved = out != null ? resolveNode(out) : null;
        return resolved != null ? List.of(resolved) : List.of();
    }

    private void visitIterative(Object start, List<Object> order, Set<Object> visited) {
        Deque<Object> stack = new ArrayDeque<>();
        Deque<Iterator<Object>> pendingOutputs = new ArrayDeque<>();
        Set<Object> onStack = new HashSet<>();

        stack.push(start);
        onStack.add(start);
        pendingOutputs.push(outputsOf(start).iterator());

        while (!stack.isEmpty()) {
            Object node = stack.peek();
            Iterator<Object> outIter = pendingOutputs.peek();

            boolean pushedChild = false;
            while (outIter != null && outIter.hasNext()) {
                Object next = outIter.next();
                if (!visited.contains(next) && !onStack.contains(next)) {
                    stack.push(next);
                    onStack.add(next);
                    pendingOutputs.push(outputsOf(next).iterator());
                    pushedChild = true;
                    break;
                }
            }
            if (pushedChild) continue;

            stack.pop();
            pendingOutputs.pop();
            onStack.remove(node);
            visited.add(node);
            order.add(node);
        }
    }


    private Persisted.Snapshot toSnapshot() {
        List<Persisted.Producer> persistedProducers = new ArrayList<>();
        for (Map.Entry<GlobalPos, Producer> entry : producers.entrySet()) {
            GlobalPos pos = entry.getKey();
            Producer producer = entry.getValue();
            persistedProducers.add(new Persisted.Producer(
                    pos, producer.getItemId(), producer.getInterval(),
                    Optional.ofNullable(producerOutputPos.get(pos)),
                    producer.isActive(),
                    producer.getBufferedCount(),
                    producer.getNextProductionTick(),
                    producer.isPowered(),
                    producer.getPausedRemainingTicks(),
                    Optional.ofNullable(producer.getKind())
            ));
        }

        List<Persisted.BeltLane> persistedLanes = new ArrayList<>();
        for (BeltLane lane : laneManager.getAllLanes().values()) {
            List<GlobalPos> blocks = lane.getBlocks();
            List<Persisted.BeltItem> items = new ArrayList<>();
            for (BeltLane.ItemSnapshot snapshot : lane.getItemSnapshots()) {
                items.add(new Persisted.BeltItem(snapshot.id(), snapshot.position(), snapshot.itemId()));
            }
            persistedLanes.add(new Persisted.BeltLane(lane.getId(), blocks, lane.getSpeed(), lane.getMinGap(),
                    Optional.ofNullable(laneOutputPos.get(lane.getId())), items));
        }

        List<Persisted.Consumer> persistedConsumers = new ArrayList<>();
        for (Map.Entry<GlobalPos, Consumer> entry : consumers.entrySet()) {
            GlobalPos pos = entry.getKey();
            Consumer consumer = entry.getValue();
            persistedConsumers.add(new Persisted.Consumer(
                    pos, consumer.getCapacity(), consumer.getProcessTime(), consumer.getBufferedItemIds(),
                    Optional.ofNullable(consumer.getProcessingItemId()), consumer.getProcessStartTick(), consumer.getConsumedCount(),
                    consumer.isLab())
            );
        }

        List<Persisted.Machine> persistedMachines = new ArrayList<>(unavailable.values());
        for (Map.Entry<GlobalPos, Machine> entry : machines.entrySet()) {
            GlobalPos pos = entry.getKey();
            if (unavailable.containsKey(pos)) continue;
            Machine machine = entry.getValue();
            var recipe = machine.getRecipe();
            var bill = new MachineRecipe.Data(recipe.machineType(), recipe.inputs(), recipe.outputs(), recipe.durationTicks());

            Map<Integer, GlobalPos> outputPositions = new HashMap<>();
            List<GlobalPos> slots = machineOutputPos.get(pos);
            if (slots != null) {
                for (int i = 0; i < slots.size(); i++) {
                    GlobalPos outPos = slots.get(i);
                    if (outPos != null) outputPositions.put(i, outPos);
                }
            }

            persistedMachines.add(new Persisted.Machine(
                    pos, machine.getRecipe().id(), machine.getBufferMultiplier(),
                    machine.isCrafting(), machine.isStalled(), machine.getCraftCompletionTick(),
                    machine.getInputCounts(), machine.getOutputCounts(),
                    machine.getInputFaceAssignments(), machine.getOutputFaceAssignments(),
                    outputPositions,
                    machine.isPowered(),
                    machine.getPausedRemainingTicks(),
                    machine.getPace(),
                    Optional.of(new Persisted.Work(bill, machine.remainingWork(), machine.measuredWindow()))
            ));
        }

        List<Persisted.Container> persistedContainers = new ArrayList<>();
        for (Map.Entry<GlobalPos, Container> entry : containers.entrySet()) {
            GlobalPos pos = entry.getKey();
            Container container = entry.getValue();
            List<Persisted.ContainerSlot> slotData = new ArrayList<>();
            for (Payload payload : container.snapshotSlots()) {
                slotData.add(payload == null
                        ? Persisted.ContainerSlot.EMPTY
                        : new Persisted.ContainerSlot(Optional.of(payload.itemId()), payload.count()));
            }
            persistedContainers.add(new Persisted.Container(
                    pos, container.getSlotCount(), slotData, Optional.ofNullable(containerOutputPos.get(pos)))
            );
        }

        List<Persisted.Splitter> persistedSplitters = new ArrayList<>();
        for (Map.Entry<GlobalPos, Splitter> entry : splitters.entrySet()) {
            GlobalPos pos = entry.getKey();
            Splitter splitter = entry.getValue();
            Map<Integer, GlobalPos> outputPositions = new HashMap<>();
            List<GlobalPos> slots = splitterOutputPos.get(pos);
            if (slots != null) {
                for (int i = 0; i < slots.size(); i++) {
                    GlobalPos outPos = slots.get(i);
                    if (outPos != null) outputPositions.put(i, outPos);
                }
            }
            persistedSplitters.add(new Persisted.Splitter(
                    pos, splitter.getNextOutputIndex(), splitter.getOutputFaceAssignments(), outputPositions)
            );
        }

        List<Persisted.Merger> persistedMergers = new ArrayList<>();
        for (Map.Entry<GlobalPos, Merger> entry : mergers.entrySet()) {
            GlobalPos pos = entry.getKey();
            Merger merger = entry.getValue();
            List<List<ResourceLocation>> queues = merger.getAllBufferedItemIds();
            Map<Integer, ResourceLocation> bufferedItemIds = new HashMap<>();
            Map<Integer, List<ResourceLocation>> backlog = new HashMap<>();
            for (int i = 0; i < queues.size(); i++) {
                List<ResourceLocation> queue = queues.get(i);
                if (!queue.isEmpty()) bufferedItemIds.put(i, queue.getFirst());
                if (queue.size() > 1) backlog.put(i, List.copyOf(queue.subList(1, queue.size())));
            }
            persistedMergers.add(new Persisted.Merger(
                    pos, merger.getNextInputIndex(), merger.getInputFaceAssignments(), bufferedItemIds,
                    Optional.ofNullable(mergerOutputPos.get(pos)), backlog)
            );
        }

        List<Persisted.Generator> persistedGenerators = new ArrayList<>();
        for (Map.Entry<GlobalPos, Generator> entry : generators.entrySet()) {
            GlobalPos pos = entry.getKey();
            Generator generator = entry.getValue();
            persistedGenerators.add(new Persisted.Generator(
                    pos, generator.getGeneratorType(), generator.getPowerRate(),
                    Optional.ofNullable(generator.getHeldItemId()), generator.getHeldCount(),
                    generator.isBurning(), generator.getBurnEndTick(),
                    Optional.ofNullable(generator.getBurningItemId()), generator.getBurnDurationTicks()
            ));
        }

        List<Persisted.PowerProducer> persistedPowerProducers = new ArrayList<>();
        for (Map.Entry<GlobalPos, PowerProducer> entry : powerProducers.entrySet()) {
            PowerProducer powerProducer = entry.getValue();
            persistedPowerProducers.add(new Persisted.PowerProducer(
                    entry.getKey(), powerProducer.getRawSupplyRate(), powerProducer.isActive()
            ));
        }

        List<Persisted.PowerNode> persistedPowerNodes = new ArrayList<>();
        for (GlobalPos pos : powerGrid.getNodes()) {
            persistedPowerNodes.add(new Persisted.PowerNode(pos, powerGrid.getSupply(pos), powerGrid.getDemand(pos), powerGrid.getMaxConnections(pos)));
        }
        List<Persisted.PowerEdge> persistedPowerEdges = new ArrayList<>();
        for (PowerGrid.Edge edge : powerGrid.getEdges()) {
            persistedPowerEdges.add(new Persisted.PowerEdge(edge));
        }
        Persisted.PowerGridData persistedPowerGrid = new Persisted.PowerGridData(persistedPowerNodes, persistedPowerEdges);
        System.out.println("SAVING powerGrid: " + persistedPowerNodes.size() + " nodes, " + persistedPowerEdges.size() + " edges");

        return new Persisted.Snapshot(
                persistedProducers, persistedLanes, persistedConsumers, persistedMachines,
                persistedContainers, persistedSplitters, persistedMergers,
                persistedGenerators, persistedPowerProducers, persistedPowerGrid, adapters.save()
        );
    }

    private static FactoryNetwork fromSnapshot(Persisted.Snapshot snapshot) {
        FactoryNetwork network = new FactoryNetwork();
        System.out.println("LOADING powerGrid: " + snapshot.powerGrid().nodes().size() + " nodes, " + snapshot.powerGrid().edges().size() + " edges");

        // restore factory components
        for (Persisted.BeltLane laneData : snapshot.belts()) {
            BeltLane lane = new BeltLane(laneData.id(), laneData.blocks(), laneData.speed(), laneData.minGap());
            for (Persisted.BeltItem item : laneData.items()) lane.restoreItem(item.itemId(), item.position(), item.id());
            network.laneManager.restoreLane(lane);
            laneData.outputPos().ifPresent(outPos -> network.laneOutputPos.put(laneData.id(), outPos));
        }

        for (Persisted.Consumer consumerData : snapshot.consumers()) {
            Consumer consumer = Consumer.restore(
                    consumerData.capacity(), consumerData.processTime(), consumerData.bufferedItemIds(),
                    consumerData.processingItemId().orElse(null), consumerData.processStartTick(), consumerData.consumedCount()
            );
            consumer.setLab(consumerData.lab());
            network.consumers.put(consumerData.pos(), consumer);
        }

        for (Persisted.Producer producerData : snapshot.producers()) {
            Producer producer = Producer.restore(
                    producerData.itemType(), producerData.interval(), NO_OP_PORT, network.scheduler,
                    producerData.active(), producerData.bufferedCount(), producerData.nextProductionTick(),
                    producerData.powered(), producerData.pausedRemainingTicks()
            );
            producer.setKind(producerData.kind().orElse(null));
            producer.setRunMeter(new PollutionMeter(producerData.pos()));
            network.producers.put(producerData.pos(), producer);
            producerData.outputPos().ifPresent(outPos -> network.producerOutputPos.put(producerData.pos(), outPos));
        }

        for (Persisted.Machine machineData : snapshot.machines()) {
            MachineRecipe registered = ManifoldMachineRecipes.get(machineData.recipeId());
            var work = machineData.work();
            MachineRecipe recipe = work.map(w -> w.bill().withId(machineData.recipeId())).orElse(registered);
            if (recipe == null || recipe.inputCount() != machineData.inputCounts().length
                    || recipe.outputCount() != machineData.outputCounts().length) {
                network.unavailable.put(machineData.pos(), machineData);
                continue;
            }

            List<Port> outputPorts = new ArrayList<>();
            for (int i = 0; i < recipe.outputCount(); i++) outputPorts.add(NO_OP_PORT);

            Machine machine = Machine.restore(recipe, network.scheduler, outputPorts, machineData.bufferMultiplier(),
                    machineData.crafting(), machineData.stalled(), machineData.craftCompletionTick(),
                    machineData.inputCounts(), machineData.outputCounts(),
                    machineData.inputFaces(), machineData.outputFaces(),
                    machineData.powered(), machineData.pausedRemainingTicks());
            machine.setPace(machineData.pace());
            work.ifPresent(w -> machine.setMeasuredWindow(w.window()));
            if (!recipe.equals(registered))
                machine.waitForRecipe(work.map(Persisted.Work::remaining).orElse(-1L), false);
            machine.setRunMeter(new PollutionMeter(machineData.pos()));
            network.machines.put(machineData.pos(), machine);

            if (!machineData.outputPos().isEmpty()) {
                List<GlobalPos> slots = new ArrayList<>();
                while (slots.size() < recipe.outputCount()) slots.add(null);
                for (Map.Entry<Integer, GlobalPos> outEntry : machineData.outputPos().entrySet()) {
                    int slotIndex = outEntry.getKey();
                    if (slotIndex >= 0 && slotIndex < slots.size()) slots.set(slotIndex, outEntry.getValue());
                }
                network.machineOutputPos.put(machineData.pos(), slots);
            }
        }

        for (Persisted.Container containerData : snapshot.containers()) {
            List<Payload> slotPayloads = new ArrayList<>();
            for (Persisted.ContainerSlot slot : containerData.slots()) {
                slotPayloads.add(slot.itemId().isPresent() && slot.count() > 0
                        ? new Payload(slot.itemId().get(), slot.count())
                        : null);
            }
            Container container = Container.restore(containerData.slotCount(), slotPayloads);
            network.containers.put(containerData.pos(), container);
            containerData.outputPos().ifPresent(outPos -> network.containerOutputPos.put(containerData.pos(), outPos));
        }

        for (Persisted.Splitter splitterData : snapshot.splitters()) {
            Splitter splitter = Splitter.restore(splitterData.nextOutputIndex(), splitterData.outputFaces());
            network.splitters.put(splitterData.pos(), splitter);

            if (!splitterData.outputPos().isEmpty()) {
                List<GlobalPos> slots = new ArrayList<>();
                while (slots.size() < Splitter.MAX_OUTPUTS) slots.add(null);
                for (Map.Entry<Integer, GlobalPos> outEntry : splitterData.outputPos().entrySet()) {
                    int slotIndex = outEntry.getKey();
                    if (slotIndex >= 0 && slotIndex < slots.size()) slots.set(slotIndex, outEntry.getValue());
                }
                network.splitterOutputPos.put(splitterData.pos(), slots);
            }
        }

        for (Persisted.Merger mergerData : snapshot.mergers()) {
            List<List<ResourceLocation>> queues = new ArrayList<>(Merger.MAX_INPUTS);
            for (int i = 0; i < Merger.MAX_INPUTS; i++) {
                List<ResourceLocation> queue = new ArrayList<>();
                ResourceLocation front = mergerData.bufferedItemIds().get(i);
                if (front != null) queue.add(front);
                queue.addAll(mergerData.backlog().getOrDefault(i, List.of()));
                queues.add(queue);
            }
            Merger merger = Merger.restore(mergerData.nextInputIndex(), mergerData.inputFaces(), queues);
            network.mergers.put(mergerData.pos(), merger);
            mergerData.outputPos().ifPresent(outPos -> network.mergerOutputPos.put(mergerData.pos(), outPos));
        }

        for (Persisted.Generator generatorData : snapshot.generators()) {
            Generator generator = Generator.restore(
                    generatorData.generatorType(), generatorData.powerRate(), network.scheduler,
                    generatorData.heldItemId().orElse(null), generatorData.heldCount(),
                    generatorData.burning(), generatorData.burnEndTick(),
                    generatorData.burningItemId().orElse(null), generatorData.burnDurationTicks()
            );
            generator.setRunMeter(new PollutionMeter(generatorData.pos()));
            network.generators.put(generatorData.pos(), generator);
        }

        for (Persisted.PowerProducer powerProducerData : snapshot.powerProducers()) {
            PowerProducer powerProducer = PowerProducer.restore(powerProducerData.supplyRate(), powerProducerData.active());
            network.powerProducers.put(powerProducerData.pos(), powerProducer);
        }

        // relink outputs
        for (Map.Entry<UUID, GlobalPos> entry : network.laneOutputPos.entrySet()) {
            BeltLane lane = network.laneManager.getLane(entry.getKey());
            if (lane == null) continue;
            GlobalPos outPos = entry.getValue();
            Direction dir = FactoryUtils.getOutputDirection(lane.tailBlock().pos(), outPos.pos());
            Port port = network.getPortAt(outPos, dir);
            lane.setOutput(port != null ? port : NO_OP_PORT);
        }

        for (Map.Entry<GlobalPos, GlobalPos> entry : network.producerOutputPos.entrySet()) {
            GlobalPos outPos = entry.getValue();
            Direction dir = FactoryUtils.getOutputDirection(entry.getKey().pos(), outPos.pos());
            Port port = network.getPortAt(outPos, dir);
            if (port != null) network.producers.get(entry.getKey()).setOutput(port);
        }

        for (Map.Entry<GlobalPos, GlobalPos> entry : network.containerOutputPos.entrySet()) {
            GlobalPos outPos = entry.getValue();
            Direction dir = FactoryUtils.getOutputDirection(entry.getKey().pos(), outPos.pos());
            Port port = network.getPortAt(outPos, dir);
            if (port != null) network.containers.get(entry.getKey()).setOutput(port);
        }

        for (Map.Entry<GlobalPos, List<GlobalPos>> entry : network.machineOutputPos.entrySet()) {
            Machine machine = network.machines.get(entry.getKey());
            if (machine == null) continue;

            List<GlobalPos> slotOutputs = entry.getValue();
            for (int slotIndex = 0; slotIndex < slotOutputs.size(); slotIndex++) {
                GlobalPos outPos = slotOutputs.get(slotIndex);
                if (outPos == null) continue;
                Direction dir = FactoryUtils.getOutputDirection(entry.getKey().pos(), outPos.pos());
                Port port = network.getPortAt(outPos, dir);
                if (port != null) machine.setOutputPort(slotIndex, port);
            }
        }

        for (Map.Entry<GlobalPos, GlobalPos> entry : network.mergerOutputPos.entrySet()) {
            GlobalPos outPos = entry.getValue();
            Direction dir = FactoryUtils.getOutputDirection(entry.getKey().pos(), outPos.pos());
            Port port = network.getPortAt(outPos, dir);
            if (port != null) network.mergers.get(entry.getKey()).setOutput(port);
        }

        for (Map.Entry<GlobalPos, List<GlobalPos>> entry : network.splitterOutputPos.entrySet()) {
            Splitter splitter = network.splitters.get(entry.getKey());
            if (splitter == null) continue;

            List<GlobalPos> slotOutputs = entry.getValue();
            for (int slotIndex = 0; slotIndex < slotOutputs.size(); slotIndex++) {
                GlobalPos outPos = slotOutputs.get(slotIndex);
                if (outPos == null) continue;
                Direction dir = FactoryUtils.getOutputDirection(entry.getKey().pos(), outPos.pos());
                Port port = network.getPortAt(outPos, dir);
                if (port != null) splitter.setOutput(slotIndex, port);
            }
        }

        // restore power grid
        for (Persisted.PowerNode powerNodeData : snapshot.powerGrid().nodes()) {
            network.powerGrid.setMaxConnections(powerNodeData.pos(), powerNodeData.maxConnections());
            network.powerGrid.addNode(powerNodeData.pos());
            if (powerNodeData.supply() > 0) network.powerGrid.registerProducer(powerNodeData.pos(), powerNodeData.supply());
            if (powerNodeData.demand() > 0) network.powerGrid.registerConsumer(powerNodeData.pos(), powerNodeData.demand(), null);
        }
        for (Persisted.PowerEdge powerEdgeData : snapshot.powerGrid().edges()) {
            network.powerGrid.addEdge(powerEdgeData.edge().nodeA(), powerEdgeData.edge().nodeB());
        }

        // adapters (#1144): records, and the grid interfaces' FE stores back on the grid
        network.adapters.restore(snapshot.adapters());
        network.adapters.energyBuffers().forEach(network.powerGrid::registerStorage);

        network.powerGrid.setDirtyListener(network::setDirty);

        return network;
    }

    public int getBeltCount() {
        int count = 0;
        for (BeltLane lane : laneManager.getAllLanes().values()) count += lane.size();
        return count;
    }
    public int getLaneCount() { return laneManager.getLaneCount(); }
    public int getProducerCount() { return producers.size(); }
    public int getConsumerCount() { return consumers.size(); }
    public int getMachineCount() { return machines.size(); }
    public int getContainerCount() { return containers.size(); }
    public int getGeneratorCount() { return generators.size(); }
    public int getPowerProducerCount() { return powerProducers.size(); }

    // Counts factory components whose chunk is currently loaded
    // Intended for debug use only

    public int getLoadedBeltCount(MinecraftServer server) {
        int count = 0;
        for (BeltLane lane : laneManager.getAllLanes().values()) {
            if (isChunkLoaded(server, lane.headBlock())) count += lane.size();
        }
        return count;
    }
    public int getLoadedProducerCount(MinecraftServer server) { return countLoaded(server, producers.keySet()); }
    public int getLoadedConsumerCount(MinecraftServer server) { return countLoaded(server, consumers.keySet()); }
    public int getLoadedMachineCount(MinecraftServer server) { return countLoaded(server, machines.keySet()); }
    public int getLoadedContainerCount(MinecraftServer server) { return countLoaded(server, containers.keySet()); }
    public int getLoadedGeneratorCount(MinecraftServer server) { return countLoaded(server, generators.keySet()); }
    public int getLoadedPowerProducerCount(MinecraftServer server) { return countLoaded(server, powerProducers.keySet()); }

    private static int countLoaded(MinecraftServer server, Set<GlobalPos> positions) {
        int count = 0;
        for (GlobalPos pos : positions) {
            if (isChunkLoaded(server, pos)) count++;
        }
        return count;
    }

    private static boolean isChunkLoaded(MinecraftServer server, GlobalPos pos) {
        ServerLevel level = server.getLevel(pos.dimension());
        if (level == null) return false;
        ChunkPos chunkPos = new ChunkPos(pos.pos());
        return level.getChunkSource().hasChunk(chunkPos.x, chunkPos.z);
    }
}