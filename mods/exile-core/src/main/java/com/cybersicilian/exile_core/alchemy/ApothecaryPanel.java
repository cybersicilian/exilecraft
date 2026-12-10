package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.process.hub.HubBoard;
import com.cybersicilian.exile_core.process.hub.HubStores;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The apothecary's panel (#2675, docs/process-command-centers.md), opened from the plate on the Alchemy bench. The
 * plate shows the jobs, the cauldrons over a fire and the empty vessels on the shelves; the Jobs band lists every
 * cauldron of the room with its step (water, heat, brew, bellows, bottle, out); State says what the room waits for.
 * Run/Hold stops the courier and the fans' bellows. Server side; a cheap view made per read.
 */
final class ApothecaryPanel extends BlockEntityHost<AlchemyBenchBlockEntity> {
    static final String KEY = "exile_core.apothecary.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN);
    /** A small plate, halfway up the bench's first open side. */
    static final MachinePlates.Mount SIDE = MachinePlates.Mount.ofTexels(0.44f, 8, 0);

    ApothecaryPanel(AlchemyBenchBlockEntity be) { super(be); }

    private List<StageBoard.Entry<ApothecaryHub.Pot>> entries() {
        return be.getLevel() instanceof ServerLevel sl
                ? ApothecaryHub.entries(sl, be.getBlockPos(), data(), MachineSettings.running(this)) : List.of();
    }

    @Override
    public Component name() { return Component.translatable(KEY + "name"); }

    @Override
    public MachinePanel.Era era() { return MachinePanel.Era.HEARTH; }

    /** The first side with nothing solid against it, so a bench against a wall still shows its plate. */
    @Override
    protected Optional<BlockPlates.Placing> plateAt() {
        BlockPos at = be.getBlockPos();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = at.relative(d);
            if (be.getLevel() != null && !be.getLevel().getBlockState(n).isSolidRender(be.getLevel(), n)) {
                return Optional.of(new BlockPlates.Placing(BlockPos.ZERO, d, SIDE));
            }
        }
        return Optional.of(new BlockPlates.Placing(BlockPos.ZERO, Direction.NORTH, SIDE));
    }

    @Override
    public List<MachinePanel.Gauge> gauges() {
        if (!(be.getLevel() instanceof ServerLevel sl)) return List.of();
        ApothecaryHub.Room room = ApothecaryHub.room(sl, be.getBlockPos());
        int pots = room.pots().size();
        long hot = room.pots().stream().filter(p -> AlchemistCauldronBlock.heated(sl, p.getBlockPos())).count();
        int vessels = HubStores.count(room.shelves(), s -> s.is(Items.GLASS_BOTTLE) || s.is(AlchemyRegistry.FLASK_BODY.get()));
        return List.of(
                HubBoard.gauge(entries()),
                new MachinePanel.Gauge(Cue.Gauge.HEAT, Items.CAMPFIRE, hot / (float) Math.max(1, pots), hot + "/" + pots, "", KEY + "gauge.hot"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.GLASS_BOTTLE, vessels > 0 ? 1f : 0f, Integer.toString(vessels), "", KEY + "gauge.vessels"));
    }

    @Override
    public MachinePanel.State state() {
        if (!MachineSettings.running(this)) return MachineSettings.stopped(this);
        List<StageBoard.Entry<ApothecaryHub.Pot>> jobs = entries();
        StageBoard.Row<ApothecaryHub.Pot> stopped = HubBoard.firstStopped(jobs);
        if (stopped != null) return MachinePanel.State.of(MachinePanel.Kind.STARVED, HubBoard.why(stopped))
                .pointing(stopped.key().at(), ItemStack.EMPTY);
        if (jobs.isEmpty()) return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.empty"));
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.working", jobs.size()));
    }

    @Override
    public List<MachinePanel.Job> jobs() { return HubBoard.jobs(entries(), ApothecaryHub.lookups()); }

    @Override
    public List<MachineSettings.Def> settings() { return SETTINGS; }
}
