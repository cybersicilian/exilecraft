package com.cybersicilian.exile_core.multiblock.factory;

import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A port's capabilities: thin views onto the handler beside its twin, looked up afresh on every call (so a cached
 * capability on a pipe stays right when the far side changes), with putting and taking each allowed or not by the
 * port's role. With nothing beside the twin they hold nothing and take nothing.
 */
final class FactoryPortProxies {
    private FactoryPortProxies() {}

    record Items(Supplier<IItemHandler> far, boolean puts, boolean takes, Runnable pulse) implements IItemHandler {
        @Override
        public int getSlots() {
            IItemHandler h = far.get();
            return h == null ? 0 : h.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            IItemHandler h = far.get();
            return h == null || slot >= h.getSlots() ? ItemStack.EMPTY : h.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            IItemHandler h = far.get();
            if (!puts || h == null || slot >= h.getSlots()) return stack;
            int before = stack.getCount();
            ItemStack left = h.insertItem(slot, stack, simulate);
            if (!simulate && left.getCount() < before) pulse.run();
            return left;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            IItemHandler h = far.get();
            if (!takes || h == null || slot >= h.getSlots()) return ItemStack.EMPTY;
            ItemStack out = h.extractItem(slot, amount, simulate);
            if (!simulate && !out.isEmpty()) pulse.run();
            return out;
        }

        @Override
        public int getSlotLimit(int slot) {
            IItemHandler h = far.get();
            return h == null || slot >= h.getSlots() ? 0 : h.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            IItemHandler h = far.get();
            return puts && h != null && slot < h.getSlots() && h.isItemValid(slot, stack);
        }
    }

    record Fluids(Supplier<IFluidHandler> far, boolean puts, boolean takes, Runnable pulse) implements IFluidHandler {
        @Override
        public int getTanks() {
            IFluidHandler h = far.get();
            return h == null ? 0 : h.getTanks();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            IFluidHandler h = far.get();
            return h == null || tank >= h.getTanks() ? FluidStack.EMPTY : h.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            IFluidHandler h = far.get();
            return h == null || tank >= h.getTanks() ? 0 : h.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            IFluidHandler h = far.get();
            return puts && h != null && tank < h.getTanks() && h.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            IFluidHandler h = far.get();
            int moved = !puts || h == null ? 0 : h.fill(resource, action);
            if (action.execute() && moved > 0) pulse.run();
            return moved;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            IFluidHandler h = far.get();
            FluidStack out = !takes || h == null ? FluidStack.EMPTY : h.drain(resource, action);
            if (action.execute() && !out.isEmpty()) pulse.run();
            return out;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            IFluidHandler h = far.get();
            FluidStack out = !takes || h == null ? FluidStack.EMPTY : h.drain(maxDrain, action);
            if (action.execute() && !out.isEmpty()) pulse.run();
            return out;
        }
    }

    /** Power goes either way through a power port. */
    record Energy(Supplier<IEnergyStorage> far, Runnable pulse) implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            IEnergyStorage h = far.get();
            int moved = h == null ? 0 : h.receiveEnergy(maxReceive, simulate);
            if (!simulate && moved > 0) pulse.run();
            return moved;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            IEnergyStorage h = far.get();
            int moved = h == null ? 0 : h.extractEnergy(maxExtract, simulate);
            if (!simulate && moved > 0) pulse.run();
            return moved;
        }

        @Override
        public int getEnergyStored() {
            IEnergyStorage h = far.get();
            return h == null ? 0 : h.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            IEnergyStorage h = far.get();
            return h == null ? 0 : h.getMaxEnergyStored();
        }

        @Override
        public boolean canExtract() {
            IEnergyStorage h = far.get();
            return h != null && h.canExtract();
        }

        @Override
        public boolean canReceive() {
            IEnergyStorage h = far.get();
            return h != null && h.canReceive();
        }
    }
}
