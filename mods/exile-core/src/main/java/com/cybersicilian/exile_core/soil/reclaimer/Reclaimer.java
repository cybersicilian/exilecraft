package com.cybersicilian.exile_core.soil.reclaimer;

import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.FormedBeams;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * the inlet, tank and outlet stand as they were with what they hold; the drum's solids and sludge are lost.
 */
public final class Reclaimer implements FormedBehaviour, MachinePanelSource {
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
        long now = level.getGameTime();
        if (!WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) return;
        UpgradeStats ups = MachinePanels.upgrades(m).stats();
        int period = ups.ticks(CYCLE_TICKS);
        m.data().putLong(NEXT, now + period);
        m.data().putInt(PERIOD, period);
        if (MachineSettings.running(m)) cycle(m, level, ups.jobs());
        m.changed();
    }

    /** One cycle: draw the inlet into the drum and the tank, then press up to {@code jobs} products into the outlet. */
    static Cycle cycle(FormedMachine m, ServerLevel level, int jobs) {
        ReclaimerSpec spec = ReclaimerSpec.of(m.definition());
        var input=new ProcessWork.Batch();
        var output=new ProcessWork.Batch();
        int sewage = intake(m, level, spec,input,output);
        ReclaimerSpec.Product p = spec.product(MachineSettings.get(m, ReclaimerPanel.PRESS_SETTING));
        if (!p.present()) {
            if (!input.view().isEmpty()) ProcessWork.commit(m,m.data().getInt(PERIOD),input,output);
            return done(m, level, new Cycle(sewage, 0, Step.NO_PRODUCT));
        }
        IItemHandler outlet = items(m, level, OUTLET);
        int pressed = 0;
        Step step = Step.SHORT;
        while (pressed < Math.max(1, jobs) && solids(m) >= p.solids() && sludge(m) >= p.sludge()) {
            if (!(m instanceof BlockEntity be) || !BeamCharge.covers(be, PRESS_FE)) {
                step = Step.NO_BEAM;
                break;
            }
            if (outlet == null || !ItemHandlerHelper.insertItemStacked(outlet, new ItemStack(p.item()), true).isEmpty()) {
                step = Step.OUTLET_FULL;
                break;
            }
            if (!ItemHandlerHelper.insertItemStacked(outlet, new ItemStack(p.item()), false).isEmpty()) {
                step=Step.OUTLET_FULL;
                break;
            }
            output.add(new ItemStack(p.item()));
            BeamCharge.drain(be, PRESS_FE);
            m.data().putFloat(SOLIDS, solids(m) - p.solids());
            m.data().putInt(SLUDGE, sludge(m) - p.sludge());
            pressed++;
        }
        if (pressed > 0) step = Step.PRESSED;
        if (pressed>0 || !input.view().isEmpty()) ProcessWork.commit(m,m.data().getInt(PERIOD),input,output,ProcessWork.Destination.CHUTE);
        return done(m, level, new Cycle(sewage, pressed, step));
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
        return intake(m,level,spec,new ProcessWork.Batch(),new ProcessWork.Batch());
    }

    private static int intake(FormedMachine m,ServerLevel level,ReclaimerSpec spec,
                              ProcessWork.Batch input,ProcessWork.Batch output) {
        IItemHandler inlet = items(m, level, INLET);
        if (inlet == null) return 0;
        IFluidHandler tank = water(m, level);
        float cap = loadCap(m);
        int sewage = 0;
        for (int slot = 0; slot < inlet.getSlots(); slot++) {
            ItemStack in = inlet.getStackInSlot(slot);
            switch (spec.kind(in)) {
                case SEWAGE -> {
                    FluidStack w = new FluidStack(spec.water(), spec.waterPerSewage());
                    while (solids(m) + 1 <= cap && !inlet.getStackInSlot(slot).isEmpty()) {
                        if (w.getAmount() > 0 && (tank == null || tank.fill(w.copy(), IFluidHandler.FluidAction.SIMULATE) < w.getAmount())) break;
                        var removed=inlet.extractItem(slot,1,false);
                        if (removed.isEmpty()) break;
                        input.add(removed);
                        if (w.getAmount()>0) output.fluid(w,tank.fill(w.copy(),IFluidHandler.FluidAction.EXECUTE));
                        m.data().putFloat(SOLIDS, solids(m) + 1);
                        sewage++;
                    }
                }
                case SCRAPS -> {
                    float v = ReclaimerSpec.solids(in);
                    int n = Math.min(in.getCount(), (int) Math.floor((cap - solids(m)) / v));
                    if (n <= 0) continue;
                    var removed=inlet.extractItem(slot,n,false);
                    input.add(removed);
                    int took=removed.getCount();
                    m.data().putFloat(SOLIDS, solids(m) + took * v);
                }
                case SLUDGE -> {
                    int n = Math.min(in.getCount(), Math.max(0, spec.load() - sludge(m)));
                    if (n <= 0) continue;
                    var removed=inlet.extractItem(slot,n,false);
                    input.add(removed);
                    m.data().putInt(SLUDGE, sludge(m) + removed.getCount());
                }
                case NONE -> {}
            }
        }
        return sewage;
    }

    /** The laser charge the valve holds, FE (0 off a block entity). */
    static long charge(FormedMachine m) { return m instanceof BlockEntity be ? BeamCharge.get(be) : 0L; }

    static float solids(FormedMachine m) { return m.data().getFloat(SOLIDS); }

    static int sludge(FormedMachine m) { return m.data().getInt(SLUDGE); }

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

    // ---- Panel and plate (ReclaimerPanel) -----------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return ReclaimerPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return ReclaimerPanel.state(m); }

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
