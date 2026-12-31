package com.cybersicilian.exile_core.work;

import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile_core.keep.KeepsState;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/**
 * A Work Crate's contents (docs/station-work.md, #688): one row of nine that a station's worker draws from (an
 * <i>in</i> crate) or fills (an <i>out</i> crate). Unlike a chest it holds blocks too, since stations take sand and
 * logs, so it takes anything only while it stands against a station ({@link #touchesStation}); away from one it is a
 * crate of what it already holds, never a way round the chest rule.
 *
 * <p>Automation (hoppers, Create funnels and chutes) goes through {@link WorldlyContainer}: an <i>in</i> crate is
 * filled and never emptied by it, an <i>out</i> crate emptied and never filled. A worker reaches past that through
 * {@link #worker()}.
 */
@KeepsState.Exempt("Contents spill when it breaks; the lid's mark is the block state and resets to in.")
public final class WorkCrateBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider, Moves {
    public static final int LID = 0, MARK = 1;
    public static final int SLOTS = 9;
    private static final int[] ALL = {0, 1, 2, 3, 4, 5, 6, 7, 8};

    private final PartState parts = new PartState(2);
    /** Players with it open: the lid stands open while there are any. */
    private int open;
    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private final IItemHandlerModifiable worker = new InvWrapper(this) {
        // The worker puts things into any crate (an out crate's output, an in crate's leftovers) wherever it stands.
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return insertAnyway(slot, stack, simulate);
        }

        @Override public boolean isItemValid(int slot, ItemStack stack) { return true; }
    };

    public WorkCrateBlockEntity(BlockPos pos, BlockState state) {
        super(WorkRegistry.WORK_CRATE_BE.get(), pos, state);
    }

    public WorkMark mark() {
        return getBlockState().getValue(WorkCrateBlock.MARK);
    }

    @Override
    public PartState parts() { return parts; }

    @Override
    public float want(int part) { return part == MARK ? mark() == WorkMark.OUT ? 1 : 0 : parts.target(part); }

    @Override
    public boolean triggerEvent(int part, int value) { return parts.event(this, part, value) || super.triggerEvent(part, value); }

    @Override
    public void startOpen(Player player) {
        if (!player.isSpectator() && open++ == 0) parts.set(this, LID, 1);
    }

    @Override
    public void stopOpen(Player player) {
        if (!player.isSpectator() && --open <= 0) {
            open = 0;
            parts.set(this, LID, 0);
            if (level != null) level.playSound(null, worldPosition, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.5f, 1.1f);
        }
    }

    /** Every slot, with none of automation's rules: what a station's worker takes from and puts into. */
    public IItemHandlerModifiable worker() {
        return worker;
    }

    /** True while a station stands against one of its faces. */
    public boolean touchesStation() {
        return level instanceof ServerLevel sl && WorkCrates.station(sl, worldPosition).isPresent();
    }

    private ItemStack insertAnyway(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack here = items.get(slot);
        if (!here.isEmpty() && !ItemStack.isSameItemSameComponents(here, stack)) return stack;
        int limit = Math.min(getMaxStackSize(), stack.getMaxStackSize());
        int move = Math.min(stack.getCount(), limit - here.getCount());
        if (move <= 0) return stack;
        if (!simulate) {
            if (here.isEmpty()) items.set(slot, stack.copyWithCount(move));
            else here.grow(move);
            setChanged();
        }
        return stack.copyWithCount(stack.getCount() - move);
    }

    // --- Container: the player's screen and anything that fills or empties it --------------------------------

    @Override public int getContainerSize() { return SLOTS; }

    @Override
    public boolean isEmpty() {
        for (ItemStack s : items) if (!s.isEmpty()) return false;
        return true;
    }

    @Override public ItemStack getItem(int slot) { return items.get(slot); }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack out = ContainerHelper.removeItem(items, slot, amount);
        if (!out.isEmpty()) setChanged();
        return out;
    }

    @Override public ItemStack removeItemNoUpdate(int slot) { return ContainerHelper.takeItem(items, slot); }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        setChanged();
    }

    /** Anything, but only while it stands against a station (so it never stores blocks away from one). */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return touchesStation();
    }

    @Override public int[] getSlotsForFace(Direction side) { return ALL; }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return mark() == WorkMark.IN && canPlaceItem(slot, stack) && passesLid(stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return mark() == WorkMark.OUT && passesLid(stack);
    }

    private boolean passesLid(ItemStack stack) {
        return !(level instanceof ServerLevel server)
                || WorkCrates.selector(server, worldPosition).map(rule -> rule.test(stack)).orElse(true);
    }

    @Override
    public boolean stillValid(Player player) {
        return level != null && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 64.0;
    }

    @Override
    public void clearContent() {
        items.clear();
        setChanged();
    }

    // --- MenuProvider ------------------------------------------------------------------------------------------

    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }

    /**
     * A chest screen of one row, take-only away from a station (#2568). Clicks, drags and number-key swaps into it go
     * through {@code Slot.mayPlace}, which {@code SlotItemsOnlyMixin} answers from {@link #canPlaceItem}; a shift-click
     * merges into a matching stack without asking {@code mayPlace}, so it is refused here.
     */
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new ChestMenu(MenuType.GENERIC_9x1, id, inv, this, 1) {
            @Override
            public ItemStack quickMoveStack(Player who, int index) {
                if (index >= SLOTS && !touchesStation()) return ItemStack.EMPTY;
                return super.quickMoveStack(who, index);
            }
        };
    }

    // --- saving ------------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.clear();
        ContainerHelper.loadAllItems(tag, items, registries);
    }
}
