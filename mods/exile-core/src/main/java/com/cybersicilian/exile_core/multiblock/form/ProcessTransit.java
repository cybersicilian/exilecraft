package com.cybersicilian.exile_core.multiblock.form;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** Account for an extraction against the previous receipts first. Samples
 * never mutate a store, issue a second extraction or load another chunk. */
final class ProcessTransit {
    private ProcessTransit() {}

    static void shipped(CompoundTag job, HolderLookup.Provider registry, ItemStack paid,
                        IItemHandler store, int moved) {
        var out=ProcessWork.Job.goods(job,"output",registry);
        for (int i=0;i<out.size();i++) {
            var receipt=out.get(i);
            if (!receipt.matches(paid)) continue;
            // The current table itself is authoritative for direct collection,
            // stacked older batches and hand retrieval as well as hatch pulls.
            int remaining=-1;
            if (store!=null) {
                int slots=store.getSlots();
                if (slots>0 && slots<=64) {
                    remaining=0;
                    for (int j=0;j<slots && remaining<receipt.units();j++) {
                        var stack=store.getStackInSlot(j);
                        if (receipt.matches(stack))
                            remaining=Math.clamp((long)remaining+stack.getCount(),0,receipt.units());
                    }
                }
            }
            settle(job,"shipped",out.size(),i,receipt.units(),moved,remaining);
            return;
        }
    }

    static void drained(CompoundTag job,HolderLookup.Provider registry, FluidStack paid,
                        IFluidHandler tank, int moved) {
        var products=ProcessWork.Job.fluids(job,"fluid_out",registry);
        for (int i=0;i<products.size();i++) {
            var product=products.get(i);
            if (!FluidStack.isSameFluidSameComponents(product,paid)) continue;
            int remaining=-1;
            if (tank!=null) {
                int tanks=tank.getTanks();
                if (tanks>0 && tanks<=32) {
                    remaining=0;
                    for (int j=0;j<tanks && remaining<product.getAmount();j++) {
                        var fluid=tank.getFluidInTank(j);
                        if (FluidStack.isSameFluidSameComponents(product,fluid))
                            remaining=Math.clamp((long)remaining+fluid.getAmount(),0,product.getAmount());
                    }
                }
            }
            settle(job,"drained",products.size(),i,product.getAmount(),moved,remaining);
            return;
        }
    }

    private static void settle(CompoundTag job,String field,int size,int index,int made,int moved,int remaining) {
        int[] counts=job.getIntArray(field);
        if (counts.length!=size) counts=new int[size];
        int prior=Math.clamp(counts[index],0,made);
        // Opaque stores can only prove the accepted dispatch. For a real
        // bin, the newest portion is the last to leave. Never revive it.
        counts[index]=remaining<0 ? Math.clamp((long)prior+moved,0,made)
                : Math.clamp(made-remaining,prior,made);
        if (counts[index]!=prior) job.putIntArray(field,counts);
    }

    static List<FluidStack> remaining(CompoundTag job,List<FluidStack> products) {
        if (!job.contains("drained")) return products;
        var removed=job.getIntArray("drained");
        var rest=new ArrayList<FluidStack>();
        for (int i=0;i<products.size();i++) {
            var product=products.get(i);
            int n=product.getAmount();
            if (i<removed.length) n-=Math.clamp(removed[i],0,n);
            if (n>0) rest.add(product.copyWithAmount(n));
        }
        return List.copyOf(rest);
    }
}
