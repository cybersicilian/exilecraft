package com.cybersicilian.exile_core.multiblock.factory;

import com.cybersicilian.exile.rules.multiblock.MultiblockMatch;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.factory.FactoryPlots.Plot;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Link;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Port;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.pollution.PollutionService;
import com.cybersicilian.exile_core.storage.BoxItemHandler;
import com.cybersicilian.exile_core.storage.RemoteStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A factory building's brain (after Factorissimo; design: docs/factory-buildings.md). While its structure stands it
 * owns one plot in the factory dimension ({@link FactoryPlots}): a room bigger than the building, built the first
 * time it forms ({@link FactoryInterior}). It opens the doorway ({@link FactoryDoorway}), pairs the shell's ports with
 * the room's ({@link FactoryPorts}), keeps the room loaded while it is ({@link FactoryChunks}), vents the room's air
 * pollution out of its own chunk (a factory hides nothing), and presents everything stored in the room as stored
 * here ({@link RemoteStore}): crafting from nearby, towns, an AE2 storage bus or a Create funnel on the controller
 * all reach it. The plot's number travels on the controller's item, so a factory can be taken down and rebuilt
 * elsewhere with its room as it was. A factory cannot stand inside its own room, however deep.
 */
public final class FactoryControllerBlockEntity extends MultiblockControllerBlockEntity implements KeepsState, RemoteStore {
    public static final ResourceLocation DEFINITION = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "factory_hall");
    /** How often the room's air is vented out, in ticks. */
    static final int VENT_TICKS = 200;

    private int plot = -1;
    private final List<UUID> portals = new ArrayList<>();
    /** The rotation the doorway was opened for (-1: none open). */
    private int doorRotation = -1;
    private boolean held;
    @Nullable private BoxItemHandler store;
    @Nullable private IItemHandler liveStore;

    public FactoryControllerBlockEntity(BlockPos pos, BlockState state) {
        super(FactoryRegistry.CONTROLLER_BE.get(), pos, state, DEFINITION);
    }

    /** The plot number this controller owns, or -1 before it first formed. */
    public int plotNumber() { return plot; }

    @Override
    protected void onFormed(MultiblockMatch match) { connect(); }

    @Override
    protected void onUpdated(MultiblockMatch match) { connect(); }

    /** The doorway's portals and where they were opened stay with this placement: a carried controller opens afresh. */
    @Override
    public java.util.Set<String> spilledKeys() { return java.util.Set.of("portals", "door_rotation"); }

    @Override
    protected void onUnformed() { disconnect(true); }

    @Override
    public void onChunkUnloaded() {
        // The building is going to sleep: the room sleeps with it. The doorway (portal entities) stays as it is.
        disconnect(false);
        super.onChunkUnloaded();
    }

    @Override
    public void serverTick() {
        super.serverTick();
        if (held && level != null && level.getGameTime() % upgrades().ticks(VENT_TICKS) == 0) vent();
    }

    @Nullable
    @Override
    public IItemHandler remoteStore() { return isFormed() ? liveStore : null; }

    @Override public IItemHandler siteInventory() { return remoteStore(); }

    // --- connecting --------------------------------------------------------------------------------------------

    private void connect() {
        if (!(level instanceof ServerLevel outside)) return;
        ServerLevel factory = outside.getServer().getLevel(FactoryRegistry.FACTORY_DIM);
        Optional<MultiblockDefinition> def = definition();
        if (factory == null || def.isEmpty()) {
            ExileCore.LOGGER.error("Factory at {}: no factory dimension or definition {}", worldPosition, DEFINITION);
            return;
        }
        FactoryConfig cfg = FactoryConfig.of(def.get());
        FactoryPlots plots = FactoryPlots.get(outside.getServer());
        Plot p = plot < 0 ? null : plots.plot(plot).orElse(null);
        if (p == null) {
            p = plots.allocate(cfg.interior());
            plot = p.number;
            setChanged();
        }
        if (insideItself(outside, plots)) {
            ExileCore.LOGGER.info("Factory {} at {} stands inside its own room; it stays shut", plot, worldPosition);
            return;
        }
        List<BlockPos> door = cells(cfg.doorKey());
        Direction front = facing();
        plots.anchor(p, outside.dimension(), worldPosition, door.isEmpty() ? null : FactoryDoorway.exit(door, front));
        if (!held) {
            FactoryChunks.hold(factory, p, true);
            held = true;
        }
        FactoryInterior.buildIfNeeded(factory, plots, p);
        FactoryPorts.pair(outside, worldPosition, def.get().pattern(), match().rotation(), factory, plots, p);
        // Reopen only when the doorway is shut or the building now faces another way: the portals are entities saved
        // with the world, so a building that merely reloaded keeps its own.
        if (portals.isEmpty() || doorRotation != match().rotation()) {
            FactoryDoorway.close(outside, portals);
            portals.clear();
            portals.addAll(FactoryDoorway.open(outside, door, front, factory, p));
            doorRotation = portals.isEmpty() ? -1 : match().rotation();
        }
        plots.setOpen(p, true);
        var inventory = new BoxItemHandler(factory, p.interiorMin(), p.interiorMax(), ExileServices.stockpiles());
        store = inventory;
        liveStore = new LivePorts.Items(new LivePorts.Bound<>(inventory, () ->
                !isRemoved() && isFormed() && held && store == inventory && outside.isLoaded(worldPosition)));
        outside.invalidateCapabilities(worldPosition);
        setChanged();
    }

    private void disconnect(boolean broke) {
        if (!(level instanceof ServerLevel outside)) return;
        ServerLevel factory = outside.getServer().getLevel(FactoryRegistry.FACTORY_DIM);
        Plot p = plot < 0 ? null : FactoryPlots.get(outside.getServer()).plot(plot).orElse(null);
        if (broke) {
            FactoryDoorway.close(outside, portals);
            portals.clear();
            doorRotation = -1;
            // Only the controller the room is anchored to shuts it: one that stayed shut inside its own room (#714)
            // shares the plot number but must not close the doorway or cut the ports of the building that owns it.
            if (p != null && anchoredHere(outside, p)) {
                FactoryPlots.get(outside.getServer()).setOpen(p, false);
                if (factory != null) FactoryPorts.unpair(factory, p);
            }
            setChanged();
        }
        if (held && factory != null && p != null) FactoryChunks.hold(factory, p, false);
        held = false;
        store = null;
        liveStore = null;
        outside.invalidateCapabilities(worldPosition);
    }

    /** Whether the plot's room is anchored to this controller (a plot never anchored counts as this one's). */
    private boolean anchoredHere(ServerLevel outside, Plot p) {
        return p.anchor() == null || (worldPosition.equals(p.anchor()) && outside.dimension().equals(p.anchorDim()));
    }

    /** Whether this controller stands in its own room, or in a room inside it, however many factories deep. */
    private boolean insideItself(ServerLevel outside, FactoryPlots plots) {
        if (!outside.dimension().equals(FactoryRegistry.FACTORY_DIM)) return false;
        BlockPos at = worldPosition;
        for (int depth = 0; depth < 16; depth++) {
            Optional<Plot> room = plots.plotAt(at);
            if (room.isEmpty()) return false;
            if (room.get().number == plot) return true;
            if (room.get().anchor() == null || !FactoryRegistry.FACTORY_DIM.equals(room.get().anchorDim())) return false;
            at = room.get().anchor();
        }
        return true;
    }

    /** Moves the room's air pollution out into the building's own chunk, its makeup with it (#2640). */
    private void vent() {
        if (!(level instanceof ServerLevel outside) || plot < 0) return;
        ServerLevel factory = outside.getServer().getLevel(FactoryRegistry.FACTORY_DIM);
        Plot p = FactoryPlots.get(outside.getServer()).plot(plot).orElse(null);
        if (factory == null || p == null) return;
        PollutionService air = PollutionService.INSTANCE;
        BlockPos min = p.interiorMin(), max = p.interiorMax();
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++) {
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) {
                BlockPos c = new ChunkPos(cx, cz).getMiddleBlockPosition(min.getY());
                air.move(factory, c, outside, worldPosition, air.airAt(factory, c));
            }
        }
    }

    // --- saving ------------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("plot", plot);
        ListTag ids = new ListTag();
        for (UUID id : portals) ids.add(NbtUtils.createUUID(id));
        tag.put("portals", ids);
        tag.putInt("door_rotation", doorRotation);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        plot = tag.contains("plot") ? tag.getInt("plot") : -1;
        portals.clear();
        for (Tag t : tag.getList("portals", Tag.TAG_INT_ARRAY)) portals.add(NbtUtils.loadUUID(t));
        doorRotation = tag.contains("door_rotation") ? tag.getInt("door_rotation") : -1;
    }

    @Override protected java.util.Set<String> buildingUpgradeKinds() {
        return java.util.Set.of("speed", "extender");
    }

    @Override protected MachineHost panel() { return new FactoryPanel(); }

    private final class FactoryPanel extends BuildingPanel {
        private final List<Port> links = new ArrayList<>();
        private int installed, online;
        private BlockPos missing;

        FactoryPanel() {
            if (remoteStore() != null) links.add(new Port(Link.STORAGE, worldPosition, "controller", MachinePanel.Access.DIRECT, null));
            var pattern = definition().orElseThrow().pattern();
            for (var key : pattern.addonSlots()) for (var pos : cells(key)) {
                if (!level().isLoaded(pos) || !(level().getBlockEntity(pos) instanceof FactoryPortBlockEntity port)) continue;
                installed++;
                boolean paired = port.paired();
                if (paired) online++;
                else if (missing == null) missing = pos;
                Link role = switch (port.role()) {
                    case ITEM_IN -> Link.ITEM_IN;
                    case ITEM_OUT -> Link.ITEM_OUT;
                    case FLUID_IN -> Link.FLUID_IN;
                    case FLUID_OUT -> Link.FLUID_OUT;
                    case POWER -> Link.POWER;
                };
                links.add(new Port(role, pos, "port",
                        paired ? MachinePanel.Access.PAIRED : MachinePanel.Access.UNPAIRED, null));
            }
        }

        @Override public List<Port> ports() { return List.copyOf(links); }

        @Override public List<MachinePanel.Gauge> gauges() {
            return List.of(PanelReadings.count(FactoryRegistry.PORT.get().asItem(), online, installed, "paired"),
                    PanelReadings.gauge(Cue.Gauge.FILL, Items.MAP, Math.max(0, plot), Math.max(1, plot), "", "plot"));
        }

        @Override public MachinePanel.State state() {
            if (remoteStore() == null) return PanelReadings.state(MachinePanel.Kind.BLOCKED, "shut");
            if (missing != null) return PanelReadings.state(MachinePanel.Kind.BLOCKED, "unpaired")
                    .pointing(missing, ItemStack.EMPTY);
            if (online == 0) return PanelReadings.state(MachinePanel.Kind.IDLE, "ports");
            return PanelReadings.state(MachinePanel.Kind.WORKING, "linked", online);
        }
    }
}
