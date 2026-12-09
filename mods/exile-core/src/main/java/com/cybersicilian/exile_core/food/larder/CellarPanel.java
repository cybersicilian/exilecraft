package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.food.pickle.PickleRegistry;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.process.hub.HubBoard;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The cellar's panel (#2672, docs/process-command-centers.md), opened from the plate on the larder's right post. The
 * plate shows the jobs running and ready, the hooks filled and the crocks at work; the Jobs band lists every vessel
 * with what is in it and the days left, ready ones lit; State says what the cellar waits for. Settings: Run/Hold, and
 * what the courier does ({@link Cellar.Mode}). Server side; a cheap view made per read.
 */
final class CellarPanel extends BlockEntityHost<LarderBlockEntity> {
    static final String KEY = "exile_core.cellar.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, Cellar.SETTING);
    /** The plate on the right post's outer face: 7 texels wide, its middle halfway up. */
    static final MachinePlates.Mount POST = MachinePlates.Mount.ofTexels(0.44f, 8, 0);

    CellarPanel(LarderBlockEntity be) { super(be); }

    Cellar.Mode mode() { return Cellar.mode(MachineSettings.get(this, Cellar.SETTING)); }

    private List<StageBoard.Entry<Cellar.Vessel>> entries() {
        return be.getLevel() instanceof ServerLevel sl ? Cellar.entries(sl, be, data(), mode()) : List.of();
    }

    @Override
    public Component name() { return Component.translatable(KEY + "name"); }

    @Override
    public MachinePanel.Era era() { return MachinePanel.Era.HEARTH; }

    @Override
    protected Optional<BlockPlates.Placing> plateAt() { return Optional.of(BlockPlates.Placing.onSide(be.getBlockState(), Direction.EAST, POST)); }

    @Override
    public List<MachinePanel.Gauge> gauges() {
        List<StageBoard.Entry<Cellar.Vessel>> jobs = entries();
        int hooks = be.rack().size(), hung = be.rack().marks(false).size();
        long crocks = be.getLevel() instanceof ServerLevel sl
                ? Cellar.vessels(sl, be.getBlockPos()).crocks().stream().filter(c -> !c.food().isEmpty()).count() : 0;
        return List.of(
                HubBoard.gauge(jobs),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.CHAIN, hung / (float) Math.max(1, hooks), hung + "/" + hooks, "", KEY + "gauge.hooks"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, PickleRegistry.PICKLING_CROCK.get().asItem(), crocks > 0 ? 1f : 0f,
                        Long.toString(crocks), "", KEY + "gauge.crocks"));
    }

    @Override
    public MachinePanel.State state() {
        if (!MachineSettings.running(this)) return MachineSettings.stopped(this);
        List<StageBoard.Entry<Cellar.Vessel>> jobs = entries();
        StageBoard.Row<Cellar.Vessel> stopped = HubBoard.firstStopped(jobs);
        if (stopped != null) return MachinePanel.State.of(MachinePanel.Kind.STARVED, HubBoard.why(stopped))
                .pointing(stopped.key().at(), ItemStack.EMPTY);
        if (jobs.isEmpty()) return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.empty"));
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.working", jobs.size()));
    }

    @Override
    public List<MachinePanel.Job> jobs() {
        return be.getLevel() instanceof ServerLevel sl ? HubBoard.jobs(entries(), Cellar.lookups(sl)) : List.of();
    }

    @Override
    public List<MachineSettings.Def> settings() { return SETTINGS; }
}
