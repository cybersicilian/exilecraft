package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile_core.part.PartState;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A scrubber: marks it for the emitter scan, and keeps the sulphuric acid it makes from the sulphur dioxide it takes
 * out of the air (#977, closing the loop of #266). Each {@link #SULPHUR_PER_ACID} of sulphur dioxide caught is one
 * acid, up to a stack; a hopper or a hand takes it out ({@link #output}), and breaking the scrubber spills it.
 * Sulphur dioxide piped in ({@link #intake}, {@code #c:sulfur_dioxide}: a roast's captured gas, #795) becomes acid
 * too, one per {@link #GAS_PER_ACID} mB, so a roast line feeds its own acid leach.
 */
public final class ScrubberBlockEntity extends BlockEntity implements KeepsState, Moves {
    /** The acid in the sight tube on its front. Its fan turns by itself. */
    public static final int TUBE = 0;
    /** Air units of sulphur dioxide caught per acid: a scrubber in air half sulphur dioxide makes one every three or four minutes. */
    public static final double SULPHUR_PER_ACID = 10;
    static final int MAX_ACID = 64;
    static final ResourceLocation ACID = ResourceLocation.fromNamespaceAndPath("chemlib", "sulfuric_acid");
    /** mB of piped sulphur dioxide per acid: a roast's bucket makes four, and an item drain pours each as 250 mB. */
    public static final int GAS_PER_ACID = 250;
    static final TagKey<Fluid> SULPHUR_DIOXIDE = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath("c", "sulfur_dioxide"));

    private double sulphur;
    private int acid;
    private int gas;
    private final PartState parts = new PartState(1);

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
        kept();
    }

    public int acid() { return acid; }

    @Override
    public PartState parts() { return parts; }

    @Override
    public boolean triggerEvent(int part, int value) { return parts.event(this, part, value) || super.triggerEvent(part, value); }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        parts.write(tag);
        return tag;
    }

    /** The acid changed: it is saved, and the tube stands as full as it is. */
    private void kept() {
        setChanged();
        parts.set(this, TUBE, acid / (float) MAX_ACID);
    }

    /** One tank that only takes sulphur dioxide, turning it straight into acid; nothing is drained from it. */
    public IFluidHandler intake() {
        return new IFluidHandler() {
            @Override public int getTanks() { return 1; }

            @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }

            @Override public int getTankCapacity(int tank) { return GAS_PER_ACID; }

            @Override public boolean isFluidValid(int tank, FluidStack stack) { return stack.is(SULPHUR_DIOXIDE); }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                if (resource.isEmpty() || !resource.is(SULPHUR_DIOXIDE) || acidItem() == null) return 0;
                int n = Math.min(resource.getAmount(), (MAX_ACID - acid) * GAS_PER_ACID - gas);
                if (n <= 0 || action.simulate()) return Math.max(0, n);
                gas += n;
                acid += gas / GAS_PER_ACID;
                gas %= GAS_PER_ACID;
                kept();
                return n;
            }

            @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }

            @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
        };
    }

    /** How far the next acid is, 0 to 1. */
    public double nextShare() { return Math.min(1, sulphur / SULPHUR_PER_ACID); }

    /** The acid as a stack, for spilling. */
    ItemStack takeAll() {
        Item item = acidItem();
        ItemStack out = item == null || acid <= 0 ? ItemStack.EMPTY : new ItemStack(item, acid);
        acid = 0;
        kept();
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
                    kept();
                }
                return new ItemStack(item, n);
            }

            @Override public int getSlotLimit(int slot) { return MAX_ACID; }

            @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
        };
    }

    @Override
    public Set<String> spilledKeys() { return Set.of("acid", "sulphur", "gas"); }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (acid > 0) tag.putInt("acid", acid);
        if (sulphur > 0) tag.putDouble("sulphur", sulphur);
        if (gas > 0) tag.putInt("gas", gas);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        acid = tag.getInt("acid");
        sulphur = tag.getDouble("sulphur");
        gas = tag.getInt("gas");
        if (tag.contains("parts")) parts.read(tag);   // a client's copy
        else parts.set(this, TUBE, acid / (float) MAX_ACID);
    }
}
