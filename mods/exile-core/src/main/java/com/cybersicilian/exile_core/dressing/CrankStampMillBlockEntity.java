package com.cybersicilian.exile_core.dressing;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Dressing;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The crank stamp mill's mortar box and tray ({@link CrankStampMillBlock}). Slot 0 holds the raw ore waiting in the box,
 * up to {@link Dressing#CRANK_STAMP_MILL}'s batch; slots 1 to 4 are the tray. Each {@link Dressing#CRANK_STAMP_MILL}
 * turns of the crank stamp one ore into crushed ore ({@link OreDressing#broken}) and a gravel. An ore is only stamped
 * when the tray has room for all it gives, so nothing is lost. Turns in progress are saved. The pattern is the crank
 * sawmill's ({@code lumber.CrankSawmillBlockEntity}), with ore for logs.
 */
@KeepsState.Exempt("Its ore and tray spill when broken; turns in progress are a moment's work, and it has no settings.")
public final class CrankStampMillBlockEntity extends BlockEntity implements Workable.Station, Tell {
    static final int TRAY_SLOTS = 4;
    /** Calories an ore costs a player at the crank: less than at the anvil, the cam does the lifting. */
    static final double CALORIES = 2;
    static final double XP = 1;
    private int turns;
    private final ItemStackHandler items = new ItemStackHandler(1 + TRAY_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (slot == 0) showLoad();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot != 0 || level instanceof ServerLevel sl && OreDressing.breaks(sl, stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == 0 ? Dressing.CRANK_STAMP_MILL.batch() : 64;
        }
    };

    /** What hoppers and Create see: ore goes into the box only, and only the tray comes out. */
    private final IItemHandler access = new IItemHandler() {
        @Override public int getSlots() { return items.getSlots(); }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return items.isItemValid(slot, stack); }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot == 0 ? items.insertItem(0, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == 0 ? ItemStack.EMPTY : items.extractItem(slot, amount, simulate);
        }
    };

    public CrankStampMillBlockEntity(BlockPos pos, BlockState state) {
        super(DressingRegistry.CRANK_STAMP_MILL_BE.get(), pos, state);
    }

    public IItemHandler access() { return access; }

    boolean hasOre() { return !items.getStackInSlot(0).isEmpty(); }

    @Override
    public Step next() {
        Optional<ItemStack> out = trayStack();
        if (out.isPresent() && (!hasOre() || !roomFor(items.getStackInSlot(0)))) return new Step.Take(out.get());
        if (!hasOre()) return Step.Load.batchOf("raw ore", OreDressing::isRaw, Dressing.CRANK_STAMP_MILL.batch(), new ItemStack(Items.RAW_IRON)).oneKind();   // a box-load of one ore a haul (#2818, #2827)
        return Step.Stroke.bareHanded();
    }

    @Override
    public boolean offer(Worker who, ItemStack held) {
        ItemStack in = who.spends() ? held : held.copy();
        ItemStack left = items.insertItem(0, in.copy(), false);
        int taken = in.getCount() - left.getCount();
        if (taken <= 0) return false;
        if (who.spends()) held.shrink(taken);
        level.playSound(null, worldPosition, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.8f, 0.8f);
        return true;
    }

    /** One turn of the crank; false when the box is empty or the tray can't take what the next ore gives. */
    @Override
    public boolean stroke(Worker who, ItemStack tool) {
        if (!(level instanceof ServerLevel sl) || !hasOre()) return false;
        ItemStack ore = items.getStackInSlot(0);
        if (!roomFor(ore)) {
            who.cue(p -> Cue.no(p, worldPosition, Why.FULL));
            return false;
        }
        turns++;
        Beats.beat(who, WorkBeat.CRANK, "dressing");   // the body's beat (#2884)
        setChanged();
        ItemStack crushed = OreDressing.broken(sl, ore, Dressing.CRANK_STAMP_MILL);
        sl.playSound(null, worldPosition, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.9f, 0.6f + 0.3f * turns / Dressing.CRANK_STAMP_MILL.strokes());
        sl.playSound(null, worldPosition, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.3f, 0.7f);
        sl.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ore.copyWithCount(1)),
                worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, 5, 0.2, 0.05, 0.2, 0.05);
        if (turns < Dressing.CRANK_STAMP_MILL.strokes()) {
            int done = turns;
            who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.PROGRESS, Dressing.CRANK_STAMP_MILL.progress(done), crushed));
            return true;
        }
        Optional<ServerPlayer> player = who.asPlayer().filter(p -> !(p instanceof FakePlayer));
        if (player.isPresent() && who.spends() && !ExileXp.of(player.get()).calories().trySpend(CALORIES)) {
            turns--;   // the last turn waits for a meal
            Cue.spent(player.get());
            return true;
        }
        turns = 0;
        items.extractItem(0, 1, false);
        for (ItemStack made : made(crushed)) intoTray(made);
        Cue.done(sl, worldPosition);
        player.ifPresent(p -> ExileXp.award(p, Skill.MINING, XP));
        return true;
    }

    /** Takes the tray's first stack, for a worker. */
    @Override
    public ItemStack take(Worker who) {
        for (int i = 1; i <= TRAY_SLOTS; i++) {
            ItemStack s = items.extractItem(i, 64, false);
            if (!s.isEmpty()) return s;
        }
        return ItemStack.EMPTY;
    }

    /** Hands a player everything in the tray; false when it is empty. */
    boolean handOut(Worker who) {
        boolean any = false;
        for (ItemStack s = take(who); !s.isEmpty(); s = take(who)) {
            who.receive(s);
            any = true;
        }
        return any;
    }

    @Override public Optional<Skill> skill() { return Optional.of(Skill.MINING); }

    @Override public int strokeTicks() { return 12; }

    private Optional<ItemStack> trayStack() {
        for (int i = 1; i <= TRAY_SLOTS; i++) if (!items.getStackInSlot(i).isEmpty()) return Optional.of(items.getStackInSlot(i).copy());
        return Optional.empty();
    }

    private static List<ItemStack> made(ItemStack crushed) {
        List<ItemStack> out = new ArrayList<>(List.of(crushed));
        ItemStack gravel = OreDressing.gangue(Dressing.CRANK_STAMP_MILL.byproducts());
        if (!gravel.isEmpty()) out.add(gravel);
        return out;
    }

    /** Whether the tray takes all one more ore gives. */
    private boolean roomFor(ItemStack ore) {
        if (!(level instanceof ServerLevel sl)) return false;
        ItemStackHandler trial = new ItemStackHandler(TRAY_SLOTS);
        for (int i = 0; i < TRAY_SLOTS; i++) trial.setStackInSlot(i, items.getStackInSlot(i + 1).copy());
        for (ItemStack made : made(OreDressing.broken(sl, ore, Dressing.CRANK_STAMP_MILL))) {
            if (!ItemHandlerHelper.insertItemStacked(trial, made, false).isEmpty()) return false;
        }
        return true;
    }

    private void intoTray(ItemStack stack) {
        ItemStack left = stack;
        for (int i = 1; i <= TRAY_SLOTS && !left.isEmpty(); i++) left = items.insertItem(i, left, false);
        if (!left.isEmpty()) Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, left);
    }

    private void showLoad() {
        if (level == null || level.isClientSide()) return;
        BlockState state = level.getBlockState(worldPosition);   // the level's: air while the mill is being broken
        boolean loaded = hasOre();
        if (state.hasProperty(CrankStampMillBlock.LOADED) && state.getValue(CrankStampMillBlock.LOADED) != loaded) {
            level.setBlock(worldPosition, state.setValue(CrankStampMillBlock.LOADED, loaded), 3);
        }
    }

    /** Drops everything when the mill is broken. */
    void spill() {
        if (level == null) return;
        for (int i = 0; i < items.getSlots(); i++) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5,
                    items.getStackInSlot(i).copy());
            items.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.putInt("turns", turns);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("items")) items.deserializeNBT(registries, tag.getCompound("items"));
        turns = tag.getInt("turns");
    }

    /** The sneak-look slip: turns of the crank against the turns an ore takes. */
    @Override
    public List<Tell.Figure> figures() {
        ItemStack ore = items.getStackInSlot(0);
        if (ore.isEmpty()) return List.of();
        return List.of(new Tell.Figure(Tell.Figure.COUNT, ore.copyWithCount(1),
                Component.literal(turns + "/" + Dressing.CRANK_STAMP_MILL.strokes())));
    }

    /** Read at rest, while a player looks. */
    @Override
    public @Nullable Tell.Dial dial() {
        ItemStack ore = items.getStackInSlot(0);
        if (ore.isEmpty() || !(level instanceof ServerLevel sl)) return null;
        return Tell.Dial.of(Cue.Gauge.PROGRESS, Dressing.CRANK_STAMP_MILL.progress(turns), OreDressing.broken(sl, ore, Dressing.CRANK_STAMP_MILL));
    }
}
