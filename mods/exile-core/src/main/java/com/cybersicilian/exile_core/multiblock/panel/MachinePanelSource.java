package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/**
 * What a machine tells its panel and its plate (#2552, docs/multiblock-look-and-panels.md § Part 2). A formed machine's
 * {@link com.cybersicilian.exile_core.multiblock.form.FormedBehaviour} implements it, and the one panel kit fills every
 * band from it and from the definition: the Upgrades band reads the definition's {@code "upgrades"} block and the
 * machine's footprint, the Record band {@link MachineRecord}, the Settings band {@link MachineSettings}. Server side
 * only; every method but {@link #act} only reads.
 *
 * <p>A machine without a source still has a panel when its definition names a control part: its upgrades and an idle
 * state, nothing else. The panel kit reads it through {@link FormedHost}; a host that is not a formed machine (a station,
 * a room's hub, another mod's machine) implements {@link MachineHost} itself (#2556).
 */
public interface MachinePanelSource {
    /** The readings on the plate and in the State band (a forge's heat and drive speed). At most three fit the plate. */
    List<MachinePanel.Gauge> gauges(FormedMachine machine);

    /** What it is doing now and why, with where the why-mark's ghost goes. */
    MachinePanel.State state(FormedMachine machine);

    /** Inputs, progress and outputs. */
    default MachinePanel.Flow flow(FormedMachine machine) { return MachinePanel.Flow.NONE; }

    /** What it makes now and after. */
    default MachinePanel.Recipe recipe(FormedMachine machine) { return MachinePanel.Recipe.NONE; }

    /** Optional measurements beyond stock, work, ports and ordinary gauges. Only expose server-owned facts. */
    default List<PanelSignals.Point> instruments(FormedMachine machine) { return List.of(); }

    /**
     * The jobs it runs as a process hub (#2669, docs/process-command-centers.md), for the Jobs band; a formed hub (the
     * kiln yard, #2673) builds them with {@link com.cybersicilian.exile_core.process.hub.HubBoard#jobs}. None by default.
     */
    default List<MachinePanel.Job> jobs(FormedMachine machine) { return List.of(); }

    /** The settings it has, in the order shown; it reads them with {@link MachineSettings#get} where they matter. */
    default List<MachineSettings.Def> settings() { return List.of(); }

    /**
     * The cell a crew works (#2583): a {@link com.cybersicilian.exile_core.work.Workable} station whose verbs a hand
     * works from its Work Crates, as at any station. By default the first kept cell with a station on it (a kiln's
     * hatch, a bloomery's hearth); empty for a machine no hands work, whose Crew band then stays empty.
     */
    default Optional<BlockPos> workCell(FormedMachine machine) { return MachinePanels.keptStation(machine); }

    /**
     * An act from the panel the kit doesn't handle itself (taking a stack, locking a recipe; crew acts are the kit's):
     * {@code action} names it, {@code arg} and {@code value} carry what the client sent. True when it changed
     * something; the panel is sent again either way.
     */
    default boolean act(FormedMachine machine, ServerPlayer player, String action, String arg, int value) { return false; }

    /** Only contents the viewer may inspect. Missing channels are unknown, never an empty guess. */
    default List<PanelResource> panelContents(FormedMachine machine) { return List.of(); }
}
