package com.cybersicilian.exile_core.latex;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.PanelControl;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The formed latex works (#2351, docs/multiblocks.md § Mekanism and Industrial Foregoing, formed): Act 7, a second
 * road to plastic beside Oritech's oil refinery (rule 13). Its verb: cure plantation latex into plastic. A line
 * ({@code exile/multiblocks/latex_works.json}) worked in three steps, each at its own part:
 * <ol>
 *   <li><b>Coagulation tank</b> (the controller): when the racks are bare, it takes {@link Spec#perSheet} latex from the
 *       kept <b>intake</b> barrel and {@link Spec#waterMb} of water from the kept <b>water</b> tank for each batch, up
 *       to one batch a rack cell (and the jobs upgrades' share), and hangs them on the racks.</li>
 *   <li><b>Drying racks</b>: the batches dry for {@link Spec#dryTicks}.</li>
 *   <li><b>Press</b>: dry batches are pressed into sheets ({@code oritech:plastic_sheet} by default), one a batch, into
 *       the kept <b>output</b> barrel, each spending {@link Spec#fePerSheet} (times the upgrades' fuel factor) from the
 *       charge; a full barrel or a short charge leaves them hanging.</li>
 * </ol>
 * Power (#2618): Act 7 runs on electricity, so the press draws FE through the <b>power</b> block behind it (a copper
 * block: any FE wire or connector feeds it, {@link FormedEnergyFaces}), as the lumber mill does. The racks dry in the
 * open air and cost nothing. Bowls: latex is tapped into a bowl, so each latex the tank takes gives its bowl back, into
 * the output barrel, else the intake, else onto the ground by the tank.
 * Latex comes from rubber taps (exile-wilderness, Act 3). Checked every {@link #CYCLE_TICKS}, shortened by speed
 * upgrades. Unformed, the barrels and the tank stand as they were; batches on the racks and the charge are lost.
 */
public final class LatexWorks implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "latex_works");
    static final String TANK = "tank", WATER = "water", INTAKE = "intake", OUTPUT = "output", RACKS = "racks", PRESS = "press",
            POWER = "power";
    static final int CYCLE_TICKS = 100, CHECK_TICKS = 20;
    static final String NEXT = "next", PERIOD = "period", HANGING = "hanging", DRY_AT = "dry_at", STARTED = "started", CHARGE = "charge";
    /** FE a sheet costs by default; the charge holds 16 sheets' worth and takes two a tick. */
    static final int FE_PER_SHEET = 1000, CAPACITY = 16 * FE_PER_SHEET, MAX_IN = 2 * FE_PER_SHEET;
    static final LatexWorks INSTANCE = new LatexWorks();

    /**
     * The definition's {@code properties.latex_works}: the latex, how much of it and of water a sheet takes, how long a
     * batch dries, the sheet, the FE a sheet costs at the press, and the container the latex was tapped into.
     */
    record Spec(Item latex, int perSheet, int waterMb, int dryTicks, Item sheet, int fePerSheet, Item container) {
        static Spec of(ResourceLocation definition) {
            JsonObject j = MultiblockTable.INSTANCE.get(definition)
                    .map(d -> GsonHelper.getAsJsonObject(d.properties(), "latex_works", new JsonObject())).orElseGet(JsonObject::new);
            return new Spec(item(GsonHelper.getAsString(j, "latex", "exile_wilderness:latex")),
                    Math.max(1, GsonHelper.getAsInt(j, "latex_per_sheet", 4)), Math.max(0, GsonHelper.getAsInt(j, "water_mb", 250)),
                    Math.max(1, GsonHelper.getAsInt(j, "dry_ticks", 1200)), item(GsonHelper.getAsString(j, "sheet", "oritech:plastic_sheet")),
                    Math.max(0, GsonHelper.getAsInt(j, "fe_per_sheet", FE_PER_SHEET)), item(GsonHelper.getAsString(j, "container", "minecraft:bowl")));
        }

        private static Item item(String id) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            return rl == null ? Items.AIR : BuiltInRegistries.ITEM.getOptional(rl).orElse(Items.AIR);
        }
    }

    enum Step { HUNG, DRYING, PRESSED, NO_LATEX, NO_WATER, OUTPUT_FULL, NO_POWER }

    private LatexWorks() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            FormedEnergyFaces.register(INSTANCE, (m, level, part) -> POWER.equals(part) ? new FormedEnergyFaces.Charge(m, CHARGE, CAPACITY, MAX_IN) : null);
        }
    }

    // The works has no hand work of its own: clicks fall through to its blocks and its control plate.
    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public boolean ticks() { return true; }

    @Override public int maxPanelLanes() { return 8; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        // Drying is a second clock. Keep its paid duration even when the press cadence changes.
        boolean dryNow = m.data().getInt(HANGING) > 0 && now == m.data().getLong(DRY_AT);
        if (!dryNow && !WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) return;
        UpgradeStats ups = MachinePanels.upgrades(m).stats();
        int period = ups.ticks(CYCLE_TICKS);
        m.data().putLong(NEXT, now + period);
        m.data().putInt(PERIOD, period);
        if (MachineSettings.running(m)) work(m, level, PanelControl.jobs(m, ups.jobs()), ups);
        m.changed();
    }

    /** One look at the line: press what is dry, else wait for it to dry, else hang new batches. */
    static Step work(FormedMachine m, ServerLevel level, int jobs) {
        return work(m, level, jobs, MachinePanels.upgrades(m).stats());
    }

    private static Step work(FormedMachine m, ServerLevel level, int jobs, UpgradeStats ups) {
        Spec spec = Spec.of(m.definition());
        int hanging = m.data().getInt(HANGING);
        if (hanging > 0) {
            if (level.getGameTime() < m.data().getLong(DRY_AT)) return Step.DRYING;
            IItemHandler out = items(m, level, OUTPUT);
            int pressed = 0, fe = feFor(m, spec);
            boolean shortCharge = false;
            while (pressed < hanging && outletReady(out, spec)) {
                if (!FormedEnergyFaces.Charge.spend(m, CHARGE, fe)) {
                    shortCharge = true;
                    break;
                }
                ItemHandlerHelper.insertItemStacked(out, new ItemStack(spec.sheet()), false);
                pressed++;
            }
            if (pressed == 0) return shortCharge ? Step.NO_POWER : Step.OUTPUT_FULL;
            m.data().putInt(HANGING, hanging - pressed);
            MachineRecord.add(m, pressed);
            level.playSound(null, cell(m, PRESS).orElse(m.controllerPos()), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.4f, 1.4f);
            m.changed();
            return Step.PRESSED;
        }
        IItemHandler intake = items(m, level, INTAKE);
        IFluidHandler water = water(m, level, spec);
        int room = rackLimit(m, jobs, ups);
        int batches = 0;
        boolean noWater = false;
        while (batches < room && intake != null && availableLatex(intake, spec.latex()) >= spec.perSheet()) {
            if (!waterReady(water, spec)) {
                noWater = true;
                break;
            }
            var paid = new ArrayList<ItemStack>();
            if (!take(intake, spec.latex(), spec.perSheet(), paid)) {
                restore(m, level, intake, paid);
                break;
            }
            if (spec.waterMb() > 0) {
                var need = new FluidStack(Fluids.WATER, spec.waterMb());
                var drained = water.drain(need, IFluidHandler.FluidAction.EXECUTE);
                if (drained.getAmount() != spec.waterMb() || !FluidStack.isSameFluidSameComponents(need, drained)) {
                    if (!drained.isEmpty()) water.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                    restore(m, level, intake, paid);
                    noWater = true;
                    break;
                }
            }
            giveBack(m, level, intake, new ItemStack(spec.container(), spec.perSheet()));
            batches++;
        }
        if (batches == 0) return noWater ? Step.NO_WATER : Step.NO_LATEX;
        m.data().putInt(HANGING, batches);
        m.data().putLong(STARTED, level.getGameTime());
        m.data().putLong(DRY_AT, level.getGameTime() + spec.dryTicks());
        level.playSound(null, m.controllerPos(), SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.6f, 0.8f);
        m.changed();
        return Step.HUNG;
    }

    /** Capacity sizes a new hanging batch only. Already-paid sheets keep their dry time and count. */
    static int rackLimit(FormedMachine m) {
        var ups = MachinePanels.upgrades(m).stats();
        return rackLimit(m, PanelControl.jobs(m, ups.jobs()), ups);
    }

    private static int rackLimit(FormedMachine m, int jobs, UpgradeStats ups) {
        int places = Math.max(1, rackCells(m)) * Math.max(1, jobs);
        // A fractional extra place needs one hook even on a short rack.
        return (int) Math.ceil(places * ups.capacity());
    }

    @Nullable
    private static IFluidHandler water(FormedMachine m, ServerLevel level, Spec spec) {
        if (spec.waterMb() <= 0) return null;
        return cell(m, WATER).filter(level::isLoaded)
                .map(p -> level.getCapability(Capabilities.FluidHandler.BLOCK, p, null)).orElse(null);
    }

    static boolean waterReady(FormedMachine m, ServerLevel level, Spec spec) {
        return waterReady(water(m, level, spec), spec);
    }

    private static boolean waterReady(@Nullable IFluidHandler water, Spec spec) {
        if (spec.waterMb() <= 0) return true;
        if (water == null) return false;
        var need = new FluidStack(Fluids.WATER, spec.waterMb());
        var sample = water.drain(need, IFluidHandler.FluidAction.SIMULATE);
        return sample.getAmount() == spec.waterMb() && FluidStack.isSameFluidSameComponents(sample, need);
    }

    static boolean outletReady(FormedMachine m, ServerLevel level, Spec spec) {
        return outletReady(items(m, level, OUTPUT), spec);
    }

    private static boolean outletReady(@Nullable IItemHandler out, Spec spec) {
        return out != null && ItemHandlerHelper.insertItemStacked(out, new ItemStack(spec.sheet()), true).isEmpty();
    }

    static int rackCells(FormedMachine m) { return m.layout().cellsOf(RACKS).size(); }

    static int charge(FormedMachine m) { return FormedEnergyFaces.Charge.stored(m, CHARGE); }

    // Speed already changes the interval. Only apply the per-job fuel factor here.
    /** FE one sheet costs under the machine's upgrades. */
    static int feFor(FormedMachine m, Spec spec) {
        return (int) Math.ceil(spec.fePerSheet() * MachinePanels.upgrades(m).stats().fuel());
    }

    /** The tapped latex's bowls go back: into the output barrel, else the intake, else onto the ground by the tank. */
    private static void giveBack(FormedMachine m, ServerLevel level, IItemHandler intake, ItemStack bowls) {
        if (bowls.isEmpty()) return;
        IItemHandler out = items(m, level, OUTPUT);
        ItemStack left = out == null ? bowls : ItemHandlerHelper.insertItemStacked(out, bowls, false);
        left = ItemHandlerHelper.insertItemStacked(intake, left, false);
        if (!left.isEmpty()) {
            BlockPos at = m.controllerPos().above();
            Containers.dropItemStack(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, left);
        }
    }

    static int count(IItemHandler h, Item item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) n += h.getStackInSlot(i).getCount();
        return n;
    }

    static int availableLatex(FormedMachine m, ServerLevel level, Spec spec) {
        var intake = items(m, level, INTAKE);
        return intake == null ? 0 : availableLatex(intake, spec.latex());
    }

    private static int availableLatex(IItemHandler h, Item item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack visible = h.getStackInSlot(i);
            if (!visible.is(item)) continue;
            ItemStack sample = h.extractItem(i, visible.getCount(), true);
            if (sample.is(item)) n += sample.getCount();
        }
        return n;
    }

    private static boolean take(IItemHandler h, Item item, int n, List<ItemStack> paid) {
        for (int i = 0; i < h.getSlots() && n > 0; i++) {
            if (!h.getStackInSlot(i).is(item)) continue;
            ItemStack part = h.extractItem(i, n, false);
            if (part.isEmpty()) continue;
            paid.add(part);
            if (!part.is(item) || part.getCount() > n) return false;
            n -= part.getCount();
        }
        return n == 0;
    }

    /** Keep the original stacks and components if a handler changes between quote and debit. */
    private static void restore(FormedMachine m, ServerLevel level, IItemHandler intake, List<ItemStack> paid) {
        for (var stack : paid) {
            var left = ItemHandlerHelper.insertItemStacked(intake, stack, false);
            if (!left.isEmpty()) giveBack(m, level, intake, left);
        }
    }

    static Optional<BlockPos> cell(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos);
    }

    @Nullable
    static IItemHandler items(FormedMachine m, Level level, String part) {
        return cell(m, part).filter(level::isLoaded).map(p -> level.getCapability(Capabilities.ItemHandler.BLOCK, p, null)).orElse(null);
    }

    @Override
    public void formed(FormedMachine m) {
        m.data().putLong(NEXT, m.level().getGameTime() + CYCLE_TICKS);
        m.data().putInt(PERIOD, CYCLE_TICKS);
    }

    // ---- Panel and plate (LatexPanel) ---------------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return LatexPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return LatexPanel.state(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return LatexPanel.flow(m); }

    @Override
    public List<MachineSettings.Def> settings() { return LatexPanel.SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return cell(m, RACKS); }

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return LatexPanel.act(m, player, action);
    }
}
