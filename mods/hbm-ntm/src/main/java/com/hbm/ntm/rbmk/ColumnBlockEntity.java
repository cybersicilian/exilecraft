package com.hbm.ntm.rbmk;

import com.hbm.ntm.rbmk.sim.ColumnState;
import com.hbm.ntm.rbmk.sim.ColumnType;
import com.hbm.ntm.rbmk.sim.Rod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One RBMK column (upstream {@code TileEntityRBMKBase} and its kinds): it keeps the column's {@link ColumnState} and
 * what it holds, and saves both. It does not tick: the formed reactor steps every column at once ({@link RbmkReactor}),
 * so an unformed column is still. The outgasser holds a stack to irradiate and what it made.
 */
public final class ColumnBlockEntity extends BlockEntity {
    /** Most an outgasser takes at once, and the most it holds made. */
    public static final int OUTGAS_STACK = 16;

    public final ColumnState state;
    private ItemStack outgasIn = ItemStack.EMPTY, outgasOut = ItemStack.EMPTY;

    public ColumnBlockEntity(BlockPos pos, BlockState blockState) {
        super(RbmkRegistry.COLUMN_BE.get(), pos, blockState);
        this.state = new ColumnState(blockState.getBlock() instanceof ColumnBlock c ? c.type : ColumnType.BLANK);
    }

    public ColumnType type() { return state.type; }

    /** Puts a rod in; false when the column takes no rod or has no room. */
    public boolean insertRod(ItemStack stack) {
        if (!(stack.getItem() instanceof FuelRodItem)) return false;
        Rod rod = FuelRodItem.rodOf(stack);
        if (state.type == ColumnType.FUEL && state.rod == null) state.rod = rod;
        else if (state.type == ColumnType.STORAGE && state.stored.size() < ColumnType.STORAGE.rodSlots()) state.stored.add(rod);
        else return false;
        setChanged();
        return true;
    }

    /** The rod a hand would lift: the fuel rod, else the coolest stored one; null when there is none. */
    public Rod peekRod() {
        if (state.type == ColumnType.FUEL) return state.rod;
        Rod coolest = null;
        for (Rod r : state.stored) if (coolest == null || r.hull < coolest.hull) coolest = r;
        return coolest;
    }

    /** Takes {@link #peekRod()} out as a stack; a fully bred breeder comes out as the fuel it bred (#2775). */
    public ItemStack takeRod() {
        Rod rod = peekRod();
        if (rod == null) return ItemStack.EMPTY;
        if (state.type == ColumnType.FUEL) state.rod = null;
        else state.stored.remove(rod);
        setChanged();
        return FuelRodItem.stackOf(rod.takenOut());
    }

    /** Loads the outgasser from {@code stack} (shrinking it); false when it doesn't take it. */
    public boolean insertOutgas(ItemStack stack) {
        if (state.type != ColumnType.OUTGASSER || Outgassing.result(stack).isEmpty()) return false;
        if (!outgasIn.isEmpty() && !ItemStack.isSameItemSameComponents(outgasIn, stack)) return false;
        int room = OUTGAS_STACK - outgasIn.getCount();
        if (room <= 0) return false;
        int moved = Math.min(room, stack.getCount());
        if (outgasIn.isEmpty()) outgasIn = stack.copyWithCount(moved);
        else outgasIn.grow(moved);
        stack.shrink(moved);
        refreshOutgas();
        setChanged();
        return true;
    }

    /** Takes out what the outgasser made, else what it still holds; empty when it holds nothing. */
    public ItemStack takeOutgas() {
        ItemStack out = !outgasOut.isEmpty() ? outgasOut : outgasIn;
        if (out.isEmpty()) return ItemStack.EMPTY;
        if (out == outgasOut) outgasOut = ItemStack.EMPTY;
        else outgasIn = ItemStack.EMPTY;
        refreshOutgas();
        setChanged();
        return out;
    }

    /** {@code batches} irradiations finished this tick: each turns one input into its product, while there is room. */
    public void finishOutgas(int batches) {
        for (int i = 0; i < batches && !outgasIn.isEmpty(); i++) {
            ItemStack made = Outgassing.result(outgasIn);
            if (made.isEmpty() || !room(made)) break;
            if (outgasOut.isEmpty()) outgasOut = made;
            else outgasOut.grow(made.getCount());
            outgasIn.shrink(1);
        }
        refreshOutgas();
        setChanged();
    }

    public ItemStack outgasIn() { return outgasIn; }

    public ItemStack outgasOut() { return outgasOut; }

    private boolean room(ItemStack made) {
        return outgasOut.isEmpty() || ItemStack.isSameItemSameComponents(outgasOut, made)
                && outgasOut.getCount() + made.getCount() <= Math.min(OUTGAS_STACK, outgasOut.getMaxStackSize());
    }

    /** Whether the outgasser has something it can irradiate and room for it. */
    private void refreshOutgas() {
        ItemStack made = Outgassing.result(outgasIn);
        state.canOutgas = !made.isEmpty() && room(made);
        if (outgasIn.isEmpty()) state.outgasProgress = 0;
    }

    /** Drops everything it holds (broken, or melted into nothing). */
    public void dropContents(Level level, BlockPos pos) {
        if (state.rod != null) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), FuelRodItem.stackOf(state.rod.takenOut()));
        for (Rod r : state.stored) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), FuelRodItem.stackOf(r.takenOut()));
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), outgasIn);
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), outgasOut);
        state.rod = null;
        state.stored.clear();
        outgasIn = outgasOut = ItemStack.EMPTY;
    }

    /** Clears what it holds without dropping it (a meltdown takes it into the debris). */
    public void lose() {
        state.rod = null;
        state.stored.clear();
        outgasIn = outgasOut = ItemStack.EMPTY;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider regs) {
        super.saveAdditional(tag, regs);
        tag.putDouble("heat", state.heat);
        tag.putDouble("level", state.level);
        tag.putDouble("target", state.target);
        tag.putDouble("start", state.startLevel);
        tag.putDouble("outgas", state.outgasProgress);
        ListTag rods = new ListTag();
        if (state.rod != null) rods.add(FuelRodItem.stackOf(state.rod).save(regs));
        for (Rod r : state.stored) rods.add(FuelRodItem.stackOf(r).save(regs));
        tag.put("rods", rods);
        if (!outgasIn.isEmpty()) tag.put("in", outgasIn.save(regs));
        if (!outgasOut.isEmpty()) tag.put("out", outgasOut.save(regs));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider regs) {
        super.loadAdditional(tag, regs);
        state.heat = Math.max(20, tag.getDouble("heat"));
        state.level = tag.getDouble("level");
        state.target = tag.getDouble("target");
        state.startLevel = tag.getDouble("start");
        state.outgasProgress = tag.getDouble("outgas");
        state.rod = null;
        state.stored.clear();
        for (Tag t : tag.getList("rods", Tag.TAG_COMPOUND)) {
            ItemStack s = ItemStack.parseOptional(regs, (CompoundTag) t);
            if (!(s.getItem() instanceof FuelRodItem)) continue;
            Rod rod = FuelRodItem.rodOf(s);
            if (state.type == ColumnType.FUEL && state.rod == null) state.rod = rod;
            else if (state.type == ColumnType.STORAGE) state.stored.add(rod);
        }
        outgasIn = tag.contains("in") ? ItemStack.parseOptional(regs, tag.getCompound("in")) : ItemStack.EMPTY;
        outgasOut = tag.contains("out") ? ItemStack.parseOptional(regs, tag.getCompound("out")) : ItemStack.EMPTY;
        refreshOutgas();
    }
}
