package com.cybersicilian.exile_core.multiblock.service;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** No local storage, automatic transfers or invented faces. A cached adapter must close as soon
 * as the eye turns away, a chunk unloads or the real port goes away. */
public final class ServicePorts {
    private ServicePorts() {}

    public static void register(RegisterCapabilitiesEvent e, Block[] cores) {
        bind(e, cores, Capabilities.ItemHandler.BLOCK, Items::new);
        bind(e, cores, Capabilities.FluidHandler.BLOCK, Fluids::new);
        bind(e, cores, Capabilities.EnergyStorage.BLOCK, Energy::new);
    }

    private static <T> void bind(RegisterCapabilitiesEvent e, Block[] cores, BlockCapability<T,Direction> type,
                                 Function<Face<T>,T> wrap) {
        e.registerBlock(type, (level, pos, state, be, side) -> {
            if (!(level instanceof ServerLevel server) || side == null || !side.getAxis().isHorizontal()) return null;
            var face = new Face<>(server, pos.immutable(), side, type);
            return face.use(false, port -> true) ? wrap.apply(face) : null;
        }, cores);
    }

    private static final ThreadLocal<Boolean> IN_USE = new ThreadLocal<>();
    private record Face<T>(ServerLevel level, BlockPos pos, Direction side, BlockCapability<T,Direction> type) {
        <R> R use(R fallback, Function<T,R> action) {
            if (IN_USE.get() != null) return fallback;
            IN_USE.set(true);
            try {
                var link = ServiceLink.from(level, pos, side);
                if (link == null) return fallback;
                T destination = level.getCapability(type, link.target(), side);
                return destination == null ? fallback : action.apply(destination);
            } finally { IN_USE.remove(); }
        }
    }

    private record Items(Face<IItemHandler> face) implements IItemHandler {
        public int getSlots() { return face.use(0, IItemHandler::getSlots); }
        private <R> R slot(int i, R fallback, Function<IItemHandler,R> action) {
            return face.use(fallback, h -> i >= 0 && i < h.getSlots() ? action.apply(h) : fallback);
        }
        public ItemStack getStackInSlot(int i) { return slot(i, ItemStack.EMPTY, h -> h.getStackInSlot(i)); }
        public int getSlotLimit(int i) { return slot(i, 0, h -> h.getSlotLimit(i)); }
        public boolean isItemValid(int i, ItemStack s) { return slot(i, false, h -> h.isItemValid(i, s)); }
        public ItemStack insertItem(int i, ItemStack s, boolean sim) { return slot(i, s, h -> h.insertItem(i, s, sim)); }
        public ItemStack extractItem(int i, int n, boolean sim) { return slot(i, ItemStack.EMPTY, h -> h.extractItem(i, n, sim)); }
    }

    private record Fluids(Face<IFluidHandler> face) implements IFluidHandler {
        public int getTanks() { return face.use(0, IFluidHandler::getTanks); }
        private <R> R tank(int i, R fallback, Function<IFluidHandler,R> action) {
            return face.use(fallback, h -> i >= 0 && i < h.getTanks() ? action.apply(h) : fallback);
        }
        public FluidStack getFluidInTank(int i) { return tank(i, FluidStack.EMPTY, h -> h.getFluidInTank(i)); }
        public int getTankCapacity(int i) { return tank(i, 0, h -> h.getTankCapacity(i)); }
        public boolean isFluidValid(int i, FluidStack f) { return tank(i, false, h -> h.isFluidValid(i, f)); }
        public int fill(FluidStack f, FluidAction a) { return face.use(0, h -> h.fill(f, a)); }
        public FluidStack drain(FluidStack f, FluidAction a) { return face.use(FluidStack.EMPTY, h -> h.drain(f, a)); }
        public FluidStack drain(int n, FluidAction a) { return face.use(FluidStack.EMPTY, h -> h.drain(n, a)); }
    }

    private record Energy(Face<IEnergyStorage> face) implements IEnergyStorage {
        public int getEnergyStored() { return face.use(0, IEnergyStorage::getEnergyStored); }
        public int getMaxEnergyStored() { return face.use(0, IEnergyStorage::getMaxEnergyStored); }
        public boolean canReceive() { return face.use(false, IEnergyStorage::canReceive); }
        public boolean canExtract() { return face.use(false, IEnergyStorage::canExtract); }
        public int receiveEnergy(int n, boolean sim) { return face.use(0, h -> h.receiveEnergy(n, sim)); }
        public int extractEnergy(int n, boolean sim) { return face.use(0, h -> h.extractEnergy(n, sim)); }
    }
}
