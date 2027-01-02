package com.cybersicilian.exile_core.geo.bore;

import com.cybersicilian.exile_core.multiblock.form.MeteredOutlet;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.FormedBeams;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.PanelControl;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import com.cybersicilian.exile_core.multiblock.form.QueuedProcessor;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.progress.Acts;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The formed Deep Bore (#2347, docs/multiblocks.md § Mekanism and Industrial Foregoing, formed): Act 7, the laser's
 * first job (docs/progression/design-calls-laser-power.md). Its verb: tune the spoil by lens. A bore tower
 * ({@code exile/multiblocks/deep_bore.json}) whose roof holds the <b>laser port</b> (the controller): an Enderic Laser
 * aimed at it fills the bore's beam charge ({@link FormedBeams}, {@link BeamCharge}); nothing else powers it.
 *
 * <ul>
 *   <li><b>Lens</b> (the glass in the beam's path): set a sample or cut gem, then take it out with an empty hand. The
 *       lens picks the ore family, or a fluid ({@link BoreSpec}).</li>
 *   <li><b>Spoil</b> (a kept barrel) and <b>well</b> (a kept Create fluid tank) at the foot: what comes up.</li>
 *   <li><b>Plate</b> (front): the charge, the spoil and the next cut; the panel ({@link BorePanel}).</li>
 * </ul>
 * Every {@link #CYCLE_TICKS} (shortened by speed upgrades) a cut spends {@link #CUT_FE} of the charge and brings up
 * one roll (more with jobs upgrades): the lens's ore on the configured share of rolls, rubble on the rest; a fluid lens brings up
 * its fluid instead. Mixed and lower than Oritech's deep drill (Act 8), which stays the best. A full barrel or tank
 * stops it. Unformed, the barrel and tank stand as they were; the lens drops.
 */
public final class DeepBore implements FormedBehaviour, MachinePanelSource, QueuedProcessor {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "deep_bore");
    static final String PORT = "port", LENS = "lens", SPOIL = "spoil", WELL = "well", PLATE = "plate";
    /** Base ticks between cuts: two seconds, before upgrades. */
    static final int CYCLE_TICKS = 40;
    static final int CHECK_TICKS = 5;
    /** FE a cut draws: 32 ticks of direct stock beam, leaving eight ticks of headroom. */
    static final long CUT_FE = 32L * LaserPower.STOCK_LASER_FE_PER_TICK;
    /** The charge the port holds: two cuts. */
    static final long CHARGE_FE = 2 * CUT_FE;
    static final String NEXT = "next", PERIOD = "period", LENS_TAG = "lens";
    static final DeepBore INSTANCE = new DeepBore();

    private DeepBore() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            FormedBeams.accept(ID, CHARGE_FE);
        }
    }

    enum Step { CUT, NO_BEAM, SPOIL_FULL, WELL_FULL }

    record Cut(int items, int mb, Step step) {}

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!LENS.equals(part)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        BoreSpec spec = BoreSpec.of(m.definition());
        ItemStack held = lens(m);
        if (stack.isEmpty()) {
            if (held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            setLens(m, ItemStack.EMPTY);
            if (player instanceof ServerPlayer sp) MachinePanels.give(sp, held);
            return ItemInteractionResult.CONSUME;
        }
        var selected = spec.lens(stack);
        if (selected.isEmpty()) {
            if (player instanceof ServerPlayer sp) Cue.no(sp, hit.getBlockPos(), Why.WRONG_TOOL, stack);
            return ItemInteractionResult.CONSUME;
        }
        // Only the initial fitting needs an operator. Gem lenses keep their own progression.
        if (selected.get().isSample(stack)) {
            if (!(player instanceof ServerPlayer sp) || sp instanceof FakePlayer) return ItemInteractionResult.FAIL;
            int act = MultiblockTable.INSTANCE.get(m.definition()).orElseThrow().act();
            if (Acts.of(sp) < act) {
                sp.displayClientMessage(Component.translatable("exile_core.catalysis.act", act), true);
                return ItemInteractionResult.CONSUME;
            }
        }
        setLens(m, stack.split(1));
        if (!held.isEmpty() && player instanceof ServerPlayer sp) MachinePanels.give(sp, held);
        level.playSound(null, hit.getBlockPos(), SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.8f, 1.2f);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    public boolean ticks() { return true; }

    @Override public QueuedProcessor.Line production(FormedMachine m) {
        return new BoreOrders(m);
    }

    @Override public int maxPanelLanes() { return (int) (CHARGE_FE / CUT_FE); }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (!WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) {
            if (Math.floorMod(now + m.controllerPos().asLong(), CHECK_TICKS) == 0) BoreWork.refresh(m);
            return;
        }
        UpgradeStats ups = MachinePanels.upgrades(m).stats();
        int period = ups.ticks(CYCLE_TICKS);
        m.data().putLong(NEXT, now + period);
        m.data().putInt(PERIOD, period);
        if (!MachineSettings.running(m)) BoreWork.stopped(m, "held");
        else if (BoreWork.release(m)) {
            m.changed();
            return;
        } else if (OrderBook.enabled(m)) {
            OrderBook.run(m);
            var q = MachineActivity.state(m.data());
            if ((!q.contains("start") || q.getLong("start") != now)
                    && (!q.contains("attempt") || q.getLong("attempt") != now))
                BoreWork.stopped(m, OrderBook.state(m).kind().name().toLowerCase(java.util.Locale.ROOT));
        } else {
            // A conventional bore spends one beam charge for its upgraded roll count.
            // A modular head spends one charge per cut and never reuses a chamber for extra rolls.
            if (PanelControl.modular(m)) {
                int lanes = PanelControl.jobs(m, ups.jobs());
                for (int i = 0; i < lanes; i++) {
                    if (cut(m, level, 1).step() != Step.CUT) break;
                }
            } else cut(m, level, ups.jobs());
        }
        m.changed();
    }

    /** One cut: spends {@link #CUT_FE} of the beam charge and brings up {@code jobs} rolls, or a fluid lens's fluid. */
    static Cut cut(FormedMachine m, ServerLevel level, int jobs) {
        return cut(m, level, jobs, calibration(m));
    }

    static Cut cut(FormedMachine m, ServerLevel level, int jobs, ItemStack selectedLens) {
        if (BoreWork.pending(m)) return BoreWork.refused(m, Step.WELL_FULL);
        if (!(m instanceof BlockEntity be) || !BeamCharge.covers(be, CUT_FE)) return BoreWork.refused(m, Step.NO_BEAM);
        var work = new ProcessWork.Operation();
        BoreSpec spec = BoreSpec.of(m.definition());
        Optional<BoreSpec.Lens> lens = spec.lens(selectedLens);
        if (lens.isPresent() && lens.get().fluidLens()) {
            var receiver = BoreWork.receiver(m);
            var selected = lens.get();
            var unit = new FluidStack(selected.fluid(), selected.mb());
            int offered = receiver == null ? 0 :
                    MeteredOutlet.quote(receiver.tank(), unit, Math.max(1, jobs), selected.mb(), 0);
            if (offered <= 0) return BoreWork.refused(m, Step.WELL_FULL);
            int filled = receiver.offer(unit.copyWithAmount(offered), true);
            if (filled == 0) return BoreWork.refused(m, Step.WELL_FULL);
            var up = unit.copyWithAmount(filled);
            work.output().fluid(up, filled);
            return done(m, level, be, selectedLens, up, work, new Cut(0, filled, Step.CUT));
        }
        IItemHandler spoil = items(m, level);
        if (spoil == null) return BoreWork.refused(m, Step.SPOIL_FULL);
        int items = 0;
        for (int i = 0; i < Math.max(1, jobs); i++) {
            ItemStack up = new ItemStack(spec.roll(lens, level.random));
            if (!ItemHandlerHelper.insertItemStacked(spoil, up, true).isEmpty()) break;
            if (!ItemHandlerHelper.insertItemStacked(spoil, up.copy(), false).isEmpty()) break;
            work.output().add(up);
            items++;
        }
        if (items == 0) return BoreWork.refused(m, Step.SPOIL_FULL);
        return done(m, level, be, selectedLens, FluidStack.EMPTY, work, new Cut(items, 0, Step.CUT));
    }

    private static Cut done(FormedMachine m, ServerLevel level, BlockEntity be, ItemStack lens, FluidStack fluid,
                            ProcessWork.Operation work, Cut c) {
        BeamCharge.drain(be, CUT_FE);
        BoreWork.paid(m, lens, c, fluid, work);
        MachineRecord.add(m, Math.max(1, c.items()));
        level.playSound(null, m.controllerPos(), SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.5f, 1.6f);
        m.changed();
        return c;
    }

    /** A borrowed setting never enters this head's inventory or its disassembly drops. */
    static ItemStack calibration(FormedMachine m) {
        return Bays.line(m).stream().filter(p -> !lens(p).isEmpty())
                .min(java.util.Comparator.comparingDouble(p -> p.controllerPos().distSqr(m.controllerPos())))
                .map(DeepBore::lens).orElse(ItemStack.EMPTY);
    }

    /** The lens set in the bore; empty when none. */
    static ItemStack lens(FormedMachine m) {
        CompoundTag t = m.data().getCompound(LENS_TAG);
        return t.isEmpty() ? ItemStack.EMPTY : ItemStack.parseOptional(m.level().registryAccess(), t);
    }

    static void setLens(FormedMachine m, ItemStack stack) {
        if (stack.isEmpty()) m.data().remove(LENS_TAG);
        else m.data().put(LENS_TAG, stack.save(m.level().registryAccess()));
        if (m.level() instanceof ServerLevel) BoreWork.sample(m);
        m.changed();
    }

    static long charge(FormedMachine m) { return m instanceof BlockEntity be ? BeamCharge.get(be) : 0L; }

    static Optional<BlockPos> cell(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos);
    }

    @Nullable
    static IItemHandler items(FormedMachine m, Level level) {
        return cell(m, SPOIL).map(p -> KeptStores.access(m,Capabilities.ItemHandler.BLOCK,p)).orElse(null);
    }

    @Nullable
    static IFluidHandler well(FormedMachine m, Level level) {
        return cell(m, WELL).map(p -> KeptStores.access(m,Capabilities.FluidHandler.BLOCK,p)).orElse(null);
    }

    @Override
    public void formed(FormedMachine m) {
        m.data().putLong(NEXT, m.level().getGameTime() + CYCLE_TICKS);
        m.data().putInt(PERIOD, CYCLE_TICKS);
    }

    /** The lens drops where the bore stood. */
    @Override
    public void unforming(FormedMachine m) {
        ItemStack held = lens(m);
        if (held.isEmpty() || !(m.level() instanceof ServerLevel level)) return;
        Block.popResource(level, cell(m, LENS).orElse(m.controllerPos()), held);
        m.data().remove(LENS_TAG);
    }

    // ---- Panel and plate (BorePanel) ----------------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return BorePanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return OrderBook.enabled(m) ? OrderBook.state(m) : BorePanel.state(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return BorePanel.flow(m); }

    @Override
    public List<MachineSettings.Def> settings() { return BorePanel.SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return Optional.empty(); }   // the beam works it

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return BorePanel.act(m, player, action);
    }
}
