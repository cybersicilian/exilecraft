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
 */
public class PotteryStorageBlockEntity extends BlockEntity implements KeepsState {
    /** How long a room reading stands before the crock scans again (ticks); hoppers pull often. */
    private static final long ROOM_REFRESH_TICKS = 1200;
    private Spoilage.Storage roomStorage = Spoilage.Storage.WARM;
    private long roomReadAt = Long.MIN_VALUE;

    @Override
    public java.util.Set<String> spilledKeys() { return java.util.Set.of("items", "stored_day"); }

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

    /** A stack leaving the container: its batch day catches up with the slower ageing inside. */
    private ItemStack settle(ItemStack stack, int slot) {
        FoodStamp s = stack.get(ExileFood.STAMP.get());
        if (s == null) return stack;
        long days = today() - storedDay[slot];
        if (days <= 0) return stack;
        long day = Spoilage.leaveStorage(s.batchDay(), days, Spoilage.rate(roomStorage(), container));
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
            boolean wasEmpty = getStackInSlot(slot).isEmpty();
            ItemStack rest = super.insertItem(slot, stack, simulate);
            if (!simulate && wasEmpty && !getStackInSlot(slot).isEmpty()) storedDay[slot] = today();
            return rest;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemStack out = super.extractItem(slot, amount, simulate);
            return out.isEmpty() ? out : settle(out.copy(), slot);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.putLongArray("stored_day", storedDay);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        long[] d = tag.getLongArray("stored_day");
        System.arraycopy(d, 0, storedDay, 0, Math.min(d.length, storedDay.length));
    }
}
