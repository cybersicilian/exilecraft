package com.cybersicilian.exile_core.wiring;

import net.neoforged.neoforge.energy.IEnergyStorage;

/** Resolve one destination at a time. Distinct capabilities can share one store or rate limit.
 * As with NeoForge's transfer utilities, handlers must honour an immediate simulated offer
 * when no intervening operation touches their store. No energy is stored in the wire. */
public final class PowerTransfer {
    private PowerTransfer() {}

    public static int pull(IEnergyStorage source, IEnergyStorage target, int limit) {
        if (limit <= 0 || source == target || !source.canExtract() || !target.canReceive()) return 0;
        int offer = Math.min(limit, source.extractEnergy(limit, true));
        if (offer <= 0) return 0;
        int room = Math.min(offer, target.receiveEnergy(offer, true));
        if (room <= 0) return 0;
        int taken = source.extractEnergy(room, false);
        if (taken <= 0) return 0;
        int accepted = target.receiveEnergy(taken, false);
        if (accepted < taken && source.canReceive()) source.receiveEnergy(taken - accepted, false);
        return accepted;
    }
}
