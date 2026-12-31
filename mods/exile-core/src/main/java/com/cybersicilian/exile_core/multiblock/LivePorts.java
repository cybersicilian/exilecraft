package com.cybersicilian.exile_core.multiblock;

import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** Guard cached NeoForge connections at the moment of use. A closed port never consumes an offer. */
public final class LivePorts {
    private LivePorts() {}

    /** A storage endpoint can be bound to a specific machine, or resolved afresh for each operation. */
    public interface Access<T> {
        <R> R use(R fallback, Function<T, R> action);
    }

    public record Bound<T>(T target, BooleanSupplier open) implements Access<T> {
        @Override public <R> R use(R fallback, Function<T, R> action) {
            return open.getAsBoolean() ? action.apply(target) : fallback;
        }
    }

    /** A limit can narrow a handler's offer. Only amounts actually accepted spend a tick allowance. */
    public interface Limits {
        Limits NONE = new Limits() {};
        default int insertion(IItemHandler h,int slot) { return Integer.MAX_VALUE; }
        default void inserted(IItemHandler h,int slot,int count) {}
        default int extraction() { return Integer.MAX_VALUE; }
        default void extracted(int amount) {}
        default int discharge() { return Integer.MAX_VALUE; }
        default void discharged(int amount) {}
        default int fluid(IFluidHandler h) { return Integer.MAX_VALUE; }
        default void filled(int amount) {}
        default int outflow(IFluidHandler h) { return Integer.MAX_VALUE; }
        default void drained(int amount) {}
        default boolean acceptsPower() { return true; }
        default boolean suppliesPower() { return true; }
        default int power(IEnergyStorage h) { return Integer.MAX_VALUE; }
        default void charged(int amount) {}
    }

    /** Gates are sampled inside the live binding, even for cached views and simulated operations. */
    public record Items(Access<IItemHandler> face, BooleanSupplier feed, BooleanSupplier eject, Limits limits) implements IItemHandler {
        public Items(Access<IItemHandler> face, BooleanSupplier in, BooleanSupplier out) { this(face,in,out,Limits.NONE); }
        public Items(Access<IItemHandler> face) { this(face, () -> true, () -> true); }

        public int getSlots() { return face.use(0, IItemHandler::getSlots); }
        private <R> R slot(int i, R fallback, Function<IItemHandler,R> action) {
            return face.use(fallback, h -> i >= 0 && i < h.getSlots() ? action.apply(h) : fallback);
        }
        public ItemStack getStackInSlot(int i) { return slot(i, ItemStack.EMPTY, h -> h.getStackInSlot(i).copy()); }
        public int getSlotLimit(int i) { return slot(i, 0, h -> h.getSlotLimit(i)); }
        public boolean isItemValid(int i, ItemStack s) { return slot(i, false, h -> feed.getAsBoolean() && h.isItemValid(i, s)); }
        public ItemStack insertItem(int i,ItemStack s,boolean simulate) {
            if (s.isEmpty()) return s;
            return slot(i,s,h -> {
                if (!feed.getAsBoolean()) return s;
                int count=Math.min(s.getCount(),limits.insertion(h,i));
                if (count<=0) return s;
                var left=h.insertItem(i,count==s.getCount()?s:s.copyWithCount(count),simulate);
                int accepted=Math.clamp(count-left.getCount(),0,count);
                if (accepted>0 && !simulate) limits.inserted(h,i,accepted);
                return count==s.getCount()?left:accepted==0?s:s.copyWithCount(s.getCount()-accepted);
            });
        }
        public ItemStack extractItem(int i,int n,boolean simulate) {
            if (n<=0) return ItemStack.EMPTY;
            return slot(i,ItemStack.EMPTY,h -> {
                int allowed=Math.min(n,limits.extraction());
                if (!eject.getAsBoolean() || allowed<=0) return ItemStack.EMPTY;
                var result=h.extractItem(i,allowed,simulate);
                if (!simulate && !result.isEmpty()) limits.extracted(result.getCount());
                return result;
            });
        }
    }

    public record Fluids(Access<IFluidHandler> face, Limits limits) implements IFluidHandler {
        public Fluids(Access<IFluidHandler> face) { this(face,Limits.NONE); }
        public int getTanks() { return face.use(0, IFluidHandler::getTanks); }
        private <R> R tank(int i, R fallback, Function<IFluidHandler,R> action) {
            return face.use(fallback, h -> i >= 0 && i < h.getTanks() ? action.apply(h) : fallback);
        }
        public FluidStack getFluidInTank(int i) { return tank(i, FluidStack.EMPTY, h -> h.getFluidInTank(i).copy()); }
        public int getTankCapacity(int i) { return tank(i, 0, h -> h.getTankCapacity(i)); }
        public boolean isFluidValid(int i, FluidStack f) { return tank(i, false, h -> h.isFluidValid(i, f)); }
        public int fill(FluidStack f,FluidAction a) {
            if (f.isEmpty()) return 0;
            return face.use(0,h -> {
                int n=Math.min(f.getAmount(),limits.fluid(h));
                if (n<=0) return 0;
                int accepted=h.fill(n==f.getAmount()?f:f.copyWithAmount(n),a);
                if (accepted>0 && a.execute()) limits.filled(accepted);
                return accepted;
            });
        }
        public FluidStack drain(FluidStack f, FluidAction a) {
            return f.isEmpty() ? FluidStack.EMPTY : drain(f,f.getAmount(),a);
        }
        public FluidStack drain(int n, FluidAction a) { return drain(FluidStack.EMPTY,n,a); }
        private FluidStack drain(FluidStack requested,int wanted,FluidAction action) {
            if (wanted<=0) return FluidStack.EMPTY;
            return face.use(FluidStack.EMPTY,handler->{
                int allowed=Math.min(wanted,limits.outflow(handler));
                if (allowed<=0) return FluidStack.EMPTY;
                var taken=requested.isEmpty()?handler.drain(allowed,action)
                        :handler.drain(requested.copyWithAmount(allowed),action);
                if (action.execute() && !taken.isEmpty()) limits.drained(taken.getAmount());
                return taken;
            });
        }
    }

    public record Energy(Access<IEnergyStorage> face, Limits limits) implements IEnergyStorage {
        public Energy(Access<IEnergyStorage> face) { this(face,Limits.NONE); }
        public int getEnergyStored() { return face.use(0, IEnergyStorage::getEnergyStored); }
        public int getMaxEnergyStored() { return face.use(0, IEnergyStorage::getMaxEnergyStored); }
        public boolean canReceive() { return limits.acceptsPower() && face.use(false, IEnergyStorage::canReceive); }
        public boolean canExtract() { return limits.suppliesPower() && face.use(false, IEnergyStorage::canExtract); }
        public int receiveEnergy(int n,boolean simulate) {
            if (n<=0 || !limits.acceptsPower()) return 0;
            return face.use(0,h -> {
                int allowed=Math.min(n,limits.power(h));
                if (allowed<=0) return 0;
                int accepted=h.receiveEnergy(allowed,simulate);
                if (accepted>0 && !simulate) limits.charged(accepted);
                return accepted;
            });
        }
        public int extractEnergy(int n, boolean sim) {
            if (n<=0 || !limits.suppliesPower()) return 0;
            return face.use(0,h -> {
                int allowed=Math.min(n,limits.discharge());
                if (allowed<=0) return 0;
                int taken=h.extractEnergy(allowed,sim);
                if (!sim && taken>0) limits.discharged(taken);
                return taken;
            });
        }
    }
}
