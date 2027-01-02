package com.cybersicilian.exile_core.power.digester;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;

import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.Level;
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
 * The formed biogas digester (#2356, docs/multiblocks.md § Mekanism and Industrial Foregoing, formed): Act 4, the Mill
 * era. Its verb: rot manure, scraps and sludge into methane, a gas held as a fluid, for burners and engines. A sealed
 * iron tank, 3x3 and 4 high ({@code exile/multiblocks/biogas_digester.json}), whose three working parts are kept real
 * blocks, so hoppers, funnels and pipes reach them with no code of the digester's:
 *
 * <ul>
 *   <li><b>Feed hatch</b> (a barrel on the roof): put night soil, rot or anything that composts in it.</li>
 *   <li><b>Gas dome</b> (a Create fluid tank on the roof): the methane collects in it; pipes draw it off.</li>
 *   <li><b>Sludge outlet</b> (a barrel at the foot): the digested sludge leaves as bone meal.</li>
 *   <li><b>Tank</b> (the iron shell): an empty hand reads the load. <b>Valve</b> (front, eye height, the controller):
 *       the plate, load, gas and the next digestion; it opens the panel ({@link DigesterPanel}).</li>
 * </ul>
 * Every {@link #CYCLE_TICKS} (shortened by speed upgrades) the tank draws feed from the hatch up to its load
 * ({@link #LOAD} units times the capacity upgrades), then digests a unit (more with jobs upgrades) into gas in the dome
 * and sludge, as {@link DigesterFeed} says. A full dome or a full outlet stops it. Without ChemLib's methane it makes
 * nothing. A cold tank digests slower ({@link #warmth}). Unformed, the hatch, dome and outlet stand as they were with
 * what they hold, and the load in the tank comes out as rot.
 */
public final class BiogasDigester implements FormedBehaviour, MachinePanelSource {
    @Override public boolean acceptsFeed(FormedMachine machine,ItemStack stack) {
        return DigesterFeed.value(stack)>0;
    }


    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "biogas_digester");
    static final String HATCH = "hatch", DOME = "dome", OUTLET = "outlet", TANK = "tank", VALVE = "valve";
    /** Base ticks between digestions: twenty seconds, before upgrades. */
    static final int CYCLE_TICKS = 400;
    static final int CHECK_TICKS = 20;
    /** Units of feed the tank holds, before capacity upgrades. */
    static final int LOAD = 64;
    static final String NEXT = "next", PERIOD = "period", LOAD_TAG = "load", SLUDGE = "sludge";
    /** Digestion is at full pace from this warm (°C), and at a tenth from {@link #COLD_C} down (mesophilic, #2600). */
    static final double WARM_C = 30, COLD_C = 5;
    static final BiogasDigester INSTANCE = new BiogasDigester();

    private BiogasDigester() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) { FormBehaviours.register(ID, INSTANCE); }
    }

    /** What stopped (or didn't stop) a digestion: the panel's State reads the same. */
    enum Step { DIGESTED, HELD, NO_GAS, NO_FEED, DOME_FULL, OUTLET_FULL }

    /** Read at rest while a player looks (cue/Tell, #2624): the tank shows its fill dial, as a click shows. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (!TANK.equals(part)) return null;
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, load(m) / Math.max(1f, loadCap(m)), new ItemStack(ExileFood.ROT.get())));
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!TANK.equals(part) || !stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel)) return ItemInteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp)
            Cue.glance(sp, hit.getBlockPos(), Cue.Gauge.FILL, load(m) / Math.max(1f, loadCap(m)), new ItemStack(ExileFood.ROT.get()));
        return ItemInteractionResult.CONSUME;
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (!WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) {
            DigesterWork.refresh(m, level);
            return;
        }
        UpgradeStats ups = MachinePanels.upgrades(m).stats();
        int vessels = Bays.count(m);
        int warm = m.data().getInt("warm_vessels");
        int period = Math.round(ups.ticks(CYCLE_TICKS) / (float) warmth(level, m.controllerPos()));
        m.data().putLong(NEXT, now + period);
        m.data().putInt(PERIOD, period);
        if (MachineSettings.running(m)) {
            m.data().putInt("warm_vessels", Math.min(vessels, warm + 1));
            if (warm >= vessels) cycle(m, level, ups.jobs() * (1 + vessels));
            else DigesterWork.report(m, level, "warming", 0, 0, 0);
        } else {
            if (warm > vessels) m.data().putInt("warm_vessels", vessels);
            DigesterWork.report(m, level, "held", 0, 0, 0);
        }
        m.changed();
    }

    /** One digestion: draw feed from the hatch, then digest up to {@code jobs} units into the dome and the outlet. */
    static Step cycle(FormedMachine m, ServerLevel level, int jobs) {
        if (!MachineSettings.running(m)) {
            DigesterWork.report(m, level, "held", 0, 0, 0);
            return Step.HELD;
        }
        var flow = new ProcessWork.Operation();
        var spec = DigesterFeed.Spec.of(ID);
        // Unload previously paid solids even if the hatch or dome is now unavailable.
        emptySludge(m, level, spec, flow.output());
        Step result = admission(m, spec);
        int accepted = 0, completed = 0;
        if (result == null) {
            intake(m, level, flow.input());
            int limit = Math.min((int) Math.floor(load(m)), Math.max(1, jobs));
            result = limit > 0 ? Step.DOME_FULL : Step.NO_FEED;
            if (limit > 0) {
                int per = spec.gasPerUnit();
                int credit = DigesterWork.delivered(m, spec);
                var gas = spec.gas(1).orElse(FluidStack.EMPTY);
                var dome = dome(m, level);
                int amount = DigesterWork.quote(dome, gas, limit, per, credit);
                if (amount > 0 && dome != null) {
                    accepted = Math.clamp(dome.fill(gas.copyWithAmount(amount), IFluidHandler.FluidAction.EXECUTE), 0, amount);
                    if (accepted > 0) {
                        flow.output().fluid(gas, accepted);
                        long total = (long) accepted + credit;
                        completed = (int) (total / per);
                        m.data().putInt("gas_delivered", (int) (total % per));
                    }
                }
            }
        }
        if (completed > 0) {
            m.data().putFloat(LOAD_TAG, load(m) - completed);
            m.data().putFloat(SLUDGE, m.data().getFloat(SLUDGE) + completed);
            emptySludge(m, level, spec, flow.output());
            MachineRecord.add(m, completed);
            level.playSound(null, m.controllerPos(), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.5f, 0.7f);
            result = Step.DIGESTED;
        }
        int solids = flow.output().view().stream().mapToInt(ProcessWork.Goods::units).sum();
        flow.publish(m, Math.clamp(m.data().getInt(PERIOD), 20, 100), ProcessWork.Destination.CHUTE);
        DigesterWork.report(m, level, result.name().toLowerCase(java.util.Locale.ROOT), accepted, completed, solids);
        return result;
    }

    /** A cycle can always discharge its old solids. New feed needs real headroom. */
    @Nullable
    static Step admission(FormedMachine m, DigesterFeed.Spec spec) {
        if (!MachineSettings.running(m)) return Step.HELD;
        if (m.data().getFloat(SLUDGE) >= 2L * spec.unitsPerSludge()) return Step.OUTLET_FULL;
        if (spec.gas(1).isEmpty()) return Step.NO_GAS;
        if (!DigesterWork.room(m, spec)) return Step.DOME_FULL;
        return null;
    }

    /** Draws feed from the hatch until the load is full; anything that won't rot stays in the hatch. */
    static void intake(FormedMachine m, ServerLevel level) {
        if (admission(m, DigesterFeed.Spec.of(ID)) != null) return;
        var flow=new ProcessWork.Operation();
        intake(m,level,flow.input());
        flow.publish(m,36,ProcessWork.Destination.EFFECT);
    }

    private static void intake(FormedMachine m,ServerLevel level,ProcessWork.Batch fed) {
        IItemHandler hatch = items(m, level, HATCH);
        if (hatch == null) return;
        float cap = loadCap(m), load = load(m);
        if (load >= cap) return;  // digest surplus after a vessel is removed
        for (int slot = 0; slot < hatch.getSlots() && load < cap; slot++) {
            ItemStack in = hatch.getStackInSlot(slot);
            float v = DigesterFeed.value(in);
            if (v <= 0) continue;
            int n = fitting(in.getCount(), cap, load, v);
            if (n == 0) continue;
            var quoted = in.copyWithCount(1);
            ItemStack took = hatch.extractItem(slot, n, false);
            if (took.isEmpty()) continue;
            if (!ItemStack.isSameItemSameComponents(quoted, took) || took.getCount() > n) {
                var refused = ItemHandlerHelper.insertItemStacked(hatch, took.copy(), false);
                if (!refused.isEmpty()) {
                    var at = cell(m, HATCH).orElse(m.controllerPos());
                    Containers.dropItemStack(level, at.getX() + .5, at.getY() + 1, at.getZ() + .5, refused);
                }
                break;
            }
            fed.add(took);
            load += took.getCount() * v;
        }
        if (load != load(m)) {
            m.data().putFloat(LOAD_TAG, load);
            m.changed();
        }
    }

    /** Admit whole items only. Never round a fractional space up and discard the excess feed. */
    static int fitting(int count, float cap, float load, float value) {
        if (!(value > 0) || !Float.isFinite(value) || !(load < cap) || count <= 0) return 0;
        int n = Math.min(count, (int) Math.ceil((cap - load) / value));
        return n > 0 && load + n * value > cap ? n - 1 : n;
    }

    /** Feeds {@code stack} straight into the tank (the panel's put); how many went in. */
    static int feed(FormedMachine m, ItemStack stack) {
        float v = DigesterFeed.value(stack), cap = loadCap(m), load = load(m);
        if (v <= 0 || load >= cap) return 0;
        int n = fitting(stack.getCount(), cap, load, v);
        if (n == 0) return 0;
        if (admission(m, DigesterFeed.Spec.of(ID)) != null) return 0;
        MachineActivity.emit(m, "digester_feed", 36, null, m.controllerPos(), stack, n, -1, 0);
        var paid=new ProcessWork.Batch().add(stack,n);
        stack.shrink(n);
        m.data().putFloat(LOAD_TAG, load+n*v);
        ProcessWork.commit(m,36,paid,new ProcessWork.Batch(),ProcessWork.Destination.EFFECT);
        m.changed();
        return n;
    }

    /** Move whole sludge items only after the outlet accepts each one. */
    private static void emptySludge(FormedMachine m, ServerLevel level, DigesterFeed.Spec spec, ProcessWork.Batch paid) {
        IItemHandler outlet = items(m, level, OUTLET);
        float sludge = m.data().getFloat(SLUDGE);
        while (sludge >= spec.unitsPerSludge() && outlet != null) {
            if (!ItemHandlerHelper.insertItemStacked(outlet, new ItemStack(spec.sludge()), false).isEmpty()) break;
            paid.add(new ItemStack(spec.sludge()));
            sludge -= spec.unitsPerSludge();
        }
        m.data().putFloat(SLUDGE, sludge);
    }

    static float load(FormedMachine m) { return m.data().getFloat(LOAD_TAG); }

    /**
     * How fast the tank digests at its temperature (#2600): the room around the valve, or outdoors under open sky
     * ({@link RoomClimates#nearby}). Full pace at {@link #WARM_C} and above, slowing to a tenth at {@link #COLD_C} and
     * below: a tank in a heated room or a warm climate works, one out in the snow barely does.
     */
    static double warmth(ServerLevel level, BlockPos valve) {
        return warmth(RoomClimates.nearby(level, valve, level.canSeeSky(valve.above())).tempC());
    }

    /** {@link #warmth(ServerLevel, BlockPos)} at {@code celsius}: 0.1 to 1. */
    static double warmth(double celsius) {
        return Math.clamp((celsius - COLD_C) / (WARM_C - COLD_C), 0.1, 1.0);
    }

    /** What the tank holds: {@link #LOAD} units times the capacity upgrades. */
    static int loadCap(FormedMachine m) { return MachinePanels.upgrades(m).stats().scaled(LOAD * (1 + Bays.count(m))); }

    static Optional<BlockPos> cell(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos);
    }

    @Nullable
    static IFluidHandler dome(FormedMachine m, Level level) {
        return cell(m, DOME).map(p -> KeptStores.access(m,Capabilities.FluidHandler.BLOCK,p)).orElse(null);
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

    /** The undigested load comes out as rot, a whole item a unit, at the valve (#2600); a fraction of a unit is lost. */
    @Override
    public void unforming(FormedMachine m) {
        int units = Math.max(0,(int)Math.floor(load(m))-(m.data().getInt("gas_delivered")>0?1:0));
        m.data().remove("gas_delivered");
        m.data().putFloat(LOAD_TAG, 0);
        // The outlet may have been blocked after digestion; recover whole earned residue.
        DigesterFeed.Spec spec = DigesterFeed.Spec.of(ID);
        int residue = Math.max(0, (int) Math.floor(m.data().getFloat(SLUDGE) / spec.unitsPerSludge()));
        m.data().putFloat(SLUDGE, 0);
        BlockPos at = m.controllerPos();
        int residueStack = Math.max(1, new ItemStack(spec.sludge()).getMaxStackSize());
        for (int left = residue; left > 0; ) {
            ItemStack sludge = new ItemStack(spec.sludge(), Math.min(left, residueStack));
            left -= sludge.getCount();
            Containers.dropItemStack(m.level(), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, sludge);
        }
        int max = new ItemStack(ExileFood.ROT.get()).getMaxStackSize();
        for (int left = units; left > 0; ) {
            ItemStack rot = new ItemStack(ExileFood.ROT.get(), Math.min(left, max));
            left -= rot.getCount();
            Containers.dropItemStack(m.level(), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, rot);
        }
    }

    // ---- Panel and plate (DigesterPanel) ------------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return DigesterPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return DigesterPanel.state(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return DigesterPanel.flow(m); }

    @Override
    public List<MachineSettings.Def> settings() { return DigesterPanel.SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return Optional.empty(); }   // it rots on its own

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return DigesterPanel.act(m, player, action);
    }
}
