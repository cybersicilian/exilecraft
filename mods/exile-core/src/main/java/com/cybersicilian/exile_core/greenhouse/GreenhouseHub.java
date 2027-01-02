package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * A process hub run from the formed greenhouse's plate (docs/process-command-centers.md, #2678). Exile Core owns the
 * house and its climate; the jobs its beds run belong to the mod that knows them: Exile Genomics installs the breeding
 * hub (crosses planted, grown, read and replanted). Without it the greenhouse has no jobs, as before. The greenhouse's
 * behaviour calls it every tick while the house runs, and asks it for the Recipe and Jobs bands, a gauge and a stop.
 */
public interface GreenhouseHub {
    GreenhouseHub NONE = new GreenhouseHub() {};

    /** One tick of the hub while the house runs (not while held). */
    default void tick(FormedMachine house, ServerLevel level) {}

    /** Direct work at a formed house, before the stove handles fuel. */
    default boolean use(FormedMachine house, ServerPlayer player, net.minecraft.world.InteractionHand hand) { return false; }

    /** Return any work in progress before the controller is removed. */
    default void unforming(FormedMachine house, ServerLevel level) {}

    /** The Recipe band: what can be picked now. */
    default MachinePanel.Recipe recipe(FormedMachine house) { return MachinePanel.Recipe.NONE; }

    /** The Jobs band. */
    default List<MachinePanel.Job> jobs(FormedMachine house) { return List.of(); }

    /** Gauges added after the climate's (the jobs gauge), none while it has no jobs. */
    default List<MachinePanel.Gauge> gauges(FormedMachine house) { return List.of(); }

    /** The first stopped job as the State band says it, or null. */
    @Nullable
    default MachinePanel.State stopped(FormedMachine house) { return null; }

    /** A panel act it handles (a pick from the Recipe band); true when it changed something. */
    default boolean act(FormedMachine house, ServerPlayer player, String action, String arg, int value) { return false; }

    /** The hub installed now; {@link #NONE} until a mod installs one. */
    static GreenhouseHub get() { return Installed.hub; }

    /** Installs the greenhouse's hub (Exile Genomics, at construction); null takes it away. */
    static void install(@Nullable GreenhouseHub hub) { Installed.hub = hub == null ? NONE : hub; }

    /** The house's inner cells in the world: the bed floor and the air over it. */
    static List<BlockPos> interior(FormedMachine house) {
        List<BlockPos> out = new ArrayList<>();
        for (MultiblockPattern.Cell c : house.layout().interior()) out.add(house.controllerPos().offset(c.dx(), c.dy(), c.dz()));
        return out;
    }

    /** Holds the installed hub. */
    final class Installed {
        private static volatile GreenhouseHub hub = NONE;

        private Installed() {}
    }
}
