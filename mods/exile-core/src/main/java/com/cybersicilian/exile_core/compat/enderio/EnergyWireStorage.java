package com.cybersicilian.exile_core.compat.enderio;

import com.enderio.enderio.api.conduits.connection.ConduitBlockConnection;
import com.enderio.enderio.api.conduits.network.node.ConduitNode;
import com.enderio.enderio.content.conduits.type.energy.EnergyConduit;
import com.enderio.enderio.content.conduits.type.energy.EnergyConduitConnectionConfig;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * What a block sees when it pushes FE into a wire: the energy goes straight on to the wire network's inserts, capped
 * by the slowest wire on each path. Follows Ender IO's {@code EnergyConduitStorage} (Unlicense), which reads its rate
 * from Ender IO's own energy type; this one reads the node's own wire, so it works for every colour.
 */
record EnergyWireStorage(Direction side, ConduitNode node) implements IEnergyStorage {

    @Override
    public int receiveEnergy(int amount, boolean simulate) {
        if (!node.isLoaded() || amount <= 0) return 0;
        if (!node.getConnectionConfig(side, EnergyConduitConnectionConfig.TYPE).canExtract(node::hasRedstoneSignal)) {
            return 0;
        }
        int toSend = Math.min(amount, rate());
        int accepted = 0;
        for (var insert : node.getNetwork().insertConnectionsFrom(new ConduitBlockConnection(node, side))) {
            if (!insert.end().node().isLoaded()) continue;
            if (insert.end().node() == node && insert.end().connectionSide() == side) continue; // no self-feed
            IEnergyStorage target = insert.end().getSidedCapability(Capabilities.EnergyStorage.BLOCK);
            if (target == null || !target.canReceive()) continue;
            int sent = target.receiveEnergy(Math.min(toSend, insert.property(EnergyConduit.PATH_MAX_TRANSFER_RATE)), simulate);
            accepted += sent;
            toSend -= sent;
            if (toSend <= 0) break;
        }
        return accepted;
    }

    private int rate() {
        return node.conduit().value() instanceof EnergyWire wire ? wire.transferRatePerTick() : 0;
    }

    @Override
    public int extractEnergy(int amount, boolean simulate) {
        return 0;
    }

    @Override
    public int getEnergyStored() {
        return 0;
    }

    @Override
    public int getMaxEnergyStored() {
        return 0;
    }

    @Override
    public boolean canExtract() {
        return false;
    }

    @Override
    public boolean canReceive() {
        return true;
    }
}
