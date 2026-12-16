package com.cybersicilian.exile_core.stoneworks;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Stone;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.event.NicheMakes;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.work.CrankedBlockEntity;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Swing;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Worker;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The crank stone saw's bed, grit box, trough and tray ({@link CrankStoneSawBlock}). Slot {@link #BED} holds the
 * blocks waiting, up to {@link Stone#CRANK_STONE_SAW}'s batch; slot {@link #SAND} the sand for the grit box; the rest
 * are the tray. Each {@link Stone#CRANK_STONE_SAW} turns cut one block into its slabs or a tile ({@link StoneDressing}),
 * spending a cut of grit (a sand gives {@link Stone#GRIT_CUTS}) and of water (a bucket gives {@link Stone#WATER_CUTS},
 * by hand or by pipe through its fluid handler, #2681; kept in {@link Stone#waterParts parts});
 * every {@link Stone#GRIT_CUTS}-th block leaves a gravel of offcuts. A block is cut only when the tray has room for
 * all it gives. Turns in progress, the grit, the water and the cut are saved.
 */
@KeepsState.Exempt("Its stone, sand and tray spill when broken; its grit and water are a moment's refill, its cut a click.")
public final class CrankStoneSawBlockEntity extends CrankedBlockEntity implements Workable.Station, Tell {
    /** The water in the trough, the sand in the grit box, and the fence (0 slabs, 1 tiles). */
    public static final int WATER = OWN, GRIT = OWN + 1, FENCE = OWN + 2;
    static final int BED = 0, SAND = 1, TRAY_FROM = 2, TRAY_SLOTS = 4;
    /** Calories a block costs a player at the crank, as a log at the crank sawmill. */
    static final double CALORIES = 2;
    private int turns, grit, water, cuts;   // water in parts (Stone.waterParts)
    private boolean tiles;
    private final ItemStackHandler items = new ItemStackHandler(TRAY_FROM + TRAY_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            contents();
            if (slot == BED) showLoad();
            if (slot == SAND) gauges();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot == SAND) return stack.is(ItemTags.SAND);
            return slot != BED || cuttable(stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            if (slot == BED) return Stone.CRANK_STONE_SAW.batch();
            return slot == SAND ? 16 : 64;
        }
    };

    /** What hoppers and Create see: stone onto the bed, sand into the grit box, and only the tray comes out. */
    private final IItemHandler access = new IItemHandler() {
        @Override public int getSlots() { return items.getSlots(); }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return items.isItemValid(slot, stack); }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot < TRAY_FROM ? items.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot < TRAY_FROM ? ItemStack.EMPTY : items.extractItem(slot, amount, simulate);
        }
    };

    public CrankStoneSawBlockEntity(BlockPos pos, BlockState state) {
        super(StoneRegistry.CRANK_STONE_SAW_BE.get(), pos, state, 3);
    }

    public IItemHandler access() { return access; }

    /** The trough, for pipes (#2681): water in, nothing out. */
    private final IFluidHandler trough = new IFluidHandler() {
        @Override public int getTanks() { return 1; }

        @Override
        public FluidStack getFluidInTank(int tank) {
            int mb = water / Stone.WATER_CUTS;
            return mb <= 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, mb);
        }

        @Override public int getTankCapacity(int tank) { return Stone.TROUGH_PARTS / Stone.WATER_CUTS; }

        @Override public boolean isFluidValid(int tank, FluidStack stack) { return stack.is(Fluids.WATER); }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!resource.is(Fluids.WATER)) return 0;
            int mb = Math.min(resource.getAmount(), Stone.roomMb(water));
            if (mb > 0 && action.execute()) {
                water += Stone.waterParts(mb);
                setChanged();
                showLoad();
            }
            return mb;
        }

        @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }

        @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
    };

    public IFluidHandler trough() { return trough; }

    boolean loaded() { return !items.getStackInSlot(BED).isEmpty(); }

    /** Whether it takes {@code stack} by hand: a block it cuts, or sand. */
    boolean takes(ItemStack stack) {
        return stack.is(ItemTags.SAND) || cuttable(stack);
    }

    /** A block it cuts to slabs or tiles, whichever it is set to: the cheap check is that it is a block at all. */
    private boolean cuttable(ItemStack stack) {
        return stack.getItem() instanceof BlockItem && !stack.is(ItemTags.SAND) && level != null
                && (!StoneDressing.slabs(level, stack).isEmpty() || !StoneDressing.cut(level, stack, "tile").isEmpty());
    }

    /** What one block of the bed is cut into at the saw's setting, or empty when it doesn't cut that way. */
    ItemStack product() {
        ItemStack stone = items.getStackInSlot(BED);
        if (level == null || stone.isEmpty()) return ItemStack.EMPTY;
        return tiles ? StoneDressing.cut(level, stone, "tile") : StoneDressing.slabs(level, stone);
    }

    boolean tiles() { return tiles; }

    /** The rip fence: slabs or tiles. Turns in progress start over. */
    void toggle(Worker who) {
        tiles = !tiles;
        turns = 0;
        gauges();
        worked();
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6f, tiles ? 1.2f : 0.9f);
        ItemStack shows = product();
        who.cue(p -> Cue.show(p, worldPosition, shows.isEmpty() ? new ItemStack(tiles ? Items.STONE_BRICKS : Items.STONE_SLAB) : shows));
    }

    /** Pours a water bucket into the trough; false when it is too full for another. */
    boolean water(Worker who, ItemStack bucket, Player player, InteractionHand hand) {
        if (!fill()) return false;
        if (who.spends()) player.setItemInHand(hand, ItemUtils.createFilledResult(bucket, player, new ItemStack(Items.BUCKET)));
        return true;
    }

    /** A bucket's worth into the trough; false when it is too full for another. */
    private boolean fill() {
        if (Stone.roomMb(water) < Stone.BUCKET_MB) return false;
        water += Stone.waterParts(Stone.BUCKET_MB);
        setChanged();
        showLoad();
        level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.8f, 1.0f);
        return true;
    }

    @Override
    public Step next() {
        Optional<ItemStack> out = trayStack();
        if (out.isPresent() && (!loaded() || !roomFor())) return new Step.Take(out.get());
        if (!loaded()) return Step.Load.batchOf("stone", this::cuttable, Stone.CRANK_STONE_SAW.batch(), new ItemStack(Items.STONE)).oneKind();   // a bed-load of one stone a haul (#2818, #2827)
        if (grit == 0 && items.getStackInSlot(SAND).isEmpty())
            return Step.Load.batchOf("sand", s -> s.is(ItemTags.SAND), items.getSlotLimit(SAND), new ItemStack(Items.SAND)).oneKind();   // one slot, one sand (#2827)
        if (water < Stone.CUT_PARTS) return Step.Load.of("water", s -> s.is(Items.WATER_BUCKET), new ItemStack(Items.WATER_BUCKET));
        return Step.Stroke.bareHanded();
    }

    @Override
    public boolean offer(Worker who, ItemStack held) {
        if (held.is(Items.WATER_BUCKET)) {   // a worker's bucket: the empty bucket goes back to them
            if (!fill()) return false;
            if (who.spends()) {
                held.shrink(1);
                who.receive(new ItemStack(Items.BUCKET));
            }
            return true;
        }
        int slot = held.is(ItemTags.SAND) ? SAND : BED;
        ItemStack in = who.spends() ? held : held.copy();
        ItemStack left = items.insertItem(slot, in.copy(), false);
        int taken = in.getCount() - left.getCount();
        if (taken <= 0) return false;
        if (who.spends()) held.shrink(taken);
        level.playSound(null, worldPosition, slot == SAND ? SoundEvents.SAND_PLACE : SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.8f, 0.8f);
        return true;
    }

    /** One turn of the crank; false (with the cue for what it lacks) when it can't cut. */
    @Override
    public boolean stroke(Worker who, ItemStack tool) {
        if (!(level instanceof ServerLevel sl)) return false;
        ItemStack stone = items.getStackInSlot(BED);
        Why why = stone.isEmpty() ? Why.EMPTY : product().isEmpty() ? Why.CHOOSE : !hasGrit() ? Why.MISSING
                : water < Stone.CUT_PARTS ? Why.EMPTY : !roomFor() ? Why.FULL : null;
        if (why != null) {
            ItemStack wanted = why == Why.MISSING ? new ItemStack(Items.SAND) : stone.isEmpty() ? new ItemStack(Items.STONE)
                    : why == Why.EMPTY ? new ItemStack(Items.WATER_BUCKET) : ItemStack.EMPTY;
            who.cue(p -> {
                if (wanted.isEmpty()) Cue.no(p, worldPosition, why);
                else Cue.want(p, worldPosition, wanted);
            });
            return false;
        }
        turns += Swing.stroke(who, worldPosition, strokeTicks(), null, WorkBeat.CRANK, "masonry");
        turned();
        setChanged();
        ItemStack made = product();
        sl.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.5f, 0.6f + 0.3f * Math.min(1f, turns / (float) Stone.CRANK_STONE_SAW.strokes()));
        if (stone.getItem() instanceof BlockItem block) {
            motes(sl, new BlockParticleOption(ParticleTypes.BLOCK, block.getBlock().defaultBlockState()), 4, 8, 12 - 8 * done(), 5, 0.06, 0.05);
            motes(sl, ParticleTypes.SPLASH, 3, 8, 5, 9.5, 0.2, 0);   // the wet grit runs off
        }
        if (turns < Stone.CRANK_STONE_SAW.strokes()) {
            int done = turns;
            who.cue(p -> Cue.glance(p, worldPosition, Cue.Gauge.PROGRESS, Stone.CRANK_STONE_SAW.progress(done), made));
            return true;
        }
        // a stroke in a full swing ({@link Swing}) may finish more than one
        Optional<ServerPlayer> player = who.asPlayer().filter(p -> !(p instanceof FakePlayer));
        while (turns >= Stone.CRANK_STONE_SAW.strokes() && loaded() && hasGrit() && water >= Stone.CUT_PARTS && roomFor()) {
            if (player.isPresent() && who.spends() && !ExileXp.of(player.get()).calories().trySpend(CALORIES)) {
                Cue.spent(player.get());   // the last turn waits for a meal
                break;
            }
            turns -= Stone.CRANK_STONE_SAW.strokes();
            if (grit == 0) {
                items.extractItem(SAND, 1, false);
                grit = Stone.GRIT_CUTS;
            }
            grit--;
            water -= Stone.CUT_PARTS;
            cuts++;
            items.extractItem(BED, 1, false);
            for (ItemStack s : made(made.copy(), cuts)) intoTray(s);
            Cue.done(sl, worldPosition);
            player.ifPresent(p -> NicheActs.credit(p, NicheMakes.MASONRY, BuiltInRegistries.ITEM.getKey(made.getItem()), made.getCount()));
        }
        showLoad();
        turns = loaded() ? Math.min(turns, Stone.CRANK_STONE_SAW.strokes() - 1) : 0;
        worked();
        return true;
    }

    private boolean hasGrit() {
        return grit > 0 || !items.getStackInSlot(SAND).isEmpty();
    }

    /** Takes the tray's first stack, for a worker. */
    @Override
    public ItemStack take(Worker who) {
        for (int i = TRAY_FROM; i < TRAY_FROM + TRAY_SLOTS; i++) {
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

    /** No skill of its own: it trains Masonry through its niche act. */
    @Override public Optional<Skill> skill() { return Optional.empty(); }

    @Override public int strokeTicks() { return 12; }

    private Optional<ItemStack> trayStack() {
        for (int i = TRAY_FROM; i < TRAY_FROM + TRAY_SLOTS; i++) {
            if (!items.getStackInSlot(i).isEmpty()) return Optional.of(items.getStackInSlot(i).copy());
        }
        return Optional.empty();
    }

    /** What the {@code cut}-th block gives: its cut, and a gravel of offcuts every eighth. */
    private static List<ItemStack> made(ItemStack piece, int nth) {
        List<ItemStack> out = new ArrayList<>(List.of(piece.copy()));
        int gravel = Stone.offcuts(nth);
        if (gravel > 0) out.add(new ItemStack(Items.GRAVEL, gravel));
        return out;
    }

    /** Whether the tray takes all the next block gives. */
    private boolean roomFor() {
        ItemStack made = product();
        if (made.isEmpty()) return false;
        ItemStackHandler trial = new ItemStackHandler(TRAY_SLOTS);
        for (int i = 0; i < TRAY_SLOTS; i++) trial.setStackInSlot(i, items.getStackInSlot(TRAY_FROM + i).copy());
        for (ItemStack s : made(made, cuts + 1)) {
            if (!ItemHandlerHelper.insertItemStacked(trial, s, false).isEmpty()) return false;
        }
        return true;
    }

    private void intoTray(ItemStack stack) {
        ItemStack left = stack;
        for (int i = TRAY_FROM; i < TRAY_FROM + TRAY_SLOTS && !left.isEmpty(); i++) left = items.insertItem(i, left, false);
        if (!left.isEmpty()) Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, left);
    }

    /** The block state shows the bed's stone (loaded) and the trough's water (wet). */
    private void showLoad() {
        if (level == null || level.isClientSide()) return;
        gauges();
        BlockState state = level.getBlockState(worldPosition);   // the level's: air while the saw is being broken
        if (!state.hasProperty(CrankStoneSawBlock.LOADED)) return;
        BlockState shown = state.setValue(CrankStoneSawBlock.LOADED, loaded()).setValue(CrankStoneSawBlock.WET, water > 0);
        if (shown != state) level.setBlock(worldPosition, shown, 3);
    }

    // --- how it looks ({@link CrankedBlockEntity}) ---

    @Override protected double done() { return Math.min(1, turns / (double) Stone.CRANK_STONE_SAW.strokes()); }

    /** The block in the saw. */
    @Override
    protected void feed(List<Shown> out) {
        if (loaded()) out.add(new Shown(items.getStackInSlot(BED).copyWithCount(1), 8, 8, 9.5f, 0, 0, 0, 1));
    }

    @Override
    protected List<ItemStack> tray() {
        List<ItemStack> out = new ArrayList<>();
        for (int i = TRAY_FROM; i < TRAY_FROM + TRAY_SLOTS; i++) {
            if (!items.getStackInSlot(i).isEmpty()) out.add(items.getStackInSlot(i));
        }
        return out;
    }

    /** The trough, the grit box and the fence stand where they are. */
    private void gauges() {
        parts.set(this, WATER, water / (float) Stone.TROUGH_PARTS);
        int sand = items.getStackInSlot(SAND).getCount();
        parts.set(this, GRIT, grit == 0 && sand == 0 ? 0 : (sand + 1) / (items.getSlotLimit(SAND) + 1f));
        parts.set(this, FENCE, tiles ? 1 : 0);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) gauges();
    }

    @Override protected Vec3 trayFloor() { return new Vec3(8, 3, 1.75); }

    /** Drops everything when the saw is broken. */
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
        tag.putInt("grit", grit);
        tag.putInt("water_parts", water);
        tag.putInt("cuts", cuts);
        tag.putBoolean("tiles", tiles);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("items")) items.deserializeNBT(registries, tag.getCompound("items"));
        turns = tag.getInt("turns");
        grit = tag.getInt("grit");
        // saws saved before #2681 kept whole cuts under "water"
        water = tag.contains("water_parts") ? tag.getInt("water_parts") : tag.getInt("water") * Stone.CUT_PARTS;
        cuts = tag.getInt("cuts");
        tiles = tag.getBoolean("tiles");
    }

    /** The sneak-look slip (layer 4): turns against a block's, and the cuts of grit and water left. */
    @Override
    public List<Tell.Figure> figures() {
        List<Tell.Figure> out = new ArrayList<>();
        ItemStack stone = items.getStackInSlot(BED);
        if (!stone.isEmpty()) {
            out.add(new Tell.Figure(Tell.Figure.COUNT, stone.copyWithCount(1), Component.literal(turns + "/" + Stone.CRANK_STONE_SAW.strokes())));
        }
        out.add(Tell.Figure.of(Tell.Figure.FUEL, Items.SAND, String.valueOf(grit + Stone.GRIT_CUTS * items.getStackInSlot(SAND).getCount())));
        out.add(Tell.Figure.of(Tell.Figure.FUEL, Items.WATER_BUCKET, water / Stone.CUT_PARTS + "/" + Stone.WATER_MAX));
        return out;
    }

    /** Read at rest, while a player looks (cue/Tell, docs/diegetic-tells.md layer 2). */
    @Override
    public @Nullable Tell.Dial dial() {
        ItemStack made = product();
        if (made.isEmpty()) return null;
        return Tell.Dial.of(Cue.Gauge.PROGRESS, Stone.CRANK_STONE_SAW.progress(turns), made);
    }
}
