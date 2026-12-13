package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.FoodStamp;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.world.RoomClimates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * A crock's or storage jar's contents (By hand tab: the first containers that slow spoilage). Items only: placeable
 * blocks belong in a stockpile (Design tab: Storage). Food ages slower inside: each slot remembers the day its stack
 * went in, and a stack coming out has its batch day moved later by the container's rate (rules:
 * {@link Spoilage#rate(Spoilage.Storage, Spoilage.Container)}), so food in a crock ages half as fast. The room's
 * climate (#436) sets the room rate: a crock in a cellar keeps twice as long, one in a hot desert hut less. The room
 * is read when a stack leaves, at a day's average sun, and that rate covers all the days it was stored.
 *
 * <p>A storage jar holding food takes wax as its seal (#169): what aged so far is settled when it is sealed, and
 * nothing inside ages until the seal is broken ({@link Spoilage.Storage#SEALED}, whatever the room). A sealed jar
 * takes nothing in and gives nothing out, to hands or hoppers, until it is opened.
 */
public class PotteryStorageBlockEntity extends BlockEntity implements KeepsState, com.cybersicilian.exile_core.part.Moves {
    /** The jar's wax cap (#1842): a part that sets over the mouth while the jar is sealed. */
    public static final int CAP = 0;
    private final com.cybersicilian.exile_core.part.PartState parts = new com.cybersicilian.exile_core.part.PartState(1);

    @Override
    public com.cybersicilian.exile_core.part.PartState parts() { return parts; }

    /** The block's own state says: sealed, the cap is on. */
    @Override
    public float want(int part) {
        return getBlockState().hasProperty(PotteryStorageBlock.SEALED) && getBlockState().getValue(PotteryStorageBlock.SEALED) ? 1 : 0;
    }
    /** How long a room reading stands before the crock scans again (ticks); hoppers pull often. */
    private static final long ROOM_REFRESH_TICKS = 1200;
    private Spoilage.Storage roomStorage = Spoilage.Storage.WARM;
    private long roomReadAt = Long.MIN_VALUE;
    private boolean sealed;

    @Override
    public java.util.Set<String> spilledKeys() { return java.util.Set.of("items", "stored_day", "sealed"); }

    private final Spoilage.Container container;
    private final long[] storedDay;
    private final Handler items;

    public PotteryStorageBlockEntity(BlockPos pos, BlockState state) {
        super(PotteryRegistry.STORAGE_BE.get(), pos, state);
        PotteryStorageBlock block = state.getBlock() instanceof PotteryStorageBlock b ? b : null;
        container = block == null ? Spoilage.Container.STORAGE_JAR : block.container();
        int slots = block == null ? 6 : block.slots();
        storedDay = new long[slots];
        items = new Handler(slots);
    }

    public IItemHandler items() { return items; }

    public Handler handler() { return items; }

    private long today() { return level == null ? 0L : FoodStacks.today(level); }

    /** The room's storage band, from the room scan at most once a minute; warm with no level. */
    public Spoilage.Storage roomStorage() {
        if (level == null) return Spoilage.Storage.WARM;
        long now = level.getGameTime();
        if (roomReadAt == Long.MIN_VALUE || now - roomReadAt >= ROOM_REFRESH_TICKS) {
            roomStorage = RoomClimates.at(level, worldPosition, RoomClimate.AVERAGE_SUN).storage();
            roomReadAt = now;
        }
        return roomStorage;
    }

    public boolean sealed() { return sealed; }

    /** Only a storage jar takes a wax seal; a crock is already lidded. */
    public boolean sealable() { return container == Spoilage.Container.STORAGE_JAR; }

    /** True when some stack inside is food that ages (carries a batch stamp): only then is a seal worth its wax. */
    public boolean holdsFood() {
        for (int i = 0; i < items.getSlots(); i++) if (items.getStackInSlot(i).get(ExileFood.STAMP.get()) != null) return true;
        return false;
    }

    /** Seals or opens the jar. Either way the days so far are settled first, at the rate that held until now. */
    public void setSealed(boolean seal) {
        if (seal == sealed) return;
        for (int i = 0; i < items.getSlots(); i++) {
            ItemStack stack = items.getStackInSlot(i);
            if (stack.isEmpty()) continue;
            settle(stack, i);
            storedDay[i] = today();
        }
        sealed = seal;
        setChanged();
        // The block shows the wax cap (#2911); a crock has no seal, but carries the property all the same.
        if (level != null && !level.isClientSide() && getBlockState().hasProperty(PotteryStorageBlock.SEALED))
            level.setBlock(worldPosition, getBlockState().setValue(PotteryStorageBlock.SEALED, seal), 3);
    }

    /** A stack leaving the container: its batch day catches up with the slower ageing inside (none while sealed). */
    private ItemStack settle(ItemStack stack, int slot) {
        FoodStamp s = stack.get(ExileFood.STAMP.get());
        if (s == null) return stack;
        long days = today() - storedDay[slot];
        if (days <= 0) return stack;
        double rate = sealed ? Spoilage.Storage.SEALED.rate() : Spoilage.rate(roomStorage(), container);
        long day = Spoilage.leaveStorage(s.batchDay(), days, rate);
        stack.set(ExileFood.STAMP.get(), new FoodStamp(day, s.grade(), s.cookLevel(), s.freshDays(), s.rotDays(), s.rots()));
        return stack;
    }

    public final class Handler extends ItemStackHandler {
        Handler(int slots) { super(slots); }

        @Override
        protected void onContentsChanged(int slot) { setChanged(); }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) { return PotteryStorageBlock.accepts(stack); }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (sealed) return stack;
            boolean wasEmpty = getStackInSlot(slot).isEmpty();
            ItemStack rest = super.insertItem(slot, stack, simulate);
            if (!simulate && wasEmpty && !getStackInSlot(slot).isEmpty()) storedDay[slot] = today();
            return rest;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (sealed) return ItemStack.EMPTY;
            ItemStack out = super.extractItem(slot, amount, simulate);
            return out.isEmpty() ? out : settle(out.copy(), slot);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.putLongArray("stored_day", storedDay);
        if (sealed) tag.putBoolean("sealed", true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        long[] d = tag.getLongArray("stored_day");
        System.arraycopy(d, 0, storedDay, 0, Math.min(d.length, storedDay.length));
        sealed = tag.getBoolean("sealed");
    }
}
