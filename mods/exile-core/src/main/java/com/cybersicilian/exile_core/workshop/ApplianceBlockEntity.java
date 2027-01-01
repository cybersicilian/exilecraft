package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.units.Electrolysis;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.matter.SpecimenMachines;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.world.level.material.Fluids;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.process.hub.Courier;
import com.cybersicilian.exile_core.work.Swing;
import com.cybersicilian.exile_core.work.WorkCrates;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * What a Core appliance holds (docs/workshops-in-the-world.md): the batch it works (#1156), the first ingredient's
 * look while it works, and the products once it is done, until they are taken by hand, by a townsperson through the
 * table (#1160), or by a hopper or funnel through {@link #output()}. Products go straight into an <i>out</i> Work
 * Crate touching the appliance or its table when there is one. An electric appliance (the electrolysis cell, #2294)
 * also holds a small FE buffer filled from a wire, and its batch stops while the buffer can't cover a tick's draw.
 *
 * <p>As the lab's hub stations (#2669): a batch the table plans is carried here by the hub's {@link Courier} first, seen
 * crossing the room, and its work starts when it lands; a batch stopped for want of power shows as stopped on the Jobs
 * band, with why.
 */
@KeepsState.Exempt("A worksite: its batch belongs to the table and room that planned it (Batch.table), and finished "
        + "products spill when it is broken.")
public final class ApplianceBlockEntity extends BlockEntity implements Tell, Moves {
    /** What moves as it works (#3558): its fire or current, how far the batch is along, and each stroke. */
    public static final int FIRE = 0, LEVEL = 1, STROKE = 2;
    private final PartState parts = new PartState(3);
    private static final Map<String, TagKey<Item>> TOOLS = new ConcurrentHashMap<>();

    /** Why a batch stops at an electric appliance with no current: {@code exile_core.hub.why.power}. */
    static final String POWER = "power";
    /** Ticks between strokes at the body's own pace ({@link Swing}): a turn of the paddle. */
    private static final int TEMPO = 14;

    @Nullable private Batch batch;
    private ItemStack working = ItemStack.EMPTY;
    private final List<ItemStack> done = new ArrayList<>();
    private int stored;

    public ApplianceBlockEntity(BlockPos pos, BlockState state) { super(Workshops.APPLIANCE_BE.get(), pos, state); }

    /** The items that strike harder at a workshop's appliances: {@code exile_core:workshop/<domain>/tools}. */
    static TagKey<Item> tools(String domain) {
        return TOOLS.computeIfAbsent(domain, d -> TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "workshop/" + d + "/tools")));
    }

    @Override
    public PartState parts() { return parts; }

    @Override
    public boolean triggerEvent(int part, int value) { return parts.event(this, part, value) || super.triggerEvent(part, value); }

    /** Sets the parts to what it is doing: burning while it works, as far along as the batch, drained while products wait. */
    private void showWork() {
        boolean working = batch != null && !batch.carrying() && (!electric() || powered());
        parts.set(this, FIRE, working ? 1 : 0);
        parts.set(this, LEVEL, batch != null ? (float) batch.progress() : done.isEmpty() ? 0 : 1);
    }

    public boolean busy() { return batch != null || !done.isEmpty(); }

    public boolean working() { return batch != null; }

    @Nullable public Batch batch() { return batch; }

    /** The first ingredient, shown in the appliance while it works (client). */
    public ItemStack shownWorking() { return working; }

    /** The products waiting to be taken (client and server). */
    public List<ItemStack> shownDone() { return done; }

    /** Whether it runs on the FE wire. */
    boolean electric() { return getBlockState().getBlock() instanceof ApplianceBlock a && a.electric(); }

    /** An electric appliance whose buffer covers a tick of work: the lab counts it as powered. */
    public boolean powered() { return electric() && Electrolysis.powered(stored); }

    /** One bench pulse draws the same unit as one tick of electrolysis. Never borrow from a running batch. */
    public boolean labPulse() {
        if (!com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED || busy() || !powered()
                || !(level instanceof ServerLevel)) return false;
        stored -= Electrolysis.FE_PER_TICK;
        setChanged();
        return true;
    }

    /** The FE face a wire fills, on every side but the null one (lasers and wires only); none for a plain appliance. */
    @Nullable IEnergyStorage energyFace(@Nullable Direction side) {
        return side == null || !electric() ? null : new Face();
    }

    ApplianceBlock.Look look() {
        return getBlockState().getBlock() instanceof ApplianceBlock a ? a.look() : ApplianceBlock.Look.PLAIN;
    }

    /** Takes a batch to work; false when busy. */
    boolean begin(Batch b, ItemStack look) {
        if (busy()) return false;
        b.carry(Courier.ticks(b.table(), worldPosition));   // the hub's courier walks it over (#2669)
        batch = b;
        getPersistentData().remove("exile_banked");
        working = look.copyWithCount(1);
        changed();
        return true;
    }

    /** A hand on the appliance: take what is done, else work a stroke. */
    void use(Worker who, ItemStack held) {
        if (!done.isEmpty()) {
            for (ItemStack s : drain()) who.receive(s);
            return;
        }
        stroke(who, held);
    }

    /** The sneak-look slip (layer 4): time left on the batch, and finished goods waiting. */
    @Override
    public java.util.List<Tell.Figure> figures() {
        java.util.List<Tell.Figure> out = new java.util.ArrayList<>();
        if (batch != null) out.add(Tell.Figure.of(Tell.Figure.TIME, net.minecraft.world.item.Items.CLOCK, Tell.Figure.time(batch.ticksLeft())));
        if (!done.isEmpty()) out.add(new Tell.Figure(Tell.Figure.COUNT, done.get(0).copyWithCount(1),
                net.minecraft.network.chat.Component.literal(String.valueOf(done.stream().mapToInt(ItemStack::getCount).sum()))));
        return out;
    }

    /** Read at rest, while a player looks (cue/Tell, docs/diegetic-tells.md layer 2). */
    @Override
    public @Nullable Tell.Dial dial() {
        return batch == null ? null : Tell.Dial.of(Cue.Gauge.PROGRESS, batch.progress(), working);
    }

    /** One stroke of hand work: a share of the batch's time off, twice that with the workshop's tool. */
    boolean stroke(Worker who, ItemStack tool) {
        if (batch == null || batch.carrying() || !(level instanceof ServerLevel sl)) return false;   // nothing to work yet
        WorkshopDomains.Domain d = WorkshopDomains.INSTANCE.get(batch.domain());
        double share = d.stroke() * (!tool.isEmpty() && tool.is(tools(d.id())) ? 2 : 1);
        if (!batch.stroke(share)) return false;
        int worth = Swing.stroke(who, worldPosition, TEMPO, null, WorkBeat.forWorkshop(batch.domain()), batch.domain());
        if (worth > 1) batch.stroke(share * (worth - 1));   // in time, a stroke does more (Swing)
        sl.playSound(null, worldPosition, look().strokeSound(), SoundSource.BLOCKS, 0.6f, 0.9f + sl.random.nextFloat() * 0.2f);
        sl.sendParticles(look().working(), worldPosition.getX() + 0.5, worldPosition.getY() + 0.9, worldPosition.getZ() + 0.5,
                3, 0.2, 0.05, 0.2, 0.01);
        parts.pulse(this, STROKE);
        who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.PROGRESS, batch.progress(), working));
        changed();
        return true;
    }

    /** Takes one finished stack; empty when there is none. */
    ItemStack takeOne() {
        if (done.isEmpty()) return ItemStack.EMPTY;
        ItemStack s = done.remove(0);
        changed();
        return s;
    }

    /** Takes every finished stack. */
    List<ItemStack> drain() {
        List<ItemStack> out = new ArrayList<>(done);
        done.clear();
        if (!out.isEmpty()) changed();
        return out;
    }

    private static final String COLD = "retort_cold";

    public boolean seedCrystal() {
        if (batch == null || batch.carrying() || batch.progress() < .5 || batch.job().stopped() != null
                || batch.recipe() == null || !batch.recipe().needs().contains("tub")
                || getPersistentData().getBoolean("exile_seed")) return false;
        getPersistentData().putBoolean("exile_seed", true);
        working = new ItemStack(net.minecraft.world.item.Items.AMETHYST_SHARD);
        changed();
        return true;
    }

    public boolean hotRetort() {
        if (batch == null || batch.carrying() || !(level instanceof ServerLevel sl)) return false;
        var recipe = batch.recipe();
        return recipe != null && recipe.needs().contains("retort") && recipe.needs().contains("heat")
                && sl.isLoaded(batch.table()) && sl.getBlockEntity(batch.table()) instanceof WorkshopTableBlockEntity t
                && t.scan().has(WorkshopScanner.HEAT);
    }

    private boolean readyForHeat(ServerLevel level) {
        boolean cold = COLD.equals(batch.job().stopped());
        if (getPersistentData().getBoolean("exile_banked")) {
            if (cold && batch.hold(null)) changed();
            return true;
        }
        if ((cold || batch.ticksLeft() > 1) && (level.getGameTime() + worldPosition.asLong()) % 20 != 0) return !cold;
        var recipe = batch.recipe();
        if (recipe == null || !recipe.needs().contains("retort") || !recipe.needs().contains("heat")) return true;
        if (batch.job().stopped() != null && !cold) return false;
        boolean hot = hotRetort();
        if (batch.hold(hot ? null : COLD)) changed();
        return hot;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ApplianceBlockEntity be) {
        if (be.batch == null || !(level instanceof ServerLevel sl)) return;
        if (be.batch.carrying()) {   // the hub's courier is on its way with it (#2669)
            Courier.step(sl, be.batch.table(), pos, be.working, be.batch.job().progress(), level.getGameTime());
            be.batch.tick();
            if (!be.batch.carrying()) {
                Courier.arrive(sl, pos);
                be.changed();
            }
            return;
        }
        if (!be.readyForHeat(sl)) return;
        if (be.electric()) {
            boolean powered = Electrolysis.powered(be.stored);
            if (be.batch.hold(powered ? null : POWER)) be.changed();   // the Jobs band shows it stopped, and why
            if (!powered) return;   // no current: the batch waits, nothing is lost
            be.stored -= Electrolysis.FE_PER_TICK;
        }
        if (be.batch.ticksLeft() % 20 == 0) {
            sl.sendParticles(be.look().working(), pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 2, 0.15, 0.05, 0.15, 0.01);
        }
        if (!be.batch.tick()) {
            if (be.batch.ticksLeft() % 20 == 0) {
                be.showWork();
                be.setChanged();
            }
            return;
        }
        Batch b = be.batch;
        be.batch = null;
        be.working = ItemStack.EMPTY;
        List<ItemStack> made = new ArrayList<>(b.finish(sl));
        com.cybersicilian.exile_core.skills.FieldLab.finish(be, made);
        Cue.made(sl, pos, made);   // what the batch made pops up over the appliance
        for (ItemStack product : made) {
            // an electric appliance's gases pour into a tank beside it, the buckets coming back empty (#2294)
            for (ItemStack s : be.electric() ? TankPour.pour(sl, pos, product) : List.of(product)) {
                ItemStack left = ItemHandlerHelper.insertItem(WorkCrates.output(sl, pos), s, false);
                if (!left.isEmpty()) left = ItemHandlerHelper.insertItem(WorkCrates.output(sl, b.table()), left, false);
                if (!left.isEmpty()) be.done.add(left);
            }
        }
        ApplianceBlock.Look look = be.look();
        sl.sendParticles(look.done(), pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 12, 0.25, 0.2, 0.25, 0.05);
        sl.playSound(null, pos, look.doneSound(), SoundSource.BLOCKS, 0.7f, 1.2f);
        Cue.done(sl, pos);
        be.changed();
    }

    private static final int BUCKET=1000;
    private FluidTank water;
    FluidTank solvent() {
        if (!com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED || !getBlockState().is(Workshops.LEACHING_TUB.get()))
            return null;
        if (water==null) water=new FluidTank(BUCKET,s->s.is(Fluids.WATER) && s.getComponentsPatch().isEmpty()) {
            @Override protected void onContentsChanged() { ApplianceBlockEntity.this.setChanged(); }
        };
        return water;
    }

    /** Closed capsules use an idle appliance. A simulated offer cannot start a batch,
     * dirty a tank or draw a pulse. Products share the ordinary saved tray and spill path. */
    boolean process(ItemStack stock,boolean bucket,boolean simulate) {
        boolean filled=water!=null && water.getFluidAmount()>=BUCKET;
        var quote=SpecimenMachines.appliance(this,stock,bucket || filled);
        if (quote.isEmpty()) return false;
        if (simulate) return true;
        var q=quote.get();
        if (q.plan().spendsPulse() && !labPulse()) return false;
        if (q.plan().spendsWater() && !bucket) water.drain(BUCKET,IFluidHandler.FluidAction.EXECUTE);
        done.add(q.result());
        changed();
        return true;
    }

    /** Native batches stay with the table. Hoppers and funnels may also offer one closed sample. */
    public IItemHandler output() {
        return new IItemHandler() {
            @Override public int getSlots() { return Math.max(1, done.size()); }
            @Override public ItemStack getStackInSlot(int slot) { return slot < done.size() ? done.get(slot) : ItemStack.EMPTY; }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (slot!=0 || stack.isEmpty() || !process(stack,false,simulate)) return stack;
                return stack.copyWithCount(stack.getCount()-1);
            }
            @Override public int getSlotLimit(int slot) { return 64; }
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                return slot==0 && process(stack,false,true);
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (slot >= done.size() || amount <= 0) return ItemStack.EMPTY;
                ItemStack s = done.get(slot);
                ItemStack out = s.copyWithCount(Math.min(amount, s.getCount()));
                if (!simulate) {
                    s.shrink(out.getCount());
                    if (s.isEmpty()) done.remove(slot);
                    changed();
                }
                return out;
            }
        };
    }

    /** Takes FE from a wire into the buffer; gives none back. */
    private final class Face implements IEnergyStorage {
        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int took = Electrolysis.accept(stored, amount);
            if (!simulate && took > 0) {
                stored += took;
                setChanged();
            }
            return took;
        }

        @Override public int extractEnergy(int amount, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return stored; }
        @Override public int getMaxEnergyStored() { return Electrolysis.BUFFER_FE; }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    }

    private void changed() {
        setChanged();
        showWork();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    // ---- Saving and the client's copy ----------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        if (batch != null) tag.put("batch", batch.save());
        if (!working.isEmpty()) tag.put("working", working.save(provider));
        ListTag list = new ListTag();
        for (ItemStack s : done) list.add(s.save(provider));
        tag.put("done", list);
        if (stored > 0) tag.putInt("fe", stored);
        if (water!=null && !water.isEmpty()) tag.putInt("lab_water",water.getFluidAmount());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        batch = tag.contains("batch") ? Batch.load(tag.getCompound("batch")) : null;
        working = tag.contains("working") ? ItemStack.parseOptional(provider, tag.getCompound("working")) : ItemStack.EMPTY;
        stored = tag.getInt("fe");
        if (water!=null || tag.contains("lab_water")) {
            var tank=solvent();
            if (tank!=null) tank.setFluid(new FluidStack(Fluids.WATER,Math.clamp(tag.getInt("lab_water"),0,BUCKET)));
        }
        done.clear();
        for (Tag t : tag.getList("done", Tag.TAG_COMPOUND)) {
            ItemStack s = ItemStack.parseOptional(provider, (CompoundTag) t);
            if (!s.isEmpty()) done.add(s);
        }
        if (tag.contains("parts")) parts.read(tag);   // a client's copy
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag tag = saveWithoutMetadata(provider);
        showWork();
        parts.write(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
