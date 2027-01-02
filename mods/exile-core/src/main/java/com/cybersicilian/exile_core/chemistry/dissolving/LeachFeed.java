package com.cybersicilian.exile_core.chemistry.dissolving;

import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.RackGrid;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Paid, one-shot import into the plant's empty persistent acid tank. An unexpected
 * return is quarantined verbatim; it is never returned to an unknown handler. */
final class LeachFeed {
    static final String RECOVERY = "leach_recovery";
    private static final int PUMP_FE = 16;
    private static final Set<FormedMachine> ACTIVE = Collections.newSetFromMap(new IdentityHashMap<>());
    private LeachFeed() {}

    static FormedFluidFaces.Tank recovery(FormedMachine m) {
        return new FormedFluidFaces.Tank(m, RECOVERY, Integer.MAX_VALUE, f -> true, FormedFluidFaces.Way.OUT);
    }
    static boolean active(FormedMachine m) { return ACTIVE.contains(m); }
    static boolean blocked(FormedMachine m) {
        return !FormedFluidFaces.Tank.held(m, RECOVERY).isEmpty();
    }
    private static boolean live(FormedMachine m) {
        return com.cybersicilian.exile_core.multiblock.form.FormedParts
                .loadedMaster(m.level(),m.controllerPos()).orElse(null)==m;
    }

    /** Keep a pipe's cached reference safe across transitions into and out of quarantine. */
    record Valve(FormedMachine host) implements IFluidHandler {
        private FormedFluidFaces.Tank now() {
            return blocked(host) ? recovery(host) : DissolvingPlant.tank(host);
        }
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int slot) { return now().getFluidInTank(slot); }
        @Override public int getTankCapacity(int slot) { return now().getTankCapacity(slot); }
        @Override public boolean isFluidValid(int slot,FluidStack stack) { return !blocked(host) && now().isFluidValid(slot,stack); }
        @Override public int fill(FluidStack resource,FluidAction action) {
            return ACTIVE.contains(host) ? 0 : now().fill(resource,action);
        }
        @Override public FluidStack drain(FluidStack resource,FluidAction action) { return active(host) ? FluidStack.EMPTY : now().drain(resource,action); }
        @Override public FluidStack drain(int amount,FluidAction action) { return active(host) ? FluidStack.EMPTY : now().drain(amount,action); }
    }
    static boolean pull(FormedMachine m) {
        return pull(m,DissolvingPlant.stock(m).kind());
    }
    private static boolean present(FormedMachine m,net.minecraft.world.item.ItemStack ore) {
        var stock=DissolvingPlant.stock(m);
        for (int i=0;i<stock.kinds();i++)
            if (stock.count(i)>0 && net.minecraft.world.item.ItemStack.isSameItemSameComponents(stock.kind(i),ore))
                return true;
        return false;
    }
    static boolean pull(FormedMachine m,net.minecraft.world.item.ItemStack ore) {
        if (!(m.level() instanceof ServerLevel level) || !MachineSettings.running(m) || !MachineSettings.feeds(m)
                || blocked(m) || DissolvingPlant.acid(m) != 0 || !ACTIVE.add(m)) return false;
        try {
            var stock = DissolvingPlant.stock(m);
            var dust = DissolvingPlant.product(ore);
            int acid = DissolvingPlant.acidPerOre();
            int processFe = DissolvingPlant.fePerOre();
            if (dust.isEmpty() || !present(m,ore) || !stock.fits(java.util.List.of(dust))
                    || (long) FormedEnergyFaces.Charge.stored(m, DissolvingPlant.CHARGE) < (long) processFe + PUMP_FE)
                return false;
            if (acid > DissolvingPlant.TANK_MB) return false;
            for (var inlet : RackGrid.leachInlets(m)) {
                if (inlet.limit() < acid || !level.hasChunkAt(inlet.tank())) continue;
                var tank = level.getBlockEntity(inlet.tank());
                var source = level.getCapability(Capabilities.FluidHandler.BLOCK, inlet.tank(), inlet.side());
                if (tank == null || source == null) continue;
                FluidStack offered = source.drain(acid, IFluidHandler.FluidAction.SIMULATE);
                if (offered.isEmpty() || offered.getAmount() != acid
                        || !offered.getFluid().defaultFluidState().is(DissolvingPlant.ACID)) continue;
                if (tank.isRemoved() || !level.hasChunkAt(inlet.tank()) || level.getBlockEntity(inlet.tank())!=tank) return false;
                // After any real drain attempt the metering motor has done work. No second tank is tried.
                // A capability callback may have changed the world or local state.
                if (!live(m) || !RackGrid.leachInlets(m).contains(inlet) || !MachineSettings.running(m) || !MachineSettings.feeds(m)
                        || blocked(m) || DissolvingPlant.acid(m) != 0
                        || DissolvingPlant.acidPerOre() != acid || DissolvingPlant.fePerOre() != processFe
                        || !present(m,ore)
                        || !net.minecraft.world.item.ItemStack.isSameItemSameComponents(
                                DissolvingPlant.product(ore), dust)
                        || !DissolvingPlant.stock(m).fits(java.util.List.of(dust))
                        || (long) FormedEnergyFaces.Charge.stored(m, DissolvingPlant.CHARGE) < (long) processFe + PUMP_FE
                        || !FormedEnergyFaces.Charge.spend(m, DissolvingPlant.CHARGE, PUMP_FE)) return false;
                FluidStack got = source.drain(offered.copy(), IFluidHandler.FluidAction.EXECUTE);
                if (got.isEmpty()) return false;
                if (!live(m) || blocked(m)) {
                    com.cybersicilian.exile_core.multiblock.form.ServiceReserve.returnToTank(m,got);
                    return false;
                }
                boolean exact = got.getAmount() == offered.getAmount() && FluidStack.isSameFluidSameComponents(got, offered);
                if (exact && DissolvingPlant.acid(m) == 0 && !blocked(m)
                        && RackGrid.leachInlets(m).contains(inlet) && MachineSettings.running(m) && MachineSettings.feeds(m)) {
                    return FormedFluidFaces.Tank.put(m, DissolvingPlant.ACID_KEY, DissolvingPlant.TANK_MB, got) == got.getAmount();
                }
                // This slot was empty before the call. Store the complete returned stack,
                // including components and an oversized amount, without a second callback.
                m.data().put(RECOVERY, got.save(m.level().registryAccess()));
                m.changed();
                return false;
            }
            return false;
        } finally {
            ACTIVE.remove(m);
        }
    }
}
