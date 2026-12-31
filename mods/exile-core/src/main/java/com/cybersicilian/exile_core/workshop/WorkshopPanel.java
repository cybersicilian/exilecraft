package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile_core.process.hub.HubBoard;

import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A workshop room's panel (#2589, docs/multiblock-look-and-panels.md § Part 2), the lab's first: the Chemist's bench is
 * its hub, and a plate on a free side of it shows the gauges in the world and opens the panel. State is the batch at
 * work and where, a product waiting at an appliance (ghosted there), what the room lacks, or the recipe ready; the
 * gauges are that batch's progress, the appliances busy of those in the room, and the products waiting. Flow lists the
 * waiting products, which a click takes; Recipe the last recipe and what the room makes, a click starting one batch as
 * the rack's card does; Settings Run/Hold, which stops a townsperson starting batches (work under way still finishes);
 * Upgrades the table's own slots, as {@link WorkshopTableBlockEntity#start} reads them; Crew the table; Record the
 * batches finished ({@link Batch#finish}). The rack and the hand verbs stay on the bench and the appliances.
 *
 * <p>The lab is the first process hub (#2669, docs/process-command-centers.md): the Jobs band lists every batch in the
 * room as a row of stages (carried, worked, waiting to be taken), stopped ones first with why; a click on a row ghosts
 * its appliance. The plate's first gauge is the jobs running of all, with the stopped ones marked.
 */
final class WorkshopPanel extends BlockEntityHost<WorkshopTableBlockEntity> {
    static final String KEY = "exile_core.workshop.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN);
    static final MultiblockDefinition.UpgradeSpec UPGRADES = new MultiblockDefinition.UpgradeSpec(MachineUpgrades.DEFAULT_SLOTS, 1);
    /** A plate on the bench's apron, a little smaller than a machine's. */
    static final MachinePlates.Mount APRON = new MachinePlates.Mount(0.6f, 0f, 0f);
    /** The most recipes the Recipe band lists after the last one made. */
    static final int LISTED = 7;
    @Nullable private Workshop.Layout room;

    WorkshopPanel(WorkshopTableBlockEntity be) { super(be); }

    private Workshop.Layout room() {
        if (room == null) room = be.scan();
        return room;
    }

    private List<ApplianceBlockEntity> appliances() { return be.appliances(room(), null); }

    /**
     * Every batch in the room as a job, keyed by where it is: the table's own, each appliance's, and each appliance's
     * finished products as a job at its collect stage. Read once per panel build.
     */
    private List<StageBoard.Entry<BlockPos>> entries() {
        List<StageBoard.Entry<BlockPos>> out = new ArrayList<>();
        if (be.held() != null) out.add(new StageBoard.Entry<>(be.getBlockPos(), be.held().job()));
        for (ApplianceBlockEntity a : appliances()) {
            if (a.batch() != null) out.add(new StageBoard.Entry<>(a.getBlockPos(), a.batch().job()));
            else if (!a.shownDone().isEmpty()) out.add(new StageBoard.Entry<>(a.getBlockPos(), READY));
        }
        return out;
    }

    /** Finished products waiting at an appliance: carried, worked, waiting to be taken. */
    private static final ProcessJob READY = ProcessJob.restore(
            List.of(ProcessJob.Stage.carry(0), ProcessJob.Stage.work("work", 1), ProcessJob.Stage.collect()), 2, 0, null);

    private final HubBoard.Lookups<BlockPos> lookups = new HubBoard.Lookups<>(this::product, at -> at, this::chipIcon);

    /** What the job at {@code at} makes: the waiting product, else the batch's result. */
    private ItemStack product(BlockPos at) {
        if (be.getLevel().getBlockEntity(at) instanceof ApplianceBlockEntity a) {
            if (!a.shownDone().isEmpty()) return a.shownDone().get(0).copy();
            if (a.batch() != null && a.batch().recipe() != null) return a.batch().recipe().result();
        }
        return be.held() != null && be.held().recipe() != null ? be.held().recipe().result() : ItemStack.EMPTY;
    }

    /** A carry shows what is carried, the work the appliance doing it, the collect what it made. */
    private ItemStack chipIcon(BlockPos at, StageBoard.Chip chip) {
        return switch (chip.kind()) {
            case CARRY -> be.getLevel().getBlockEntity(at) instanceof ApplianceBlockEntity a && !a.shownWorking().isEmpty()
                    ? a.shownWorking().copy() : product(at);
            case WORK -> new ItemStack(be.getLevel().getBlockState(at).getBlock().asItem());
            case COLLECT -> product(at);
        };
    }

    @Override
    public List<MachinePanel.Job> jobs() { return HubBoard.jobs(entries(), lookups); }

    /** The batch at work: the table's own, else the first appliance's. */
    private Optional<Batch> working() {
        if (be.held() != null) return Optional.of(be.held());
        return appliances().stream().filter(ApplianceBlockEntity::working).map(ApplianceBlockEntity::batch).findFirst();
    }

    /** The appliances holding finished products, in the room's order. */
    private List<ApplianceBlockEntity> waiting() { return appliances().stream().filter(a -> !a.shownDone().isEmpty()).toList(); }

    @Override
    public Component name() { return be.getBlockState().getBlock().getName(); }

    @Override
    public MachinePanel.Era era() { return MachinePanel.Era.HEARTH; }

    /** The first side of the bench with nothing standing against it, so no appliance hides the plate. */
    @Override
    protected Optional<BlockPlates.Placing> plateAt() {
        BlockPos at = be.getBlockPos();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockState next = be.getLevel().getBlockState(at.relative(d));
            if (next.isAir() || next.canBeReplaced()) return Optional.of(new BlockPlates.Placing(BlockPos.ZERO, d, APRON));
        }
        return Optional.of(new BlockPlates.Placing(BlockPos.ZERO, Direction.NORTH, APRON));
    }

    @Override
    public List<MachinePanel.Gauge> gauges() {
        List<ApplianceBlockEntity> all = appliances();
        long busy = all.stream().filter(ApplianceBlockEntity::busy).count();
        int done = waiting().stream().mapToInt(a -> a.shownDone().stream().mapToInt(ItemStack::getCount).sum()).sum();
        ItemStack first = waiting().stream().findFirst().map(a -> a.shownDone().get(0)).orElse(ItemStack.EMPTY);
        return List.of(
                HubBoard.gauge(entries()),   // jobs running of all, stopped marked (#2669)
                new MachinePanel.Gauge(Cue.Gauge.FILL, be.getBlockState().getBlock().asItem(), all.isEmpty() ? 0f : busy / (float) all.size(),
                        busy + "/" + all.size(), "", KEY + "gauge.appliances"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, first.isEmpty() ? Items.GLASS_BOTTLE : first.getItem(), Math.min(1f, done / 16f),
                        String.valueOf(done), "", KEY + "gauge.waiting"));
    }

    @Override
    public MachinePanel.State state() {
        StageBoard.Row<BlockPos> stopped = HubBoard.firstStopped(entries());
        if (stopped != null) return MachinePanel.State.of(MachinePanel.Kind.STARVED, HubBoard.why(stopped))
                .pointing(stopped.key(), ItemStack.EMPTY);   // a job waiting for power (#2669)
        List<ApplianceBlockEntity> waiting = waiting();
        if (!waiting.isEmpty()) {
            ItemStack s = waiting.get(0).shownDone().get(0);
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "why.waiting", s.getHoverName()))
                    .pointing(waiting.get(0).getBlockPos(), s.copy());
        }
        Optional<Batch> b = working();
        if (b.isPresent()) {
            WorkshopRecipes.Recipe r = b.get().recipe();
            Component what = r == null ? Component.literal("?") : r.result().getHoverName();
            return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.working", what, Tell.Figure.time(b.get().ticksLeft())));
        }
        if (!MachineSettings.running(this)) return MachineSettings.stopped(this);
        if (room().kinds().isEmpty())
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, Component.translatable(KEY + "why.bare")).pointing(be.getBlockPos(), ItemStack.EMPTY);
        return last().map(r -> MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.ready", r.result().getHoverName())))
                .orElseGet(() -> MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.pick")));
    }

    @Override
    public MachinePanel.Flow flow() {
        List<MachinePanel.Buffer> out = new ArrayList<>();
        for (ApplianceBlockEntity a : waiting()) {
            ItemStack s = a.shownDone().get(0);
            out.add(new MachinePanel.Buffer(s.copy(), 1f, Cue.Gauge.FILL.tint, false,
                    Component.translatable(KEY + "flow.waiting", a.getBlockState().getBlock().getName())));
        }
        return new MachinePanel.Flow(List.of(), working().map(b -> (float) b.progress()).orElse(0f), out)
                .controls(0, MachinePanel.Buffer.TAKE);
    }

    @Override
    public MachinePanel.Recipe recipe() {
        List<ItemStack> queue = new ArrayList<>(LISTED + 1);
        last().ifPresent(r -> queue.add(r.result().copy()));
        for (WorkshopRecipes.Recipe r : listed()) queue.add(r.result().copy());
        return queue.isEmpty() ? MachinePanel.Recipe.NONE : new MachinePanel.Recipe(queue, false, true);
    }

    private Optional<WorkshopRecipes.Recipe> last() {
        return be.showing() == null ? Optional.empty() : Optional.ofNullable(WorkshopRecipes.WORKSHOPS.get(be.showing()));
    }

    /** What the room makes after the last recipe, for a worker of any grid, in the recipes' order. */
    private List<WorkshopRecipes.Recipe> listed() {
        List<WorkshopRecipes.Recipe> out = new ArrayList<>(LISTED);
        for (WorkshopRecipes.Recipe r : be.makeable(room(), WorkshopTableBlockEntity.ANY_RING)) {
            if (out.size() >= LISTED) break;
            if (!r.id().equals(be.showing())) out.add(r);
        }
        return out;
    }

    @Override
    public List<MachineSettings.Def> settings() { return SETTINGS; }

    @Override
    public MultiblockDefinition.UpgradeSpec upgradeSpec() { return UPGRADES; }

    @Override
    public java.util.Set<String> upgradeKinds() { return WorkshopTableBlockEntity.UPGRADE_KINDS; }

    @Override
    public Optional<BlockPos> workCell() { return Optional.of(be.getBlockPos()); }

    /** A click on a waiting product takes that appliance's products; a click on a recipe starts one batch of it. */
    @Override
    public boolean act(ServerPlayer player, String action, String arg, int value) {
        switch (action) {
            case MachinePanels.TAKE -> {
                List<ApplianceBlockEntity> waiting = waiting();
                if (!MachinePanels.OUT.equals(arg) || value < 0 || value >= waiting.size()) return false;
                for (ItemStack s : waiting.get(value).drain()) MachinePanels.give(player, s);
                return true;
            }
            case MachinePanels.PICK -> {
                int offset = last().isPresent() ? 1 : 0;
                Optional<WorkshopRecipes.Recipe> r = value == 0 && offset == 1 ? last()
                        : value - offset >= 0 && value - offset < listed().size() ? Optional.of(listed().get(value - offset)) : Optional.empty();
                r.ifPresent(x -> be.pickCard(player, x.id(), false));
                return r.isPresent();
            }
            default -> {
                return false;
            }
        }
    }
}
