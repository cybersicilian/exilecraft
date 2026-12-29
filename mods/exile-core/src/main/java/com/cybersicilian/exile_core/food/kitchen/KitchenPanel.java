package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile_core.process.hub.HubBoard;
import net.minecraft.world.level.block.Blocks;
import com.cybersicilian.exile_core.compat.fd.FarmersPot;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.workshop.WorkshopCraft;
import com.cybersicilian.exile_core.workshop.WorkshopRecipes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The kitchen's panel, the first workshop room with one (#2556), opened from the plate on the Cook's Table's front
 * ({@link CooksTableBlock#PLATE}). It adds the bands you act on and leaves what the room is to its room card
 * ({@code house/RoomFacts}, #2454): State is the dish on the fire, the one waiting or what the kitchen lacks; Flow the
 * waiting dish, which a click takes; Recipe the dish on the board, then every dish this kitchen makes (including
 * Farmer's Delight cooking-pot recipes whose ingredients the kitchen's stores hold, #3132), a click putting one on the
 * board (a use on the board cooks it, as before); Settings Run/Hold, which stops a townsperson starting dishes, and the
 * signature dish's two table effects ({@link Signature}, #1822); Crew the table; Record the dishes served. The kitchen
 * reads no upgrades, so that band stays empty. The plate shows the three gauges in the world (#2589).
 */
final class KitchenPanel extends BlockEntityHost<CooksTableBlockEntity> {
    static final String KEY = "exile_core.kitchen.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, Signature.EFFECT, Signature.SECOND);   // #1822
    /** The most dishes the Recipe band lists after the one on the board (the panel shows eight). */
    static final int LISTED = 7;
    @Nullable private Workshop.Layout kitchen;

    KitchenPanel(CooksTableBlockEntity be) { super(be); }

    private Workshop.Layout kitchen() {
        if (kitchen == null) kitchen = KitchenScanner.scan(be.getLevel(), be.getBlockPos());
        return kitchen;
    }

    /** Every dish this kitchen makes for a cook of any level, in the recipes' order. */
    private List<WorkshopRecipes.Recipe> dishes() { return CooksTableBlockEntity.makeable(be.getLevel(), kitchen(), XpCurve.MAX_LEVEL); }

    @Override
    public Component name() { return Component.translatable(KEY + "name"); }

    @Override
    public MachinePanel.Era era() { return MachinePanel.Era.HEARTH; }

    /** The plate on the top's front edge ({@link CooksTableBlock#PLATE}: 6 by 4 texels, its middle 13 up). */
    static final MachinePlates.Mount EDGE = MachinePlates.Mount.ofTexels(0.44f, 13, 0);

    @Override
    protected Optional<BlockPlates.Placing> plateAt() { return Optional.of(BlockPlates.Placing.onSide(be.getBlockState(), Direction.NORTH, EDGE)); }

    /**
     * While a dish cooks (from the table's tick): moves the plate's clock on without scanning the kitchen again; the
     * appliance and dish counts are read whole when the board changes ({@link CooksTableBlockEntity#setChanged}).
     */
    static void tickPlate(CooksTableBlockEntity be) {
        KitchenPanel panel = new KitchenPanel(be);
        Optional<MachinePlates.Plate> shown = BlockPlates.of(be);
        if (shown.isEmpty() || shown.get().gauges().isEmpty()) {
            panel.refreshPlate();
            return;
        }
        List<MachinePanel.Gauge> now = new ArrayList<>(shown.get().gauges());
        now.set(0, panel.cookingGauge());
        BlockPlates.refresh(be, Optional.of(shown.get().withGauges(now)));
    }

    /** The plate's first gauge: the dishes under way, running of all (the kitchen hub, #2671). */
    private MachinePanel.Gauge cookingGauge() { return HubBoard.gauge(entries()); }

    /** Every dish under way as a hub job. */
    private List<StageBoard.Entry<Dish>> entries() {
        return be.dishes().stream().map(d -> new StageBoard.Entry<>(d, d.job)).toList();
    }

    /**
     * The Jobs band: a row per dish, its stages carry out, prep (when it has a prep appliance), carry on, cook at its
     * appliance, carry back, serve (#2856, #3132); a click ghosts the appliance it is at or going to.
     */
    @Override
    public List<MachinePanel.Job> jobs() {
        return HubBoard.jobs(entries(), new HubBoard.Lookups<Dish>(
                this::result,
                Dish::at,
                (d, chip) -> switch (chip.kind()) {
                    case WORK -> new ItemStack(be.getLevel() == null ? Blocks.AIR : be.getLevel().getBlockState(d.workedAt(chip.what())).getBlock());
                    case CARRY -> {
                        WorkshopRecipes.Recipe r = be.recipe(d.recipe);
                        yield r == null ? ItemStack.EMPTY : CooksTableBlockEntity.icons(r).stream().findFirst().orElse(ItemStack.EMPTY);
                    }
                    case COLLECT -> result(d);
                }));
    }

    private ItemStack result(Dish d) {
        if (d.fdPot && !d.potOut.isEmpty()) return d.potOut.copy();
        WorkshopRecipes.Recipe r = be.recipe(d.recipe);
        return r == null ? ItemStack.EMPTY : r.result().copy();
    }

    @Override
    public List<MachinePanel.Gauge> gauges() {
        int kinds = kitchen().kinds().size(), dishes = dishes().size();
        return List.of(cookingGauge(),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.FURNACE, Math.min(1f, kinds / 8f), String.valueOf(kinds), "", KEY + "gauge.appliances"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.BOWL, Math.min(1f, dishes / 24f), String.valueOf(dishes), "", KEY + "gauge.dishes"));
    }

    private float progress() {
        if (!be.ready().isEmpty()) return 1f;
        return be.cooking() == null ? 0f : 1f - be.ticksLeft() / (float) Math.max(1, be.ticksTotal());
    }

    @Override
    public MachinePanel.State state() {
        BlockPos at = be.getBlockPos();
        if (!be.ready().isEmpty())
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "why.waiting", be.ready().getHoverName()))
                    .pointing(at, be.ready().copy());
        Optional<WorkshopRecipes.Recipe> cooking = recipe(be.cooking());
        if (cooking.isPresent())   // the oldest dish; the Jobs band shows every one
            return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.cooking",
                    cooking.get().result().getHoverName(), Tell.Figure.time(be.ticksLeft())));
        if (!MachineSettings.running(this)) return MachineSettings.stopped(this);
        if (kitchen().kinds().isEmpty())
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, Component.translatable(KEY + "why.bare")).pointing(at, ItemStack.EMPTY);
        Optional<WorkshopRecipes.Recipe> shown = recipe(be.boardDish());
        if (shown.isEmpty()) return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.pick"));
        if (be.locked(shown.get()))
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable(KEY + "why.locked", shown.get().result().getHoverName()))
                    .pointing(at, shown.get().result().copy());
        return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.ready", shown.get().result().getHoverName()));
    }

    @Override
    public MachinePanel.Flow flow() {
        List<MachinePanel.Buffer> out = be.ready().isEmpty() ? List.of() : List.of(new MachinePanel.Buffer(be.ready().copy(), 1f,
                Cue.Gauge.FILL.tint, false, Component.translatable(KEY + "flow.waiting")));
        return new MachinePanel.Flow(List.of(), progress(), out)
                .controls(0, MachinePanel.Buffer.TAKE);
    }

    @Override
    public MachinePanel.Recipe recipe() {
        List<ItemStack> queue = new ArrayList<>(LISTED + 1);
        Optional<WorkshopRecipes.Recipe> shown = recipe(be.boardDish());
        boolean locked = shown.isPresent() && be.locked(shown.get());
        shown.ifPresent(r -> queue.add(r.result().copy()));
        for (WorkshopRecipes.Recipe r : listed()) queue.add(r.result().copy());
        return queue.isEmpty() ? MachinePanel.Recipe.NONE : new MachinePanel.Recipe(queue, locked, true);
    }

    /**
     * The dishes listed after the one on the board, in the order the Recipe band shows them: stocked Farmer's Delight
     * pot recipes whose ingredients the kitchen's stores hold (#3132), then the kitchen's own dishes.
     */
    private List<WorkshopRecipes.Recipe> listed() {
        List<WorkshopRecipes.Recipe> out = new ArrayList<>(LISTED);
        if (FarmersPot.hasPot(be.getLevel(), kitchen())) {
            List<IItemHandler> stores = KitchenScanner.sources(be.getLevel(), kitchen(), null, be.getBlockPos());
            for (WorkshopRecipes.Recipe r : FarmersPot.recipes(be.getLevel())) {
                if (out.size() >= LISTED) break;
                if (!r.id().equals(be.boardDish()) && WorkshopCraft.has(r, stores)) out.add(r);
            }
        }
        for (WorkshopRecipes.Recipe r : CooksTableBlockEntity.makeable(be.getLevel(), kitchen(), XpCurve.MAX_LEVEL)) {
            if (out.size() >= LISTED) break;
            if (!r.id().equals(be.boardDish())) out.add(r);
        }
        return out;
    }

    @Override
    public List<MachineSettings.Def> settings() { return SETTINGS; }

    @Override
    public Optional<BlockPos> workCell() { return Optional.of(be.getBlockPos()); }

    /** A click on the waiting dish takes it; a click on a listed dish puts it on the board. */
    @Override
    public boolean act(ServerPlayer player, String action, String arg, int value) {
        switch (action) {
            case MachinePanels.TAKE -> {
                if (!MachinePanels.OUT.equals(arg)) return false;
                ItemStack s = be.take(Worker.of(player));
                MachinePanels.give(player, s);
                return !s.isEmpty();
            }
            case MachinePanels.PICK -> {
                int offset = recipe(be.boardDish()).isPresent() ? 1 : 0;
                List<WorkshopRecipes.Recipe> listed = listed();
                int i = value - offset;
                if (i < 0 || i >= listed.size()) return false;
                be.show(listed.get(i).id());
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private Optional<WorkshopRecipes.Recipe> recipe(@Nullable ResourceLocation id) {
        return Optional.ofNullable(be.recipe(id));
    }
}
