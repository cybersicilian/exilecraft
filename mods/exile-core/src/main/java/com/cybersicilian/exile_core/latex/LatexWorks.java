package com.cybersicilian.exile_core.latex;

import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.PanelControl;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.Tag;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor;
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
 * open air and cost nothing. Bowls: latex is tapped into a bowl, so each newly paid latex gives its bowl back on pressing, into
 * the output barrel, else the intake, else onto the ground by the tank.
 * Latex comes from rubber taps (exile-wilderness, Act 3). Checked every {@link #CYCLE_TICKS}, shortened by speed
 * upgrades. Unformed, the barrels and tank remain; pending paid items and charge are returned. Old batches with no provenance cannot mint new ingredients.
 */
public final class LatexWorks implements FormedBehaviour, MachinePanelSource, QueuedProcessor {
    @Override public boolean acceptsFeed(FormedMachine machine,ItemStack stack) {
        return stack.is(Spec.of(machine.definition()).latex());
    }

    @Override public boolean acceptsReagent(FormedMachine machine,FluidStack stack) {
        return stack.getFluid()==Fluids.WATER;
    }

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

    private static final String DRYING = "drying_batches", ESCROW = "latex_paid_inputs";

    @Override public QueuedProcessor.Line production(FormedMachine m) {
        var level = (ServerLevel) m.level();
        var spec = Spec.of(m.definition());
        var ups = MachinePanels.upgrades(m).stats();
        int capacity = rackLimit(m, PanelControl.jobs(m, ups.jobs()), ups);
        return new QueuedProcessor.Line() {
            @Override public String unit() { return "sheets"; }
            @Override public boolean filters() { return false; }
            @Override public Component name(int plan) { return new ItemStack(spec.sheet()).getHoverName(); }
            @Override public QueuedProcessor.Pass pass(int plan, ItemStack filter, int budget, int target, boolean execute) {
                int hanging = m.data().getInt(HANGING);
                int room = Math.min(Math.min(capacity - hanging, rackLimit(m, 1, ups)), budget);
                if (target > 0) {
                    var out = items(m, level, OUTPUT);
                    if (out == null) return QueuedProcessor.Pass.stop(Status.FULL);
                    int need = target - hanging - count(out, spec.sheet());
                    if (need <= 0) return QueuedProcessor.Pass.stop(Status.STOCKED);
                    room = Math.min(room, need);
                }
                if (room <= 0) return QueuedProcessor.Pass.stop(Status.RACK);
                if (availableLatex(m, level, spec) < spec.perSheet()) return QueuedProcessor.Pass.stop(Status.INPUT);
                if (!waterReady(m, level, spec)) return QueuedProcessor.Pass.stop(Status.FLUID);
                if (!execute) return QueuedProcessor.Pass.ready(1);
                var step = hang(m, level, spec, room);
                if (step != Step.HUNG) return QueuedProcessor.Pass.stop(step == Step.NO_WATER ? Status.FLUID : Status.INPUT);
                return QueuedProcessor.Pass.ready(m.data().getInt(HANGING) - hanging);
            }
        };
    }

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
        if (MachineSettings.running(m)) {
            int jobs = PanelControl.jobs(m, ups.jobs());
            boolean queued = OrderBook.enabled(m);
            int before = m.data().getInt(HANGING);
            if (!queued || before > 0) work(m, level, jobs, ups);
            if (queued) {
                OrderBook.run(m);
            } else if (before > 0) {
                // Intake can fill free hooks while earlier batches dry or wait for the press.
                int room = rackLimit(m, jobs, ups) - m.data().getInt(HANGING);
                if (room > 0) hang(m, level, Spec.of(m.definition()), room);
            }
        }
        sample(m, level, Spec.of(m.definition()));
        m.changed();
    }

    /** One look at the line: press what is dry, else wait for it to dry, else hang new batches. */
    static Step work(FormedMachine m, ServerLevel level, int jobs) {
        return work(m, level, jobs, MachinePanels.upgrades(m).stats());
    }

    private static Step work(FormedMachine m, ServerLevel level, int jobs, UpgradeStats ups) {
        Spec spec = Spec.of(m.definition());
        int hanging = m.data().getInt(HANGING);
        var flow=new ProcessWork.Operation();
        if (hanging > 0) {
            if (spec.sheet()==Items.AIR) return Step.OUTPUT_FULL;
            if (level.getGameTime() < m.data().getLong(DRY_AT)) return Step.DRYING;
            IItemHandler out = items(m, level, OUTPUT);
            int pressed = 0, fe = feFor(m, spec);
            boolean shortCharge = false;
            // The public clock belongs to the oldest batch. Later paid sheets keep their own deadlines.
            var later = m.data().getList(DRYING, Tag.TAG_COMPOUND);
            int ready = hanging;
            for (var row : later) ready -= ((CompoundTag) row).getInt("sheets");
            while (pressed < ready && outletReady(out, spec)) {
                if (!FormedEnergyFaces.Charge.spend(m, CHARGE, fe)) {
                    shortCharge = true;
                    break;
                }
                if (!ItemHandlerHelper.insertItemStacked(out,new ItemStack(spec.sheet()),false).isEmpty()) {
                    m.data().putInt(CHARGE,charge(m)+fe);
                    m.changed();
                    break;
                }
                flow.output().add(new ItemStack(spec.sheet()));
                pressed++;
            }
            if (pressed == 0) return shortCharge ? Step.NO_POWER : Step.OUTPUT_FULL;
            var returned = new BowlRoutes();
            // Older saves have no escrow and precede all newly hung batches.
            var escrow = m.data().getList(ESCROW, Tag.TAG_COMPOUND);
            int legacy = Math.max(0, hanging - escrow.size());
            int redeemed = Math.max(0, pressed - legacy);
            IItemHandler intake = items(m, level, INTAKE);
            for (int i = 0; i < redeemed && !escrow.isEmpty(); i++) {
                var row = escrow.getCompound(0);
                escrow.remove(0);
                var bowl = ItemStack.parseOptional(level.registryAccess(), row.getCompound("container"));
                if (!bowl.isEmpty()) {
                    if (intake != null) returned.add(giveBack(m, level, intake, bowl.copy()));
                    else {
                        returned.add(new Distribution(0, 0, bowl.getCount()));
                        Containers.dropItemStack(level, m.controllerPos().getX() + 0.5, m.controllerPos().getY() + 1, m.controllerPos().getZ() + 0.5, bowl.copy());
                    }
                    flow.output().add(bowl);
                }
            }
            if (escrow.isEmpty()) m.data().remove(ESCROW); else m.data().put(ESCROW, escrow);
            m.data().putInt(HANGING, hanging - pressed);
            if (pressed == ready && !later.isEmpty()) {
                var next = (CompoundTag) later.remove(0);
                m.data().putLong(STARTED, next.getLong(STARTED));
                m.data().putLong(DRY_AT, next.getLong(DRY_AT));
                if (later.isEmpty()) m.data().remove(DRYING);
            }
            MachineRecord.add(m, pressed);
            MachineActivity.emit(m, "latex_press", Math.clamp(m.data().getInt(PERIOD), 12, 48),
                    cell(m, PRESS).orElse(null), cell(m, OUTPUT).orElse(null),
                    new ItemStack(spec.sheet()), pressed, -1, (long) pressed * fe);
            sample(m, level, spec);
            ProcessWork.commit(m,Math.clamp(m.data().getInt(PERIOD),12,48),flow.input(),flow.output(),
                    ProcessWork.Destination.CHUTE);
            returned.publish(m, spec, Math.clamp(m.data().getInt(PERIOD), 12, 48));
            level.playSound(null, cell(m, PRESS).orElse(m.controllerPos()), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.4f, 1.4f);
            m.changed();
            return Step.PRESSED;
        }
        return hang(m, level, spec, rackLimit(m, jobs, ups));
    }

    private static Step hang(FormedMachine m, ServerLevel level, Spec spec, int room) {
        var flow = new ProcessWork.Operation();
        IItemHandler intake = items(m, level, INTAKE);
        IFluidHandler water = water(m, level, spec);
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
                    if (!drained.isEmpty()) {
                        int back=water.fill(drained.copy(), IFluidHandler.FluidAction.EXECUTE);
                        drained.shrink(Math.clamp(back,0,drained.getAmount()));
                        com.cybersicilian.exile_core.multiblock.form.ServiceReserve.returnToTank(m,drained);
                    }
                    restore(m, level, intake, paid);
                    noWater = true;
                    break;
                }
                flow.input().fluid(drained, drained.getAmount());
            }
            flow.input().addAll(paid);
            // Retain the exact paid stacks until pressing; their bowls are returned only on completion.
            var row = new CompoundTag();
            var inputs = new ListTag();
            for (var stack : paid) inputs.add(stack.save(level.registryAccess()));
            row.put("inputs", inputs);
            var bowls = new ItemStack(spec.container(), spec.perSheet());
            if (!bowls.isEmpty()) row.put("container", bowls.save(level.registryAccess()));
            var escrow = m.data().getList(ESCROW, Tag.TAG_COMPOUND);
            escrow.add(row);
            m.data().put(ESCROW, escrow);
            batches++;
        }
        if (batches == 0) return noWater ? Step.NO_WATER : Step.NO_LATEX;
        int hanging = m.data().getInt(HANGING);
        m.data().putInt(HANGING, hanging + batches);
        long now = level.getGameTime(), due = now + spec.dryTicks();
        if (hanging == 0) {
            m.data().putLong(STARTED, now);
            m.data().putLong(DRY_AT, due);
        } else if (due != m.data().getLong(DRY_AT)) {
            var later = m.data().getList(DRYING, Tag.TAG_COMPOUND);
            var last = later.isEmpty() ? null : later.getCompound(later.size() - 1);
            if (last == null || last.getLong(DRY_AT) != due) {
                last = new CompoundTag();
                last.putLong(STARTED, now);
                last.putLong(DRY_AT, due);
                later.add(last);
            }
            last.putInt("sheets", last.getInt("sheets") + batches);
            m.data().put(DRYING, later);
        }
        ProcessWork.chute(m, Math.min(spec.dryTicks(), 60), flow);
        int interval = Math.min(spec.dryTicks(), 60);
        MachineActivity.emit(m, "latex_hang", interval, cell(m, INTAKE).orElse(null), m.controllerPos(),
                new ItemStack(spec.latex()), batches * spec.perSheet(), hanging, (long) batches * spec.waterMb());
        sample(m, level, spec);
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
        int base=rackCells(m);
        // Each complete drying harp supplies two distinct hooks per course.
        // Rebuilding, pausing or disconnecting one never deletes a paid batch.
        int extra=com.cybersicilian.exile_core.multiblock.form.RackGrid.workCells(m,"auxiliary_chamber","D").size();
        long installed=(long) base+extra;
        long requested=(long) Math.ceil((double) base*Math.max(1,jobs)*ups.capacity());
        return Math.clamp(Math.min(installed,requested),0,Integer.MAX_VALUE);
    }

    @Nullable
    private static IFluidHandler water(FormedMachine m, ServerLevel level, Spec spec) {
        if (spec.waterMb() <= 0) return null;
        return cell(m, WATER).filter(level::isLoaded)
                .map(p -> KeptStores.access(m,Capabilities.FluidHandler.BLOCK,p)).orElse(null);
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
        return spec.sheet() != Items.AIR && out != null
                && ItemHandlerHelper.insertItemStacked(out, new ItemStack(spec.sheet()), true).isEmpty();
    }

    static int rackCells(FormedMachine m) { return m.layout().cellsOf(RACKS).size(); }

    static int charge(FormedMachine m) { return FormedEnergyFaces.Charge.stored(m, CHARGE); }

    // Speed already changes the interval. Only apply the per-job fuel factor here.
    /** FE one sheet costs under the machine's upgrades. */
    static int feFor(FormedMachine m, Spec spec) {
        return (int) Math.ceil(spec.fePerSheet() * MachinePanels.upgrades(m).stats().fuel());
    }

    // Drying batches remain authoritative, including when a refit removes hooks.
    private static void sample(FormedMachine m, ServerLevel level, Spec spec) {
        var state = new CompoundTag();
        int hanging = m.data().getInt(HANGING);
        long now = level.getGameTime();
        int price = feFor(m, spec);
        boolean open = outletReady(m, level, spec);
        int available = availableLatex(m, level, spec);
        boolean wet = waterReady(m, level, spec);
        state.putInt("rack_slots", rackLimit(m));
        state.putInt("latex_per_sheet", spec.perSheet());
        state.putInt("water_mb", spec.waterMb());
        state.putInt("fe_per_sheet", price);
        state.putInt("available", available);
        state.putBoolean("water_ready", wet);
        state.putBoolean("outlet_ready", open);
        state.putString("sheet", BuiltInRegistries.ITEM.getKey(spec.sheet()).toString());
        state.putString("status", !MachineSettings.running(m) ? "held"
                : hanging > 0 ? (now < m.data().getLong(DRY_AT) ? "drying"
                    : !open ? "output_full" : charge(m) < price ? "no_power" : "ready")
                : available < spec.perSheet() ? "no_latex" : !wet ? "no_water" : "supplied");
        MachineActivity.sample(m, state);
    }

    private record Distribution(int output, int intake, int dropped) {}

    private static final class BowlRoutes {
        int output, intake, dropped;

        void add(Distribution route) {
            output += route.output();
            intake += route.intake();
            dropped += route.dropped();
        }

        void publish(FormedMachine m, Spec spec, int ticks) {
            var item = new ItemStack(spec.container());
            if (output > 0) MachineActivity.emit(m, "side", ticks, m.controllerPos(), cell(m, OUTPUT).orElse(null),
                    item, output, -1, 0);
            if (intake > 0) MachineActivity.emit(m, "bowl_return", ticks, m.controllerPos(), cell(m, INTAKE).orElse(null),
                    item, intake, -1, 0);
            if (dropped > 0) MachineActivity.emit(m, "bowl_drop", ticks, m.controllerPos(), m.controllerPos().above(),
                    item, dropped, -1, 0);
        }
    }

    /** Restore uses the same route but never publishes a paid bowl return. */
    private static Distribution giveBack(FormedMachine m, ServerLevel level, IItemHandler intake, ItemStack bowls) {
        if (bowls.isEmpty()) return new Distribution(0, 0, 0);
        int all = bowls.getCount();
        IItemHandler out = items(m, level, OUTPUT);
        ItemStack left = out == null ? bowls : ItemHandlerHelper.insertItemStacked(out, bowls, false);
        int remaining = left.getCount();
        left = ItemHandlerHelper.insertItemStacked(intake, left, false);
        int toDrop = left.getCount();
        if (!left.isEmpty()) {
            BlockPos at = m.controllerPos().above();
            Containers.dropItemStack(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, left);
        }
        return new Distribution(all - remaining, remaining - toDrop, toDrop);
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
        return cell(m, part).filter(level::isLoaded).map(p -> KeptStores.access(m,Capabilities.ItemHandler.BLOCK,p)).orElse(null);
    }

    /** Return only inputs whose containers have not already been returned. Water remains consumed. */
    @Override
    public void unforming(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        var escrow = m.data().getList(ESCROW, Tag.TAG_COMPOUND);
        // Clear before any drops, so a second callback cannot redeem the same rows.
        m.data().remove(ESCROW);
        com.cybersicilian.exile_core.multiblock.form.ServiceReserve.recover(m,CHARGE);

        for (var entry : escrow) {
            var inputs = ((CompoundTag) entry).getList("inputs", Tag.TAG_COMPOUND);
            for (var raw : inputs) {
                var stack = ItemStack.parseOptional(level.registryAccess(), (CompoundTag) raw);
                if (!stack.isEmpty()) Containers.dropItemStack(level, m.controllerPos().getX() + 0.5,
                        m.controllerPos().getY() + 1, m.controllerPos().getZ() + 0.5, stack);
            }
        }
        m.changed();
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
    public MachinePanel.State state(FormedMachine m) { return OrderBook.enabled(m) && m.data().getInt(HANGING) == 0 ? OrderBook.state(m) : LatexPanel.state(m); }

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
