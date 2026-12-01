package io.github.stainlessstasis.manifold.factory_power;

import io.github.stainlessstasis.manifold.adapter.EdgeFlows;
import io.github.stainlessstasis.manifold.adapter.EdgeStore;
import io.github.stainlessstasis.manifold.adapter.Flow;
import io.github.stainlessstasis.manifold.factory_power.network.PowerGrid;
import io.github.stainlessstasis.manifold.rules.PowerUnits;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * The FE edge's store: FE on one side ({@link IEnergyStorage}, for other mods' cables and machines), watts on the other
 * ({@link PowerGrid.Storage}). FE pushed in is what the grid draws when its supply falls short; a grid surplus fills it,
 * for FE neighbours to pull out. 1 FE/t = 2,000 W ({@link PowerUnits}). Held as a fractional FE count so a grid draw of
 * any wattage over any step loses nothing to rounding. FE that other mods really move in or out is reported to
 * {@link EdgeFlows} (#1144: the adapters count a foreign FE line's rate here, without polling it).
 */
public final class GridEnergyBuffer implements IEnergyStorage, PowerGrid.Storage, EdgeStore {
    private final double capacityFe;
    private final double maxFePerTick;
    private double storedFe;
    private EdgeFlows flows = EdgeFlows.NONE;

    public GridEnergyBuffer(double capacityFe, double maxFePerTick) {
        this.capacityFe = capacityFe;
        this.maxFePerTick = maxFePerTick;
    }

    public void setFlows(EdgeFlows flows) {
        this.flows = flows;
    }

    public double capacityFe() {
        return capacityFe;
    }

    public double storedFe() {
        return storedFe;
    }

    public void setStoredFe(double fe) {
        storedFe = Math.max(0, Math.min(capacityFe, fe));
    }

    // --- as an adapted line's store (EdgeStore): FE, exact; the id is always Flow.FE ---

    @Override public double available(ResourceLocation resource) { return storedFe; }
    @Override public double room(ResourceLocation resource) { return capacityFe - storedFe; }
    @Override public void withdraw(ResourceLocation resource, double amount) { setStoredFe(storedFe - amount); }
    @Override public void deposit(ResourceLocation resource, double amount) { setStoredFe(storedFe + amount); }

    // --- FE side ---

    @Override
    public int receiveEnergy(int maxReceive, boolean simulate) {
        int accepted = (int) Math.max(0, Math.min(maxReceive, Math.min(maxFePerTick, Math.floor(capacityFe - storedFe))));
        if (!simulate && accepted > 0) {
            storedFe += accepted;
            flows.crossed(Flow.Kind.ENERGY, Flow.FE, accepted, true);
        }
        return accepted;
    }

    @Override
    public int extractEnergy(int maxExtract, boolean simulate) {
        int extracted = (int) Math.max(0, Math.min(maxExtract, Math.min(maxFePerTick, Math.floor(storedFe))));
        if (!simulate && extracted > 0) {
            storedFe -= extracted;
            flows.crossed(Flow.Kind.ENERGY, Flow.FE, extracted, false);
        }
        return extracted;
    }

    @Override
    public int getEnergyStored() {
        return (int) storedFe;
    }

    @Override
    public int getMaxEnergyStored() {
        return (int) capacityFe;
    }

    @Override
    public boolean canExtract() {
        return true;
    }

    @Override
    public boolean canReceive() {
        return true;
    }

    // --- grid side ---

    @Override
    public double dischargeLimitW(double dtTicks) {
        return dtTicks <= 0 ? 0 : PowerUnits.wattsFromFePerTick(Math.min(maxFePerTick, storedFe / dtTicks));
    }

    @Override
    public double chargeLimitW(double dtTicks) {
        return dtTicks <= 0 ? 0 : PowerUnits.wattsFromFePerTick(Math.min(maxFePerTick, (capacityFe - storedFe) / dtTicks));
    }

    @Override
    public void settle(double watts, double dtTicks) {
        setStoredFe(storedFe - PowerUnits.feOver(watts, dtTicks));
    }
}
