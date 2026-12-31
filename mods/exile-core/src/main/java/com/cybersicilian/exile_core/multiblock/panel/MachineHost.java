package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Anything the one machine panel kit can show (#2556, docs/multiblock-look-and-panels.md § Part 2): a formed machine
 * ({@link FormedHost}, filled from its {@link MachinePanelSource}), a single ladder station, a workshop room's hub, and
 * another mod's machine through an adapter (IE's kept machines, #2588). {@link MachinePanels} reads only this, so a host
 * fills every band without the kit knowing what it is. Server side; every method but {@link #act} only reads.
 *
 * <p>A host is found again by its cell every time the panel refreshes ({@link MachinePanels#host}): a block entity that
 * is its own host's maker implements {@link Hosted}; a block entity of another mod is reached by a {@link Resolver}
 * registered with {@link MachinePanels#addHost}. Hosts are cheap views, made per read, never kept.
 */
public interface MachineHost extends PanelHost {
    /** The panel's title. */
    Component name();

    /** Its era, for the plate's material and the panel's trim. */
    MachinePanel.Era era();

    /** The readings in the State band (and on a plate). At most three fit a plate. */
    List<MachinePanel.Gauge> gauges();

    /** What it is doing now and why, with where the why-mark's ghost goes. */
    MachinePanel.State state();

    /** Inputs, progress and outputs. */
    default MachinePanel.Flow flow() { return MachinePanel.Flow.NONE; }

    /** What it makes now and after. */
    default MachinePanel.Recipe recipe() { return MachinePanel.Recipe.NONE; }

    /** Typed readings outside the standard bands. Keys also select custom instruments in resource packs. */
    default List<PanelSignals.Point> instruments() { return List.of(); }

    /**
     * The jobs it runs as a process hub (#2669, docs/process-command-centers.md), for the Jobs band: rows of stage
     * chips, stopped first ({@link com.cybersicilian.exile_core.process.hub.HubBoard#jobs}). None by default.
     */
    default List<MachinePanel.Job> jobs() { return List.of(); }

    /** Connections in the same order as their markers. The server resolves them again for every click. */
    default List<MachinePanel.Port> ports() { return List.of(); }

    /** The settings it has, in the order shown, kept in {@link #data()} by {@link MachineSettings}. */
    default List<MachineSettings.Def> settings() { return List.of(); }

    /** The upgrade slots it reads and the act that grades them; no slots (the default) leaves the band empty. */
    default MultiblockDefinition.UpgradeSpec upgradeSpec() { return NO_UPGRADES; }

    /** Allowed external upgrade kinds. Empty keeps the ordinary unrestricted search.
     * Hosts with no consumers return NO_UPGRADES from upgradeSpec. */
    default java.util.Set<String> upgradeKinds() { return java.util.Set.of(); }

    /** Every cell its upgrades stand against: its own cell by default. */
    default List<BlockPos> footprint() { return List.of(controllerPos()); }

    /** The {@link com.cybersicilian.exile_core.work.Workable} cell a crew works; empty when no hands work it. */
    default Optional<BlockPos> workCell() { return Optional.empty(); }

    /**
     * An act from the panel the kit doesn't handle itself (the Flow and Recipe bands' {@code MachinePanels.TAKE}...
     * {@code RAISE}): true when it changed something; the panel is sent again either way.
     */
    default boolean act(ServerPlayer player, String action, String arg, int value) { return false; }

    /** Reads its plate in the world again, when it has one (a formed machine's control part). */
    default void refreshPlate() {}

    /** No upgrade slots. */
    MultiblockDefinition.UpgradeSpec NO_UPGRADES = new MultiblockDefinition.UpgradeSpec(0, 1);

    /** An inspection face with its own authority elsewhere. Viewing must never change ownership. */
    interface Monitor extends MachineHost {}

    /** A block entity that makes its own host (a station, a room's hub); empty when it has no panel now. */
    interface Hosted {
        Optional<MachineHost> machineHost();
    }

    /** Finds the host at a cell for block entities that can't implement {@link Hosted} (another mod's machines). */
    @FunctionalInterface
    interface Resolver {
        Optional<MachineHost> at(ServerLevel level, BlockPos pos);
    }

    /** Only contents the viewer may inspect. Missing channels are unknown, never an empty guess. */
    default List<PanelResource> panelContents() { return List.of(); }
}
