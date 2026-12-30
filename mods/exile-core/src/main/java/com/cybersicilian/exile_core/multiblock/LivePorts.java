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

    /** Gates are sampled inside the live binding, even for cached views and simulated operations. */
    public record Items(Access<IItemHandler> face, BooleanSupplier feed, BooleanSupplier eject) implements IItemHandler {
        public Items(Access<IItemHandler> face) { this(face, () -> true, () -> true); }

        public int getSlots() { return face.use(0, IItemHandler::getSlots); }
        private <R> R slot(int i, R fallback, Function<IItemHandler,R> action) {
            return face.use(fallback, h -> i >= 0 && i < h.getSlots() ? action.apply(h) : fallback);
        }
        public ItemStack getStackInSlot(int i) { return slot(i, ItemStack.EMPTY, h -> h.getStackInSlot(i)); }
        public int getSlotLimit(int i) { return slot(i, 0, h -> h.getSlotLimit(i)); }
        public boolean isItemValid(int i, ItemStack s) { return slot(i, false, h -> feed.getAsBoolean() && h.isItemValid(i, s)); }
        public ItemStack insertItem(int i, ItemStack s, boolean sim) { return s.isEmpty() ? s : slot(i, s, h -> feed.getAsBoolean() ? h.insertItem(i, s, sim) : s); }
        public ItemStack extractItem(int i, int n, boolean sim) { return n <= 0 ? ItemStack.EMPTY : slot(i, ItemStack.EMPTY, h -> eject.getAsBoolean() ? h.extractItem(i, n, sim) : ItemStack.EMPTY); }
    }

    public record Fluids(Access<IFluidHandler> face) implements IFluidHandler {
        public int getTanks() { return face.use(0, IFluidHandler::getTanks); }
        private <R> R tank(int i, R fallback, Function<IFluidHandler,R> action) {
            return face.use(fallback, h -> i >= 0 && i < h.getTanks() ? action.apply(h) : fallback);
        }
        public FluidStack getFluidInTank(int i) { return tank(i, FluidStack.EMPTY, h -> h.getFluidInTank(i)); }
        public int getTankCapacity(int i) { return tank(i, 0, h -> h.getTankCapacity(i)); }
        public boolean isFluidValid(int i, FluidStack f) { return tank(i, false, h -> h.isFluidValid(i, f)); }
        public int fill(FluidStack f, FluidAction a) { return f.isEmpty() ? 0 : face.use(0, h -> h.fill(f, a)); }
        public FluidStack drain(FluidStack f, FluidAction a) { return f.isEmpty() ? FluidStack.EMPTY : face.use(FluidStack.EMPTY, h -> h.drain(f, a)); }
        public FluidStack drain(int n, FluidAction a) { return n <= 0 ? FluidStack.EMPTY : face.use(FluidStack.EMPTY, h -> h.drain(n, a)); }
    }

    public record Energy(Access<IEnergyStorage> face) implements IEnergyStorage {
        public int getEnergyStored() { return face.use(0, IEnergyStorage::getEnergyStored); }
        public int getMaxEnergyStored() { return face.use(0, IEnergyStorage::getMaxEnergyStored); }
        public boolean canReceive() { return face.use(false, IEnergyStorage::canReceive); }
        public boolean canExtract() { return face.use(false, IEnergyStorage::canExtract); }
        public int receiveEnergy(int n, boolean sim) { return n <= 0 ? 0 : face.use(0, h -> h.receiveEnergy(n, sim)); }
        public int extractEnergy(int n, boolean sim) { return n <= 0 ? 0 : face.use(0, h -> h.extractEnergy(n, sim)); }
    }
}
