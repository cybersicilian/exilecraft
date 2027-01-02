package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.hbm.ntm.rbmk.RbmkReactor;
import com.hbm.ntm.rbmk.RbmkReactors;
import com.hbm.ntm.rbmk.RbmkRegistry;
import com.hbm.ntm.rbmk.sim.RodSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The nuclear port's RBMK as a formed machine (#2525; #2298; docs/plans/hbm-port.md § 2.1). The definitions are the
 * port's own data ({@code hbm:rbmk_3} to {@code hbm:rbmk_19}, {@code data/hbm/exile/multiblocks/}, written by
 * {@code tools/multiblocks/rbmk.py}): a square grid of columns ({@code column}, kept) under a lid layer ({@code lid},
 * kept), ringed by the biological shield ({@code shield}), the console ({@code console}) set in the front of the ring as
 * the controller and the control part. Upgrades: {@code "slots": 6, "act": 8}, the footprint being shield, console,
 * columns and lids; the port reads them through {@link HbmReactorUpgrades}.
 *
 * <p>This behaviour owns the reactor's life: it opens the port's {@link RbmkReactor} over the kept column cells, ticks
 * it, saves its controls into the machine's data, and drops every rod in (a fail-safe SCRAM) when the reactor unforms.
 * Hold (or the redstone rule) on the panel is an AZ-5. The panel shows heat, rods and boiler heat, and each breeder kind's
 * share bred beside the rod it turns into (#2805); the console's own
 * world panel (lever, AZ-5, keypad, gauges) is the port's. Loaded only with the port ({@link HbmCompat}).
 */
public final class HbmRbmk implements FormedBehaviour, MachinePanelSource {
    /** The grid sizes the port's definitions cover; above 15 the console needs chambers upgrades. */
    public static final int MIN_GRID = 3, MAX_GRID = 19;
    static final String COLUMN = "column", CONSOLE = "console", DATA = "rbmk";
    static final String KEY = "hbm.rbmk.panel.";
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE);
    static final HbmRbmk INSTANCE = new HbmRbmk();

    private HbmRbmk() {}

    /** Registers the behaviour for every sized definition. */
    static void register() {
        for (int n = MIN_GRID; n <= MAX_GRID; n++) FormBehaviours.register(ResourceLocation.fromNamespaceAndPath("hbm", "rbmk_" + n), INSTANCE);
    }

    /** The column cells of the formed reactor, in world positions. */
    static List<BlockPos> columns(FormedMachine m) {
        List<BlockPos> out = new ArrayList<>();
        for (FormLayout.PartCell c : m.layout().kept()) if (COLUMN.equals(c.part())) out.add(m.worldPos(c));
        return out;
    }

    /** The running reactor of {@code m}, opened from its saved controls when it has none yet. */
    static Optional<RbmkReactor> reactor(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return Optional.empty();
        return Optional.of(RbmkReactors.open(level, m.controllerPos(), columns(m), m.data().getCompound(DATA)));
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        Optional<RbmkReactor> found = reactor(m);
        if (found.isEmpty()) return;
        RbmkReactor r = found.get();
        if (!MachineSettings.running(m) && !r.scrammed()) r.scram();
        r.tick();
        if (r.melted()) return;
        if (r.status() == RbmkReactor.Status.RUNNING) com.cybersicilian.exile_core.progress.OperatorCredit.produced(m);
        boolean controls = r.dirty();
        if (controls) {
            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
            r.save(tag);
            m.data().put(DATA, tag);
        }
        if (HbmActivity.update(m, r) || controls) m.changed();
    }

    @Override
    public void unforming(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        RbmkReactors.get(level, m.controllerPos()).ifPresent(RbmkReactor::unformed);
        RbmkReactors.close(level, m.controllerPos());
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** The console tells its hottest column at a glance. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (!CONSOLE.equals(part)) return null;
        return reactor(m).map(r -> (Tell) Tell.Reading.of(Tell.Dial.of(Cue.Gauge.HEAT, share(r.last().hottest(), r.heatLimit()),
                new ItemStack(RbmkRegistry.ROD_ITEMS.get(RodSpec.MEU).get())))).orElse(null);
    }

    // ---- the panel ----

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        Optional<RbmkReactor> found = reactor(m);
        if (found.isEmpty()) return List.of();
        RbmkReactor r = found.get();
        double rods = Math.max(0, r.rods());
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.HEAT, Items.MAGMA_BLOCK, (float) share(r.last().hottest(), r.heatLimit()),
                        Math.round(r.last().hottest()) + "°", "", KEY + "gauge.heat"),
                new MachinePanel.Gauge(Cue.Gauge.PROGRESS, RbmkRegistry.COLUMNS.get(com.hbm.ntm.rbmk.sim.ColumnType.CONTROL).get().asItem(),
                        (float) rods, Math.round(rods * 100) + "%", "", KEY + "gauge.rods"),
                new MachinePanel.Gauge(Cue.Gauge.WATER, Items.WATER_BUCKET, r.boilerHeat() <= 0 ? 0f : Math.min(1f, r.boilerHeat() / 18f),
                        Integer.toString(r.boilerHeat()), "", KEY + "gauge.boilers"));
    }

    @Override
    public MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        Optional<RbmkReactor> found = reactor(m);
        if (found.isEmpty()) return MachinePanel.State.of(MachinePanel.Kind.IDLE, why("cold"));
        RbmkReactor r = found.get();
        ItemStack rod = new ItemStack(RbmkRegistry.ROD_ITEMS.get(RodSpec.MEU).get());
        return switch (r.status()) {
            case MELTED -> MachinePanel.State.of(MachinePanel.Kind.HOT, why("melted"));
            case TOO_BIG -> MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("too_big")).pointing(m.controllerPos(), ItemStack.EMPTY);
            case SCRAMMED -> MachinePanel.State.of(MachinePanel.Kind.IDLE, why("scrammed"));
            case HOT -> MachinePanel.State.of(MachinePanel.Kind.HOT, why("hot"));
            case RUNNING -> MachinePanel.State.of(MachinePanel.Kind.WORKING, why("running"));
            case COLD -> r.fuel()[0] <= 0
                    ? MachinePanel.State.of(MachinePanel.Kind.STARVED, why("no_fuel")).pointing(m.controllerPos(), rod)
                    : MachinePanel.State.of(MachinePanel.Kind.IDLE, why("cold"));
        };
    }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) {
        Optional<RbmkReactor> found = reactor(m);
        return found.isEmpty() ? MachinePanel.Flow.NONE : flow(found.get());
    }

    /** The panel's flow for reactor {@code r}: fuel in, condensate and each breeder kind out (the breeding GameTest's, #2821). */
    static MachinePanel.Flow flow(RbmkReactor r) {
        double[] fuel = r.fuel();
        ItemStack rod = new ItemStack(RbmkRegistry.ROD_ITEMS.get(RodSpec.MEU).get(), Math.max(1, (int) fuel[0]));
        MachinePanel.Buffer in = new MachinePanel.Buffer(rod, (float) fuel[1], Cue.Gauge.FUEL.tint, false,
                Component.translatable(KEY + "flow.fuel", (int) fuel[0], Math.round(fuel[1] * 100)));
        List<MachinePanel.Buffer> out = new ArrayList<>();
        out.add(new MachinePanel.Buffer(new ItemStack(Items.WATER_BUCKET),
                r.condensate() / (float) RbmkReactor.CONDENSATE_MAX, Cue.Gauge.WATER.tint, false,
                Component.translatable(KEY + "flow.condensate", r.condensate())));
        for (RbmkReactor.Breeding b : r.breeding()) out.add(bred(b));
        return new MachinePanel.Flow(List.of(in), (float) share(r.last().hottest(), r.heatLimit()), out);
    }

    /**
     * A breeder kind's buffer (#2805): the rod it comes out as, filled by the mean share bred, its hover naming the
     * breeder, how many and what it turns into.
     */
    private static MachinePanel.Buffer bred(RbmkReactor.Breeding b) {
        ItemStack into = new ItemStack(RbmkRegistry.ROD_ITEMS.get(b.spec().bredInto()).get(), b.rods());
        Component breeder = RbmkRegistry.ROD_ITEMS.get(b.spec()).get().getDescription();
        return new MachinePanel.Buffer(into, (float) b.bred(), Cue.Gauge.PROGRESS.tint, false,
                Component.translatable(KEY + "flow.bred", b.rods(), breeder, Math.round(b.bred() * 100), into.getHoverName()));
    }

    @Override
    public List<MachineSettings.Def> settings() { return SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return Optional.empty(); }

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) { return false; }

    private static double share(double v, double of) { return of <= 0 ? 0 : Math.max(0, Math.min(1, v / of)); }

    private static Component why(String id) { return Component.translatable(KEY + "why." + id); }
}
