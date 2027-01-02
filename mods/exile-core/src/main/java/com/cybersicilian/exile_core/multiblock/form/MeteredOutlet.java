package com.cybersicilian.exile_core.multiblock.form;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Quote whole doses against an actual handler. A short execution, even after
 * a successful simulation, cannot spend a second charge or lose the balance.
 * The retained receiver owns this one outstanding delivery, including while the
 * surrounding mechanism is disassembled. Pipe access remains the native tank. */
public final class MeteredOutlet {
    private MeteredOutlet() {}

    private static int fit(int limit, int per, int credited, int room) {
        if (limit <= 0 || room <= 0 || per <= 0 || credited < 0 || credited >= per) return 0;
        long units = Math.min(limit, ((long) room + credited) / per);
        return units <= 0 ? 0 : (int) (units * per - credited);
    }

    /** Handles both partially fillable tanks and receivers which reject an
     * oversized request outright. Probe copies, then execute only one offer. */
    public static int quote(IFluidHandler tank, FluidStack fluid, int jobs, int per, int credited) {
        if (tank == null || fluid.isEmpty()) return 0;
        int high = fit(jobs, per, credited, Integer.MAX_VALUE);
        if (high == 0) return 0;
        int room = Math.clamp(tank.fill(fluid.copyWithAmount(high), IFluidHandler.FluidAction.SIMULATE), 0, high);
        if (room == high) return high;
        int lo = 0;
        int hi = (int) (((long) high + credited) / per) - 1;
        if (room > 0) hi = Math.min(hi, (int) (((long) room + credited) / per));
        while (lo < hi) {
            int mid = lo + (int) (((long) hi - lo + 1) / 2);
            int ask = (int) ((long) mid * per - credited);
            int result = tank.fill(fluid.copyWithAmount(ask), IFluidHandler.FluidAction.SIMULATE);
            if (result >= ask) lo = mid;
            else hi = mid - 1;
        }
        return lo == 0 ? 0 : (int) ((long) lo * per - credited);
    }

    /** The same kept tank can return to use after the frame has been taken down. */
    public record Receiver(BlockEntity cell, IFluidHandler tank, String key) {
        public boolean pending() { return cell.getPersistentData().contains(key); }

        public FluidStack held() {
            return !pending() || cell.getLevel() == null ? FluidStack.EMPTY
                    : FluidStack.parseOptional(cell.getLevel().registryAccess(), cell.getPersistentData().getCompound(key));
        }

        /** Call only after the input is irrevocably paid or the cut is guaranteed.
         * If nothing at all was accepted, a bore can cancel and release its charge. */
        public int offer(FluidStack product, boolean cancelOnZero) {
            if (pending() || product.isEmpty()) throw new IllegalStateException("Unsettled output or empty offer");
            return settle(product, cancelOnZero, product.getAmount());
        }

        public FluidStack retry() {
            var rest = held();
            if (rest.isEmpty()) return FluidStack.EMPTY;
            int offered = quote(tank, rest, rest.getAmount(), 1, 0);
            if (offered <= 0) return FluidStack.EMPTY;
            int issued = settle(rest, false, offered);
            return issued <= 0 ? FluidStack.EMPTY : rest.copyWithAmount(issued);
        }

        private int settle(FluidStack goods, boolean cancelOnZero, int attempt) {
            int n = Math.clamp(tank.fill(goods.copyWithAmount(attempt), IFluidHandler.FluidAction.EXECUTE), 0, attempt);
            if (n == 0 && cancelOnZero) return 0;
            if (n == goods.getAmount()) {
                if (pending()) {
                    cell.getPersistentData().remove(key);
                    cell.setChanged();
                }
            } else if (n != 0 || !pending()) {
                var left = goods.copyWithAmount(goods.getAmount() - n);
                cell.getPersistentData().put(key, left.save(cell.getLevel().registryAccess()));
                cell.setChanged();
            }
            return n;
        }

        public void sample(CompoundTag state) {
            state.putBoolean("reserved", pending());
            var held = held();
            state.putInt("reserved_mb", held.getAmount());
            if (!held.isEmpty()) state.putString("reserved_fluid", BuiltInRegistries.FLUID.getKey(held.getFluid()).toString());
            else state.remove("reserved_fluid");
        }
    }

    /** Pair the capability with its own block. Never force an adjacent chunk. */
    public static @Nullable Receiver at(FormedMachine m, @Nullable BlockPos at, @Nullable IFluidHandler tank) {
        if (at == null || tank == null || !(m.level() instanceof ServerLevel level) || !level.isLoaded(at)) return null;
        var cell = level.getBlockEntity(at);
        return cell == null || cell.isRemoved() ? null :
                new Receiver(cell, tank, "exile_core:metered/" + m.definition());
    }
}
