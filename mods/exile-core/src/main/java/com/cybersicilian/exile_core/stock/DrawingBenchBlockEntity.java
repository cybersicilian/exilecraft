package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Stock;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Worker;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The crank drawing bench's feed and tray ({@link DrawingBenchBlock}). Slot 0 holds the stock waiting at the rolls, up
 * to {@link Stock#CRANK_BENCH}'s batch; slots 1 to 4 are the tray. Each {@link Stock#CRANK_BENCH} turns of the crank
 * take one piece through: an ingot through the hand rolls into the press's plate, a plate through the drawing die into
 * the rolling mill's wire ({@link #made}). A piece is only worked when the tray has room for what it gives, so nothing
 * is lost. Turns in progress are saved.
 */
@KeepsState.Exempt("Its stock and tray spill when broken; turns in progress are a moment's work, and it has no settings.")
public final class DrawingBenchBlockEntity extends BlockEntity implements Workable.Station, Tell {
    static final int TRAY_SLOTS = 4;
    /** Calories a piece costs a player at the crank: less than by hand, the crank does the pulling. */
    static final double CALORIES = 1.5;
    static final double XP = 1.0;
    private int turns;
    private final ItemStackHandler items = new ItemStackHandler(1 + TRAY_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (slot == 0) showLoad();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot != 0 || level instanceof ServerLevel sl && !made(sl, stack).isEmpty();
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == 0 ? Stock.CRANK_BENCH.batch() : 64;
        }
    };

    /** What hoppers and Create see: stock goes to the rolls only, and only the tray comes out. */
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

    public DrawingBenchBlockEntity(BlockPos pos, BlockState state) {
        super(StockRegistry.DRAWING_BENCH_BE.get(), pos, state);
    }

    public IItemHandler access() { return access; }

    boolean hasStock() { return !items.getStackInSlot(0).isEmpty(); }

    /** What one piece gives on the bench: an ingot rolls to a plate, a plate draws to wire; empty when neither. */
    static ItemStack made(ServerLevel level, ItemStack piece) {
        if (piece.is(Tags.Items.INGOTS)) return MetalStock.at(MetalStock.pressed(level, piece), Stock.CRANK_BENCH);
        if (piece.is(MetalStock.PLATES)) return MetalStock.at(MetalStock.rolled(level, piece), Stock.CRANK_BENCH);
        return ItemStack.EMPTY;
    }

    @Override
    public Step next() {
        Optional<ItemStack> out = trayStack();
        if (out.isPresent() && (!hasStock() || !roomFor(items.getStackInSlot(0)))) return new Step.Take(out.get());
        if (!hasStock()) {
            return Step.Load.batchOf("ingots or plates", s -> level instanceof ServerLevel sl && !made(sl, s).isEmpty(),   // a stack a haul (#2818)
                    Stock.CRANK_BENCH.batch(), MetalStock.ingotSample()).oneKind();   // one metal a haul (#2827)
        }
        return Step.Stroke.bareHanded();
    }

    @Override
    public boolean offer(Worker who, ItemStack held) {
        ItemStack in = who.spends() ? held : held.copy();
        ItemStack left = items.insertItem(0, in.copy(), false);
        int taken = in.getCount() - left.getCount();
        if (taken <= 0) return false;
        if (who.spends()) held.shrink(taken);
        level.playSound(null, worldPosition, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 0.8f);
        return true;
    }

    /** One turn of the crank; false when the feed is empty or the tray can't take what the next piece gives. */
    @Override
    public boolean stroke(Worker who, ItemStack tool) {
        if (!(level instanceof ServerLevel sl) || !hasStock()) return false;
        ItemStack piece = items.getStackInSlot(0);
        if (!roomFor(piece)) {
            who.cue(p -> Cue.no(p, worldPosition, Why.FULL));
            return false;
        }
        turns++;
        Beats.beat(who, WorkBeat.CRANK, "smithy");   // the body's beat (#2884)
        setChanged();
        ItemStack out = made(sl, piece);
        sl.playSound(null, worldPosition, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.7f, 0.6f + 0.3f * turns / Stock.CRANK_BENCH.strokes());
        sl.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.2f, 0.8f);
        sl.sendParticles(ParticleTypes.CRIT, worldPosition.getX() + 0.5, worldPosition.getY() + 0.7, worldPosition.getZ() + 0.5, 2, 0.15, 0.05, 0.15, 0.03);
        if (turns < Stock.CRANK_BENCH.strokes()) {
            int done = turns;
            who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.PROGRESS, Stock.CRANK_BENCH.progress(done), out));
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
        intoTray(out);
        Cue.done(sl, worldPosition);
        player.ifPresent(p -> ExileXp.award(p, Skill.SMITHING, XP));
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

    @Override public Optional<Skill> skill() { return Optional.of(Skill.SMITHING); }

    @Override public int strokeTicks() { return 12; }

    private Optional<ItemStack> trayStack() {
        for (int i = 1; i <= TRAY_SLOTS; i++) if (!items.getStackInSlot(i).isEmpty()) return Optional.of(items.getStackInSlot(i).copy());
        return Optional.empty();
    }

    /** Whether the tray takes all one more piece gives. */
    private boolean roomFor(ItemStack piece) {
        if (!(level instanceof ServerLevel sl)) return false;
        ItemStack out = made(sl, piece);
        if (out.isEmpty()) return false;
        ItemStackHandler trial = new ItemStackHandler(TRAY_SLOTS);
        for (int i = 0; i < TRAY_SLOTS; i++) trial.setStackInSlot(i, items.getStackInSlot(i + 1).copy());
        return ItemHandlerHelper.insertItemStacked(trial, out, false).isEmpty();
    }

    private void intoTray(ItemStack stack) {
        ItemStack left = stack;
        for (int i = 1; i <= TRAY_SLOTS && !left.isEmpty(); i++) left = items.insertItem(i, left, false);
        if (!left.isEmpty()) Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, left);
    }

    private void showLoad() {
        if (level == null || level.isClientSide()) return;
        BlockState state = level.getBlockState(worldPosition);   // the level's: air while the bench is being broken
        boolean loaded = hasStock();
        if (state.hasProperty(DrawingBenchBlock.LOADED) && state.getValue(DrawingBenchBlock.LOADED) != loaded) {
            level.setBlock(worldPosition, state.setValue(DrawingBenchBlock.LOADED, loaded), 3);
        }
    }

    /** Drops everything when the bench is broken. */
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

    /** The sneak-look slip (layer 4): turns of the crank against the turns a piece takes. */
    @Override
    public List<Tell.Figure> figures() {
        ItemStack piece = items.getStackInSlot(0);
        if (piece.isEmpty()) return List.of();
        return List.of(new Tell.Figure(Tell.Figure.COUNT, piece.copyWithCount(1),
                Component.literal(turns + "/" + Stock.CRANK_BENCH.strokes())));
    }

    /** Read at rest, while a player looks (cue/Tell, docs/diegetic-tells.md layer 2). */
    @Override
    public @Nullable Tell.Dial dial() {
        ItemStack piece = items.getStackInSlot(0);
        if (piece.isEmpty() || !(level instanceof ServerLevel sl)) return null;
        return Tell.Dial.of(Cue.Gauge.PROGRESS, Stock.CRANK_BENCH.progress(turns), made(sl, piece));
    }
}
