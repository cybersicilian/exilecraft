package com.cybersicilian.exile_core.measure;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * A bucket's fluid handler that measures (the pack's in place of NeoForge's whole-bucket wrapper): it holds any
 * amount up to its kind's capacity, gives any part of it, and takes any amount of a fluid its kind carries. The item
 * swaps as it fills and empties (an empty bucket given 250 mB of water is a water bucket holding 250 mB), and the
 * {@link Measure#MB} component says how much a part-full one holds. So every machine, tank and vessel that moves
 * fluid through the item capability (Create's tanks and spouts, the keg, a basin) pours and fills by measure.
 */
public final class MeasuredBucket implements IFluidHandlerItem {
    private final BucketKinds.Kind kind;
    private ItemStack container;

    public MeasuredBucket(ItemStack container, BucketKinds.Kind kind) {
        this.container = container;
        this.kind = kind;
    }

    @Override
    public ItemStack getContainer() { return container; }

    /** What it holds: its slot's fluid, at its measure or (with none) its capacity. */
    public FluidStack fluid() {
        BucketKinds.Slot slot = BucketKinds.slot(container.getItem());
        if (slot == null || slot.fluid() == Fluids.EMPTY) return FluidStack.EMPTY;
        int part = Measure.partMb(container);
        int mb = part < 0 ? kind.capacity() : Math.min(kind.capacity(), part);
        return new FluidStack(slot.fluid(), mb);
    }

    @Override
    public int getTanks() { return 1; }

    @Override
    public FluidStack getFluidInTank(int tank) { return fluid(); }

    @Override
    public int getTankCapacity(int tank) { return kind.capacity(); }

    /** A plain fluid (no components of its own) that this kind has an item for. */
    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return !stack.isEmpty() && stack.isComponentsPatchEmpty() && kind.filledWith(stack.getFluid()) != null;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (container.getCount() != 1 || !isFluidValid(0, resource)) return 0;
        FluidStack in = fluid();
        if (!in.isEmpty() && !in.getFluid().isSame(resource.getFluid())) return 0;
        int add = Math.min(resource.getAmount(), kind.capacity() - in.getAmount());
        if (add <= 0) return 0;
        // a part fill only into an item this handler reads; another handler would read it as full
        if (in.getAmount() + add < kind.capacity() && !BucketKinds.measures(kind.filledWith(resource.getFluid()))) return 0;
        if (action.execute()) set(resource.getFluid(), in.getAmount() + add);
        return add;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        FluidStack in = fluid();
        if (resource.isEmpty() || in.isEmpty() || !FluidStack.isSameFluidSameComponents(in, resource)) return FluidStack.EMPTY;
        return drain(resource.getAmount(), action);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        if (container.getCount() != 1 || maxDrain <= 0) return FluidStack.EMPTY;
        FluidStack in = fluid();
        if (in.isEmpty()) return FluidStack.EMPTY;
        int take = Math.min(maxDrain, in.getAmount());
        if (action.execute()) set(in.getFluid(), in.getAmount() - take);
        return new FluidStack(in.getFluid(), take);
    }

    /** Becomes the kind's item for {@code mb} of {@code fluid}: the empty one at 0, measured below the brim. */
    private void set(Fluid fluid, int mb) {
        Item item = mb <= 0 ? kind.empty() : kind.filledWith(fluid);
        if (item == null) return;
        container = container.transmuteCopy(item, 1);
        if (mb <= 0 || mb >= kind.capacity()) container.remove(Measure.MB.get());
        else container.set(Measure.MB.get(), mb);
        Measure.syncEighths(container, mb, kind.capacity());
    }
}
