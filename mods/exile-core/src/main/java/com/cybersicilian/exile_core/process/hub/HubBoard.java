package com.cybersicilian.exile_core.process.hub;

import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A process hub's stage board drawn for the machine panel (docs/process-command-centers.md, #2669): the pure
 * {@link StageBoard} rows turned into the panel's Jobs band, and its tally into the plate's jobs gauge. Any hub uses it
 * with three lookups: what a job makes, where it stands now (a click on the row ghosts that station), and the icon of
 * each stage. Server side; the panel kit sends what this builds.
 */
public final class HubBoard {
    public static final String KEY = "exile_core.hub.";

    private HubBoard() {}

    /** How a hub reads its own jobs: what each makes, where it is, and each stage's icon. */
    public record Lookups<K>(Function<K, ItemStack> product, Function<K, BlockPos> at,
                             BiFunction<K, StageBoard.Chip, ItemStack> icon) {}

    /** The Jobs band: a row per job, stopped first. */
    public static <K> List<MachinePanel.Job> jobs(List<StageBoard.Entry<K>> entries, Lookups<K> look) {
        List<MachinePanel.Job> out = new ArrayList<>();
        for (StageBoard.Row<K> row : StageBoard.board(entries, false)) {
            List<MachinePanel.Chip> chips = new ArrayList<>(row.chips().size());
            for (StageBoard.Chip c : row.chips()) {
                String figure = c.status() == ProcessJob.Status.DONE || c.kind() == ProcessJob.Kind.COLLECT ? "" : figure(c.ticksLeft());
                Component why = c.why() == null ? Component.empty() : Component.translatable(KEY + "why." + c.why());
                chips.add(new MachinePanel.Chip(look.icon().apply(row.key(), c), c.kind(), c.status(), figure, why));
            }
            out.add(new MachinePanel.Job(look.product().apply(row.key()), List.copyOf(chips), look.at().apply(row.key())));
        }
        return List.copyOf(out);
    }

    /** A day of game time, in ticks. */
    public static final int DAY_TICKS = 24000;

    /**
     * Time left as a chip writes it: minutes and seconds ("2:05"), or whole days rounded up ("3d") for a stage of a
     * day or more, such as a cellar's cure or pickle (#2672).
     */
    public static String figure(int ticks) {
        return ticks >= DAY_TICKS ? (ticks + DAY_TICKS - 1) / DAY_TICKS + "d" : Tell.Figure.time(ticks);
    }

    /**
     * The plate's jobs gauge: running of all, with stopped ones marked ("2/3 !1"); the dial is the share running. A
     * hub with no jobs shows a dash.
     */
    public static <K> MachinePanel.Gauge gauge(List<StageBoard.Entry<K>> entries) {
        StageBoard.Tally t = StageBoard.tally(StageBoard.board(entries, false));
        if (t.total() == 0) return new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, 0f, "-", "", KEY + "gauge.jobs");
        String figure = t.running() + "/" + t.total() + (t.stopped() > 0 ? " !" + t.stopped() : "");
        return new MachinePanel.Gauge(Cue.Gauge.PROGRESS, Items.CLOCK, t.running() / (float) t.total(), figure, "", KEY + "gauge.jobs");
    }

    /** The first stopped job's row, for a hub's State band: where it is and why; null when none is stopped. */
    public static <K> StageBoard.Row<K> firstStopped(List<StageBoard.Entry<K>> entries) {
        List<StageBoard.Row<K>> stopped = StageBoard.board(entries, true);
        return stopped.isEmpty() ? null : stopped.get(0);
    }

    /** A stopped row's reason as the State band says it. */
    public static Component why(StageBoard.Row<?> row) {
        for (StageBoard.Chip c : row.chips()) if (c.why() != null) return Component.translatable(KEY + "why." + c.why());
        return Component.empty();
    }
}
