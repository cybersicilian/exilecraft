package com.cybersicilian.exile_core.measure;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * How much fluid a container holds, in millibuckets (a bucket is {@link #FULL}): the {@code exile_core:measure}
 * component on a part-full container (Ian, 3 Dec 2026: "buckets should now measure how much fluid is in them").
 * A container without it is whole: full when it is a filled item, empty when it is an empty one, so every bucket made
 * before the measure reads as it did. The component is never 0 or the container's capacity: draining to nothing turns
 * the item back into its kind's empty one, and filling to the brim takes the component off ({@link MeasuredBucket}).
 *
 * <p>A part-full container still is its fluid's item (a water bucket holding 667 mB is a water bucket), so it pours,
 * drinks and fills like one, but it never stands in for a whole one: it places no source ({@code BucketPartMixin}),
 * fills no recipe ingredient ({@code IngredientPartMixin}) and catches no fish ({@link Measures}).
 *
 * <p>Vessels that count in parts of a bucket (the cauldron's thirds) use {@link #parts}, {@link #ofParts} and
 * {@link #rest}: a part is {@code FULL / perBucket}, rounded, and pouring parts out of a container leaves the rest on
 * that grid, so a bucket poured a third at a time reads 1000, 667, 333, 0. The hand-offs are {@link Measures}'.
 */
public final class Measure {
    /** A bucket: 1000 mB. */
    public static final int FULL = FluidType.BUCKET_VOLUME;

    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    /** mB in a part-full container; absent on a whole one. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MB =
            COMPONENTS.registerComponentType("measure",
                    b -> b.persistent(ExtraCodecs.POSITIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    private Measure() {}

    /** A container holding less than its whole: it can't stand in for a full one. */
    public static boolean part(ItemStack stack) {
        return stack != null && !stack.isEmpty() && MB.isBound() && stack.has(MB.get());
    }

    /** What the container holds, read through its fluid handler (any container, measured or not); empty for none. */
    public static FluidStack contents(ItemStack stack) {
        return stack.isEmpty() ? FluidStack.EMPTY : FluidUtil.getFluidContained(stack).orElse(FluidStack.EMPTY);
    }

    /** The container holds this fluid, any amount of it. */
    public static boolean holds(ItemStack stack, Fluid fluid) {
        FluidStack in = contents(stack);
        return !in.isEmpty() && in.getFluid().isSame(fluid);
    }

    /** One of the same container at its brim: what a refusal shows as wanted. */
    public static ItemStack brim(ItemStack stack) {
        ItemStack whole = stack.copyWithCount(1);
        whole.remove(MB.get());
        return whole;
    }

    // --- parts of a bucket --------------------------------------------------------------------------------------

    /** Whole parts in {@code mb}, a bucket split in {@code perBucket}; a rounded part (333 mB of a third) counts. */
    public static int parts(int mb, int perBucket) {
        if (mb <= 0 || perBucket <= 0) return 0;
        return (int) (((long) mb * perBucket + (perBucket + 1) / 2) / FULL);
    }

    /** mB in {@code parts} parts of a bucket split in {@code perBucket}. */
    public static int ofParts(int parts, int perBucket) {
        return perBucket <= 0 ? 0 : (int) Math.round(parts * (double) FULL / perBucket);
    }

    /**
     * What is left of {@code mb} after pouring {@code poured} parts: the rest on the parts' grid (a bucket less a third
     * is 667, less two is 333). Off-grid mB (from a tank) goes with the last part, so the last pour empties it.
     */
    public static int rest(int mb, int perBucket, int poured) {
        return ofParts(Math.max(0, parts(mb, perBucket) - poured), perBucket);
    }
}
