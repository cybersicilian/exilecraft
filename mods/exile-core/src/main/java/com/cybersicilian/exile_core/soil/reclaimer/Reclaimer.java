package com.cybersicilian.exile_core.soil.reclaimer;

import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor;
import com.cybersicilian.exile_core.multiblock.panel.QueueView.Status;
import com.cybersicilian.exile_core.compat.FormedBeams;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.multiblock.form.PanelControl;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The formed reclaimer (#2349, docs/multiblocks.md § Mekanism and Industrial Foregoing, formed): Act 9, the Moon loop.
 * Its verb: reclaim waste into fertiliser, soil and water for the Hydroponic Bay. A glass settling tank, a composter drum
 * and a press over an outlet ({@code exile/multiblocks/reclaimer.json}); its working parts are kept real blocks:
 *
 * <ul>
 *   <li><b>Inlet</b> (a barrel): night soil (sewage), scraps and the biogas digester's sludge (bone meal) go in.</li>
 *   <li><b>Water</b> (a Create fluid tank at the settling tank's foot): each sewage settles into clear water here.</li>
 *   <li><b>Outlet</b> (a barrel under the press): the pressed fertiliser or soil lands here.</li>
 *   <li><b>Valve</b> (the controller): the plate, and the panel ({@link ReclaimerPanel}), whose Press setting picks
 *       fertiliser (solids and sludge) or soil (solids alone).</li>
 * </ul>
 * Every {@link #CYCLE_TICKS} (shortened by speed upgrades) it draws the inlet into the drum, up to its load (capacity
 * upgrades), settling each sewage's water into the tank (a full tank leaves the sewage waiting in the inlet), then
 * presses one product (more with jobs upgrades) into the outlet, each pressing spending {@link #PRESS_FE} of the laser
 * charge an Enderic Laser aimed at the valve keeps ({@link FormedBeams}; Act 9 runs on the laser grid, #2606). Settling
 * is passive and needs no power. The figures are {@link ReclaimerSpec}'s. Unformed,
 * the inlet, tank and outlet stand as they were with what they hold. New sludge is retained as its original stacks; legacy aggregates remain unchanged.
 */
public final class Reclaimer implements FormedBehaviour, MachinePanelSource, QueuedProcessor {
    @Override public boolean acceptsFeed(FormedMachine machine,ItemStack stack) {
        return ReclaimerSpec.of(machine.definition()).kind(stack)!=ReclaimerSpec.Kind.NONE;
    }


    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "reclaimer");
    static final String INLET = "inlet", WATER = "water", OUTLET = "outlet", PRESS = "press", TANK = "tank", VALVE = "valve";
    /** Base ticks between pressings: ten seconds, before upgrades. */
    static final int CYCLE_TICKS = 200;
    static final int CHECK_TICKS = 20;
    static final String NEXT = "next", PERIOD = "period", SOLIDS = "solids", SLUDGE = "sludge";
    /** What one pressing spends: a quarter of a laser over a base cycle (#2606, Act 9 draws the laser grid). */
    static final long PRESS_FE = (long) CYCLE_TICKS * LaserPower.LASER_FE_PER_TICK / 4;
    /** The charge the valve holds: four pressings. */
    static final long CHARGE_FE = 4 * PRESS_FE;
    static final Reclaimer INSTANCE = new Reclaimer();

    private Reclaimer() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            FormedBeams.accept(ID, CHARGE_FE);   // laser power at the valve (#2606)
        }
    }

    /** What stopped (or didn't stop) a pressing: the panel's state reads the same. */
    enum Step { PRESSED, NO_PRODUCT, SHORT, OUTLET_FULL, NO_BEAM }

    record Cycle(int sewage, int pressed, Step step) {}

    /** Read at rest while a player looks (cue/Tell, #2624): the tank shows its solids against what it holds, as a click shows. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (!TANK.equals(part)) return null;
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, solids(m) / Math.max(1f, loadCap(m)), new ItemStack(Items.BONE_MEAL)));
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!TANK.equals(part) || !stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel)) return ItemInteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp)
            Cue.glance(sp, hit.getBlockPos(), Cue.Gauge.FILL, solids(m) / Math.max(1f, loadCap(m)), new ItemStack(Items.BONE_MEAL));
        return ItemInteractionResult.CONSUME;
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        ReclaimerDrives.tick(m);
        long now = level.getGameTime();
        if (!WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) {
            if (Math.floorMod(now + m.controllerPos().asLong(), CHECK_TICKS) == 0) ReclaimWork.refresh(m);
            return;
        }
        UpgradeStats ups = MachinePanels.upgrades(m).stats();
        int period = ups.ticks(CYCLE_TICKS);
        m.data().putLong(NEXT, now + period);
        m.data().putInt(PERIOD, period);
        if (MachineSettings.running(m)) cycle(m,level,PanelControl.modular(m)?ReclaimerDrives.width(m):ups.jobs());
        else {
            // Only water reserved by an earlier paid intake can leave while stopped.
            var job = new ReclaimWork(m);
            job.settle();
            if (job.retried > 0) job.commit(new Cycle(0, 0, Step.SHORT),
                    ReclaimerSpec.of(m.definition()).product(MachineSettings.get(m, ReclaimerPanel.PRESS_SETTING)));
            else ReclaimWork.refresh(m);
        }
        m.changed();
    }

    /** One cycle: draw the inlet into the drum and the tank, then press up to {@code jobs} products into the outlet. */
    static Cycle cycle(FormedMachine m, ServerLevel level, int jobs) {
        ReclaimerSpec spec = ReclaimerSpec.of(m.definition());
        var job = new ReclaimWork(m);
        job.settle();
        boolean framed=PanelControl.modular(m);
        int width=framed?Math.min(Math.max(1,jobs),ReclaimerDrives.width(m)):Math.max(1,jobs);
        var drives=ReclaimerDrives.at(m,width);
        if (!framed || ReclaimerDrives.due(m) && drives.drum().take(m))
            intake(m, level, spec, job);
        int sewage = job.sewage;
        if (OrderBook.enabled(m)) {
            // Settling is independent of a press order. A removed panel must never start manual pressing.
            job.commit(new Cycle(sewage, 0, Step.SHORT), spec.product(MachineSettings.get(m, ReclaimerPanel.PRESS_SETTING)));
            OrderBook.run(m,1);
            return new Cycle(sewage,0,Step.SHORT);
        }
        return press(m,level,spec.product(MachineSettings.get(m, ReclaimerPanel.PRESS_SETTING)),
                drives,width,sewage,job);
    }

    @Override public QueuedProcessor.Line production(FormedMachine m) { return new PressLine(m); }

    /** One press stroke per deadline. Its physical width, beam reserve and the order
     * budget all bound delivery. The drum is never drawn a second time by an order. */
    private record PressLine(FormedMachine m) implements QueuedProcessor.Line {
        @Override public String unit() { return "pressings"; }
        @Override public int plans() { return ReclaimerPanel.PRESS_SETTING.options(); }
        @Override public int selected() { return MachineSettings.get(m,ReclaimerPanel.PRESS_SETTING); }
        @Override public boolean filters() { return false; }
        @Override public Component name(int plan) {
            return Component.translatable(ReclaimerPanel.PRESS_SETTING.key()+"."+plan);
        }
        @Override public QueuedProcessor.Pass pass(int plan,ItemStack filter,int budget,int target,boolean execute) {
            if (plan<0 || plan>=plans() || !filter.isEmpty()) return QueuedProcessor.Pass.stop(Status.RECIPE);
            var p=ReclaimerSpec.of(m.definition()).product(plan);
            if (!p.present()) return QueuedProcessor.Pass.stop(Status.RECIPE);
            if (!(m.level() instanceof ServerLevel level) || !MachineSettings.running(m))
                return QueuedProcessor.Pass.stop(Status.PAUSED);
            int width=ReclaimerDrives.width(m);
            int limit=Math.min(width,budget);
            var outlet=items(m,level,OUTLET);
            if (outlet==null) return QueuedProcessor.Pass.stop(Status.FULL);
            var item=new ItemStack(p.item());
            if (target>0) {
                int wanted=target;
                for (int i=0;i<outlet.getSlots() && wanted>0;i++) {
                    var held=outlet.getStackInSlot(i);
                    if (ItemStack.isSameItemSameComponents(held,item)) wanted-=held.getCount();
                }
                if (wanted<=0) return QueuedProcessor.Pass.stop(Status.STOCKED);
                limit=Math.min(limit,wanted);
            }
            if (limit<=0) return QueuedProcessor.Pass.stop(Status.WAITING);
            if (ReclaimerReserve.balance(m)<p.solids() || sludge(m)<p.sludge())
                return QueuedProcessor.Pass.stop(Status.INPUT);
            if (charge(m)<PRESS_FE) return QueuedProcessor.Pass.stop(Status.POWER);
            if (!ItemHandlerHelper.insertItemStacked(outlet,item,true).isEmpty())
                return QueuedProcessor.Pass.stop(Status.FULL);
            // Demand must be visible before the loaded shaft has completed its turn.
            if (!execute) return QueuedProcessor.Pass.ready(1);
            var stroke=press(m,level,p,ReclaimerDrives.at(m,width),limit,0,
                    new ReclaimWork(m));
            if (stroke.pressed()>0) return QueuedProcessor.Pass.ready(stroke.pressed());
            return QueuedProcessor.Pass.stop(switch (stroke.step()) {
                case OUTLET_FULL -> Status.FULL;
                case NO_PRODUCT -> Status.RECIPE;
                default -> Status.POWER;
            });
        }
    }

    private static Cycle press(FormedMachine m,ServerLevel level,ReclaimerSpec.Product p,ReclaimerDrives drives,
                               int width,int sewage,ReclaimWork job) {
        boolean framed=PanelControl.modular(m);
        if (!p.present()) {
            var result = new Cycle(sewage, 0, Step.NO_PRODUCT);
            job.commit(result, p);
            return done(m, level, result);
        }
        IItemHandler outlet = items(m, level, OUTLET);
        int pressed = 0;
        Step step = Step.SHORT;
        while (pressed<width && ReclaimerReserve.balance(m)>=p.solids() && sludge(m)>=p.sludge()) {
            if (!(m instanceof BlockEntity be) || !BeamCharge.covers(be, PRESS_FE)) {
                step = Step.NO_BEAM;
                break;
            }
            if (outlet == null || !ItemHandlerHelper.insertItemStacked(outlet, new ItemStack(p.item()), true).isEmpty()) {
                step = Step.OUTLET_FULL;
                break;
            }
            double stroke=framed && pressed==0 ? m.data().getDouble(drives.press().key()) : 0;
            if (framed && pressed==0 && !drives.press().take(m)) break;
            long paid=BeamCharge.drain(be,PRESS_FE);
            if (paid!=PRESS_FE || !ItemHandlerHelper.insertItemStacked(outlet,new ItemStack(p.item()),false).isEmpty()) {
                BeamCharge.fill(be,paid,CHARGE_FE);
                if (stroke>0 && Double.isFinite(stroke)) m.data().putDouble(drives.press().key(),stroke);
                step=paid==PRESS_FE?Step.OUTLET_FULL:Step.NO_BEAM;
                break;
            }
            job.output.add(new ItemStack(p.item()));
            ReclaimerReserve.spend(m,p.solids());
            consumeSludge(m, p.sludge());
            pressed++;
        }
        if (pressed > 0) step = Step.PRESSED;
        var result = new Cycle(sewage, pressed, step);
        job.commit(result, p);
        return done(m, level, result);
    }

    private static Cycle done(FormedMachine m, ServerLevel level, Cycle c) {
        if (c.pressed() > 0) {
            MachineRecord.add(m, c.pressed());
            level.playSound(null, m.controllerPos(), SoundEvents.COMPOSTER_FILL_SUCCESS, SoundSource.BLOCKS, 0.6f, 0.8f);
        }
        m.changed();
        return c;
    }

    /** Draws the inlet into the drum up to its load; sewage only while the tank takes its water. How much sewage went. */
    static int intake(FormedMachine m, ServerLevel level, ReclaimerSpec spec) {
        var job = new ReclaimWork(m);
        job.settle();
        intake(m, level, spec, job);
        job.commit(new Cycle(job.sewage, 0, Step.SHORT),
                spec.product(MachineSettings.get(m, ReclaimerPanel.PRESS_SETTING)));
        return job.sewage;
    }

    private static void intake(FormedMachine m, ServerLevel level, ReclaimerSpec spec, ReclaimWork job) {
        IItemHandler inlet = items(m, level, INLET);
        if (inlet == null) return;
        for (int slot = 0; slot < inlet.getSlots(); slot++) {
            var in = inlet.getStackInSlot(slot);
            switch (spec.kind(in)) {
                case SEWAGE -> {
                    var water = new FluidStack(spec.water(), spec.waterPerSewage());
                    int max = in.getCount();
                    for (int i = 0; i < max && ReclaimerReserve.balance(m) + 1 <= job.cap; i++) {
                        var next = inlet.getStackInSlot(slot);
                        if (spec.kind(next) != ReclaimerSpec.Kind.SEWAGE || !job.canSettle(water)) break;
                        if (job.take(level, inlet, slot, next, 1).isEmpty()) break;
                        ReclaimerReserve.add(m, 1);
                        job.wet(water);
                    }
                }
                case SCRAPS -> {
                    double value = ReclaimerSpec.solids(in);
                    if (!(value > 0) || !Double.isFinite(value) || !ReclaimerReserve.acceptsLot(m)) continue;
                    int n = Math.min(in.getCount(), (int) Math.floor((job.cap - ReclaimerReserve.balance(m)) / value));
                    var removed = job.take(level, inlet, slot, in, n);
                    if (removed.isEmpty()) continue;
                    ReclaimerReserve.saveRaw(m, removed, value);
                    job.scraps += removed.getCount();
                }
                case SLUDGE -> {
                    int n = Math.min(in.getCount(), Math.max(0, job.cap - sludge(m)));
                    if (n <= 0) continue;
                    var removed = job.take(level, inlet, slot, in, n);
                    if (removed.isEmpty()) continue;
                    storeSludge(m, removed);
                    job.addedSludge += removed.getCount();
                }
                case NONE -> {}
            }
        }
    }

    /** The laser charge the valve holds, FE (0 off a block entity). */
    static long charge(FormedMachine m) { return m instanceof BlockEntity be ? BeamCharge.get(be) : 0L; }

    static float solids(FormedMachine m) { return (float)ReclaimerReserve.balance(m); }

    static final String SLUDGE_STACKS = "reclaimer_sludge_stacks";

    static int sludge(FormedMachine m) {
        int total = Math.max(0, m.data().getInt(SLUDGE));
        ListTag stacks = m.data().getList(SLUDGE_STACKS, Tag.TAG_COMPOUND);
        for (int i = 0; i < stacks.size(); i++)
            total += ItemStack.parseOptional(m.level().registryAccess(), stacks.getCompound(i)).getCount();
        return total;
    }

    private static void storeSludge(FormedMachine m, ItemStack stack) {
        if (stack.isEmpty()) return;
        ListTag stacks = m.data().getList(SLUDGE_STACKS, Tag.TAG_COMPOUND).copy();
        stacks.add(stack.save(m.level().registryAccess()));
        m.data().put(SLUDGE_STACKS, stacks);
    }

    private static void consumeSludge(FormedMachine m, int count) {
        int legacy = Math.max(0, m.data().getInt(SLUDGE));
        int fromLegacy = Math.min(legacy, count);
        m.data().putInt(SLUDGE, legacy - fromLegacy);
        count -= fromLegacy;
        ListTag stacks = m.data().getList(SLUDGE_STACKS, Tag.TAG_COMPOUND);
        ListTag remaining = new ListTag();
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = ItemStack.parseOptional(m.level().registryAccess(), stacks.getCompound(i));
            int used = Math.min(count, stack.getCount());
            stack.shrink(used);
            count -= used;
            if (!stack.isEmpty()) remaining.add(stack.save(m.level().registryAccess()));
            else if (used == 0) remaining.add(stacks.getCompound(i).copy());
        }
        m.data().put(SLUDGE_STACKS, remaining);
    }

    /** The solids the drum holds: the spec's load times the capacity upgrades. */
    static int loadCap(FormedMachine m) { return MachinePanels.upgrades(m).stats().scaled(ReclaimerSpec.of(m.definition()).load()); }

    static Optional<BlockPos> cell(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos);
    }

    @Nullable
    static IFluidHandler water(FormedMachine m, Level level) {
        return cell(m, WATER).map(p -> KeptStores.access(m,Capabilities.FluidHandler.BLOCK,p)).orElse(null);
    }

    @Nullable
    static IItemHandler items(FormedMachine m, Level level, String part) {
        return cell(m, part).map(p -> KeptStores.access(m,Capabilities.ItemHandler.BLOCK,p)).orElse(null);
    }

    @Override
    public void formed(FormedMachine m) {
        m.data().putLong(NEXT, m.level().getGameTime() + CYCLE_TICKS);
        m.data().putInt(PERIOD, CYCLE_TICKS);
    }

    @Override public int maxPanelLanes() { return 4; }
    @Override public void unloaded(FormedMachine m) {
        if (PanelControl.modular(m)) ReclaimerDrives.at(m,1).release(m);
    }

    /** Return unspent components, settled matter and the remaining laser charge. */
    @Override
    public void unforming(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        unloaded(m);
        ReclaimerReserve.release(m,level);
        ListTag stacks = m.data().getList(SLUDGE_STACKS, Tag.TAG_COMPOUND).copy();
        m.data().remove(SLUDGE_STACKS);
        m.changed();
        var at = m.controllerPos();
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = ItemStack.parseOptional(level.registryAccess(), stacks.getCompound(i));
            if (!stack.isEmpty())
                Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, stack);
        }
    }

    // ---- Panel and plate (ReclaimerPanel) -----------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return ReclaimerPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) {
        var issue=ReclaimerDrives.issue(m);
        if (issue!=null) return issue;
        return OrderBook.enabled(m)?OrderBook.state(m):ReclaimerPanel.state(m);
    }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return ReclaimerPanel.flow(m); }

    @Override
    public List<MachineSettings.Def> settings() { return ReclaimerPanel.SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return Optional.empty(); }   // it settles and presses on its own

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return ReclaimerPanel.act(m, player, action);
    }
}
