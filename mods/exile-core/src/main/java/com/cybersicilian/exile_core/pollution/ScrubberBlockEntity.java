package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile_core.keep.KeepsState;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A scrubber: marks it for the emitter scan, and keeps the sulphuric acid it makes from the sulphur dioxide it takes
 * out of the air (#977, closing the loop of #266). Each {@link #SULPHUR_PER_ACID} of sulphur dioxide caught is one
 * acid, up to a stack; a hopper or a hand takes it out ({@link #output}), and breaking the scrubber spills it.
 */
public final class ScrubberBlockEntity extends BlockEntity implements KeepsState {
    /** Air units of sulphur dioxide caught per acid: a scrubber in air half sulphur dioxide makes one every three or four minutes. */
    public static final double SULPHUR_PER_ACID = 10;
    static final int MAX_ACID = 64;
    static final ResourceLocation ACID = ResourceLocation.fromNamespaceAndPath("chemlib", "sulfuric_acid");

    private double sulphur;
    private int acid;

    public ScrubberBlockEntity(BlockPos pos, BlockState state) { super(PollutionRegistry.SCRUBBER_BE.get(), pos, state); }

    /** The acid item (ChemLib's), or null without ChemLib: then nothing is kept. */
    static Item acidItem() { return BuiltInRegistries.ITEM.getOptional(ACID).orElse(null); }

    /** Counts sulphur dioxide this scrubber took in a step into acid; a full scrubber still scrubs, but keeps no more. */
    public void caught(double amount) {
        if (amount <= 0 || acidItem() == null || acid >= MAX_ACID) return;
        sulphur += amount;
        int whole = (int) Math.floor(sulphur / SULPHUR_PER_ACID);
        if (whole > 0) {
            acid = Math.min(MAX_ACID, acid + whole);
            sulphur -= whole * SULPHUR_PER_ACID;
        }
        setChanged();
    }

    public int acid() { return acid; }

    /** How far the next acid is, 0 to 1. */
    public double nextShare() { return Math.min(1, sulphur / SULPHUR_PER_ACID); }

    /** The acid as a stack, for spilling. */
    ItemStack takeAll() {
        Item item = acidItem();
        ItemStack out = item == null || acid <= 0 ? ItemStack.EMPTY : new ItemStack(item, acid);
        acid = 0;
        setChanged();
        return out;
    }

    /** One slot that only gives the acid. */
    public IItemHandler output() {
        return new IItemHandler() {
            @Override public int getSlots() { return 1; }

            @Override
            public ItemStack getStackInSlot(int slot) {
                Item item = acidItem();
                return slot != 0 || item == null || acid <= 0 ? ItemStack.EMPTY : new ItemStack(item, acid);
            }

            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                Item item = acidItem();
                if (slot != 0 || item == null || acid <= 0 || amount <= 0) return ItemStack.EMPTY;
                int n = Math.min(amount, acid);
                if (!simulate) {
                    acid -= n;
                    setChanged();
                }
                return new ItemStack(item, n);
            }

            @Override public int getSlotLimit(int slot) { return MAX_ACID; }

            @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
        };
    }

    @Override
    public Set<String> spilledKeys() { return Set.of("acid", "sulphur"); }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (acid > 0) tag.putInt("acid", acid);
        if (sulphur > 0) tag.putDouble("sulphur", sulphur);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        acid = tag.getInt("acid");
        sulphur = tag.getDouble("sulphur");
    }
}
