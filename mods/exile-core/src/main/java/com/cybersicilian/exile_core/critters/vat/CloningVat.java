package com.cybersicilian.exile_core.critters.vat;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.FormedBeams;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.WorkDeadline;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The formed cloning vat (#2360, docs/multiblocks.md § Mekanism and Industrial Foregoing, formed): Act 10, the IF mob
 * duplicator through genomics. Its verb: grow a creature from a genome. A glass vat on a quartz frame
 * ({@code exile/multiblocks/cloning_vat.json}) with:
 * <ul>
 *   <li><b>Gene reader</b> (side): use a sample on it ({@link Genomes}: a netted critter or a sampled gene swab) to set
 *       it, an empty hand to take it out. Taking it out loses the growth.</li>
 *   <li><b>Port</b> (the controller, the roof's middle): an Enderic Laser aimed at it fills the vat's beam charge
 *       ({@link FormedBeams}); nothing else powers it.</li>
 *   <li><b>Feed</b> (a kept barrel): a clone's {@link #FEED_PER_CLONE} of {@code #exile_core:clone_feed} go in as it
 *       starts.</li>
 *   <li><b>Vat</b> (the glass, round a two-high cell of air) and its kept <b>door</b>: the creature grows inside, born a
 *       baby, and stays until the door lets it out; while it stands there, the vat waits.</li>
 *   <li><b>Plate</b> (front of the roof): charge, feed and growth; the panel ({@link VatPanel}).</li>
 * </ul>
 * Every {@link #CYCLE_TICKS} (shortened by speed upgrades) a step of growth spends {@link #STEP_FE}, a whole laser for
 * the cycle; {@link #STEPS} steps grow one creature, two minutes of a laser at least. Late and costly, so no mob farm.
 * Unformed, the barrel and door stand as they were; the sample drops.
 */
public final class CloningVat implements FormedBehaviour, MachinePanelSource {
    @Override public boolean acceptsFeed(FormedMachine machine,ItemStack stack) {
        return stack.is(FEED);
    }


    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "cloning_vat");
    public static final TagKey<Item> FEED = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "clone_feed"));
    static final String PORT = "port", READER = "reader", FEED_PART = "feed", DOOR = "door", PLATE = "plate";
    static final int CYCLE_TICKS = 200, CHECK_TICKS = 20, STEPS = 12, FEED_PER_CLONE = 8;
    /** FE a step of growth draws: everything one fully fed laser gives in a cycle. */
    static final long STEP_FE = (long) CYCLE_TICKS * LaserPower.LASER_FE_PER_TICK;
    /** The charge the port holds: two steps. */
    static final long CHARGE_FE = 2 * STEP_FE;
    static final String SERVICE = "vat_service_due";
    static final String NEXT = "next", PERIOD = "period", SAMPLE = "sample", GROWN = "grown";
    static final CloningVat INSTANCE = new CloningVat();

    private CloningVat() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            MachineActivity.serverOnly(ID, SAMPLE);
            FormBehaviours.register(ID, INSTANCE);
            FormedBeams.accept(ID, CHARGE_FE);
        }
    }

    enum Step { GREW, BORN, NO_SAMPLE, NO_FEED, NO_BEAM, VAT_FULL, NEEDS_SERVICE }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!READER.equals(part)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        if (framed(m) && player.isShiftKeyDown() && stack.isEmpty()) {
            if (!sealed(m)) {
                player.displayClientMessage(Component.literal("Close and repair both vat doors before servicing."), true);
            } else {
                m.data().putBoolean(SERVICE, false);
                m.changed();
                player.displayClientMessage(Component.literal("Vat seal inspected and serviced."), true);
            }
            return ItemInteractionResult.CONSUME;
        }
        ItemStack held = sample(m);
        if (stack.isEmpty()) {
            if (held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            setSample(m, ItemStack.EMPTY);
            if (player instanceof ServerPlayer sp) MachinePanels.give(sp, held);
            return ItemInteractionResult.CONSUME;
        }
        if (Genomes.genome(stack).isEmpty()) {
            if (player instanceof ServerPlayer sp) Cue.no(sp, hit.getBlockPos(), Why.WRONG_TOOL, new ItemStack(Genomes.SWAB.get()));
            return ItemInteractionResult.CONSUME;
        }
        setSample(m, stack.split(1));
        if (!held.isEmpty() && player instanceof ServerPlayer sp) MachinePanels.give(sp, held);
        level.playSound(null, hit.getBlockPos(), SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.6f, 1.4f);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        // Latch an observed open or missing door even while the machine is held.
        if (framed(m) && !sealed(m) && !m.data().getBoolean(SERVICE)) {
            m.data().putBoolean(SERVICE, true);
            m.changed();
        }
        long now = level.getGameTime();
        if (!WorkDeadline.due(now, m.data().getLong(NEXT), m.controllerPos().asLong(), CHECK_TICKS)) {
            if (Math.floorMod(now + m.controllerPos().asLong(), CHECK_TICKS) == 0) VatWork.refresh(m);
            return;
        }
        int period = MachinePanels.upgrades(m).stats().ticks(CYCLE_TICKS);
        m.data().putLong(NEXT, now + period);
        m.data().putInt(PERIOD, period);
        if (MachineSettings.running(m)) grow(m, level);
        else VatWork.refresh(m);
        m.changed();
    }

    /** One step of growth; the last step bears the creature into the vat. */
    static Step grow(FormedMachine m, ServerLevel level) {
        if (framed(m) && (!sealed(m) || m.data().getBoolean(SERVICE))) return VatWork.record(m, Step.NEEDS_SERVICE, false);
        Optional<CompoundTag> genome = Genomes.genome(sample(m));
        if (genome.isEmpty()) return VatWork.record(m, Step.NO_SAMPLE, false);
        Optional<BlockPos> vat = vat(m);
        if (vat.isEmpty() || !level.isLoaded(vat.get()) || occupied(level, vat.get())) return VatWork.record(m, Step.VAT_FULL, false);
        if (!(m instanceof BlockEntity be) || !BeamCharge.covers(be, STEP_FE)) return VatWork.record(m, Step.NO_BEAM, false);
        int grown = m.data().getInt(GROWN);
        if (grown == 0 && !feed(m, level)) return VatWork.record(m, Step.NO_FEED, false);
        if (++grown < STEPS) {
            BeamCharge.drain(be, STEP_FE);
            m.data().putInt(GROWN, grown);
            return VatWork.record(m, Step.GREW, grown == 1);
        }
        // A missing species or refused spawn can be retried without paying twice.
        if (!bear(level, genome.get(), vat.get())) return VatWork.record(m, Step.NO_SAMPLE, false);
        BeamCharge.drain(be, STEP_FE);
        m.data().putInt(GROWN, 0);
        MachineRecord.add(m, 1);
        level.playSound(null, vat.get(), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 1.0f, 0.8f);
        return VatWork.record(m, Step.BORN, false);
    }

    /** A new creature from the genome, a baby where it can be, standing in the vat. */
    private static boolean bear(ServerLevel level, CompoundTag genome, BlockPos vat) {
        Optional<Entity> made = EntityType.create(genome.copy(), level);
        if (made.isEmpty()) return false;
        Entity e = made.get();
        e.moveTo(vat.getX() + 0.5, vat.getY(), vat.getZ() + 0.5, level.random.nextFloat() * 360f, 0f);
        if (e instanceof AgeableMob baby) baby.setAge(AgeableMob.BABY_START_AGE);
        return level.addFreshEntity(e);
    }

    /** Takes a clone's feed from the barrel, all or none. */
    private static boolean feed(FormedMachine m, ServerLevel level) {
        IItemHandler h = feeder(m, level);
        if (h == null || feedCount(h) < FEED_PER_CLONE) return false;
        int left = FEED_PER_CLONE;
        for (int i = 0; i < h.getSlots() && left > 0; i++) {
            var probe = h.extractItem(i, left, true);
            if (probe.is(FEED)) left -= probe.getCount();
        }
        if (left != 0) return false;

        var paid = new java.util.ArrayList<ItemStack>();
        left = FEED_PER_CLONE;
        for (int i = 0; i < h.getSlots() && left > 0; i++) {
            if (!h.getStackInSlot(i).is(FEED)) continue;
            var taken = h.extractItem(i, left, false);
            if (taken.isEmpty()) continue;
            paid.add(taken);
            if (!taken.is(FEED)) break;
            left -= taken.getCount();
        }
        if (left != 0) {
            for (var stack : paid) {
                var refund = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(h, stack, false);
                if (!refund.isEmpty()) net.minecraft.world.level.block.Block.popResource(level, m.controllerPos(), refund);
            }
            return false;
        }
        ProcessWork.commit(m, m.data().getInt(PERIOD), new ProcessWork.Batch().addAll(paid),
                new ProcessWork.Batch(), ProcessWork.Destination.EFFECT);
        return true;
    }

    static int feedCount(IItemHandler h) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(FEED)) n += h.getStackInSlot(i).getCount();
        return n;
    }

    static boolean occupied(Level level, BlockPos vat) {
        return !level.getEntitiesOfClass(LivingEntity.class, new AABB(vat).expandTowards(0, 1, 0)).isEmpty();
    }

    /** A framed vat has original machine-frame sockets; older unframed vats retain their behavior. */
    static boolean framed(FormedMachine m) {
        return m instanceof FormedMasterBlockEntity master && !master.frameOffsets().isEmpty();
    }

    /** A seal is the intact, closed two-block door, not a pressure rating. Never load chunks to inspect it. */
    static boolean sealed(FormedMachine m) {
        var doors = m.layout().cellsOf(DOOR);
        if (doors.size() != 2) return false;
        BlockPos a = m.worldPos(doors.get(0)), b = m.worldPos(doors.get(1));
        if (!m.level().hasChunkAt(a) || !m.level().hasChunkAt(b)) return false;
        BlockPos lower = a.getY() < b.getY() ? a : b;
        BlockPos upper = a.getY() < b.getY() ? b : a;
        if (!upper.equals(lower.above())) return false;
        var lo = m.level().getBlockState(lower);
        var hi = m.level().getBlockState(upper);
        return lo.getBlock() instanceof DoorBlock && hi.getBlock() == lo.getBlock()
                && lo.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
                && hi.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER
                && !lo.getValue(DoorBlock.OPEN) && !hi.getValue(DoorBlock.OPEN)
                && lo.getValue(DoorBlock.FACING) == hi.getValue(DoorBlock.FACING)
                && lo.getValue(DoorBlock.HINGE) == hi.getValue(DoorBlock.HINGE);
    }

    /** The vat's floor: the lowest of its interior cells. */
    static Optional<BlockPos> vat(FormedMachine m) {
        return m.layout().interior().stream().min(Comparator.comparingInt(MultiblockPattern.Cell::dy))
                .map(c -> m.controllerPos().offset(c.dx(), c.dy(), c.dz()));
    }

    static ItemStack sample(FormedMachine m) {
        CompoundTag t = m.data().getCompound(SAMPLE);
        return t.isEmpty() ? ItemStack.EMPTY : ItemStack.parseOptional(m.level().registryAccess(), t);
    }

    /** Sets or clears the sample; the growth so far is lost either way. */
    static void setSample(FormedMachine m, ItemStack stack) {
        if (stack.isEmpty()) m.data().remove(SAMPLE);
        else m.data().put(SAMPLE, stack.save(m.level().registryAccess()));
        m.data().putInt(GROWN, 0);
        if (m.level() instanceof ServerLevel) VatWork.reader(m);
        m.changed();
    }

    static long charge(FormedMachine m) { return m instanceof BlockEntity be ? BeamCharge.get(be) : 0L; }

    static Optional<BlockPos> cell(FormedMachine m, String part) {
        return m.layout().cellsOf(part).stream().findFirst().map(m::worldPos);
    }

    @Nullable
    static IItemHandler feeder(FormedMachine m, Level level) {
        return cell(m, FEED_PART).map(p -> KeptStores.access(m,Capabilities.ItemHandler.BLOCK,p)).orElse(null);
    }

    @Override
    public void formed(FormedMachine m) {
        m.data().putLong(NEXT, m.level().getGameTime() + CYCLE_TICKS);
        m.data().putInt(PERIOD, CYCLE_TICKS);
    }

    /** The sample drops where the reader stood. */
    @Override
    public void unforming(FormedMachine m) {
        ItemStack held = sample(m);
        if (held.isEmpty() || !(m.level() instanceof ServerLevel level)) return;
        Block.popResource(level, cell(m, READER).orElse(m.controllerPos()), held);
        m.data().remove(SAMPLE);
    }

    // ---- Panel and plate (VatPanel) -----------------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) { return VatPanel.gauges(m); }

    @Override
    public MachinePanel.State state(FormedMachine m) { return VatPanel.state(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return VatPanel.flow(m); }

    @Override
    public List<MachineSettings.Def> settings() { return VatPanel.SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return vat(m); }

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return VatPanel.act(m, player, action);
    }
}
