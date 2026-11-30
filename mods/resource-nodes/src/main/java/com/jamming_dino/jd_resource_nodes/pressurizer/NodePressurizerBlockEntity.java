package com.jamming_dino.jd_resource_nodes.pressurizer;

import com.jamming_dino.jd_resource_nodes.ResourceNodes;
import com.jamming_dino.jd_resource_nodes.ResourceNodesConfig;
import com.jamming_dino.jd_resource_nodes.api.NodeStrainAccess;
import com.jamming_dino.jd_resource_nodes.strain.NodeStrain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Holds a small FE buffer and, each tick, spends up to its rated draw on every adjacent node that carries strain.
 * Relief is in proportion to the FE it actually had (NodeStrain.reliefFromPower), delivered through NodeStrainAccess. Friendsgiving fork (FORK.md, change 3).
 */
public class NodePressurizerBlockEntity extends BlockEntity {
    /** Ticks of rated draw the buffer holds, and how many ticks' worth it takes in at once. */
    private static final int BUFFER_TICKS = 40;
    private static final int INTAKE_TICKS = 4;

    private final Buffer energy;

    public NodePressurizerBlockEntity(BlockPos pos, BlockState state) {
        super(ResourceNodes.NODE_PRESSURIZER_BE.get(), pos, state);
        int rated = ResourceNodesConfig.strain().rules().ratedDrawFe();
        this.energy = new Buffer(rated * BUFFER_TICKS, rated * INTAKE_TICKS);
    }

    /** The FE capability: takes power in on any face, never gives it back. */
    public IEnergyStorage energy() {
        return energy;
    }

    /** Turns FE into relief for each adjacent node through the open API, the same call any other road makes. */
    public static void tick(Level level, BlockPos pos, NodePressurizerBlockEntity be) {
        NodeStrain rule = NodeStrainAccess.rule();
        int base = ResourceNodesConfig.getRegenerateTicks();
        boolean spent = false;
        for (Direction direction : Direction.values()) {
            BlockPos at = pos.relative(direction);
            int want = rule.drawFor(NodeStrainAccess.strain(level, at).orElse(0));
            if (want <= 0) continue;
            int got = be.energy.drain(want);
            if (got <= 0) break;
            NodeStrainAccess.relieve(level, at, rule.reliefFromPower(got, base));
            spent = true;
        }
        if (spent) be.setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Energy", energy.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Energy")) {
            energy.deserializeNBT(registries, tag.get("Energy"));
        }
    }

    /** An input-only buffer the pressurizer drains itself. */
    private final class Buffer extends EnergyStorage {
        Buffer(int capacity, int maxReceive) {
            super(capacity, maxReceive, 0);
        }

        int drain(int amount) {
            int taken = Math.min(energy, Math.max(0, amount));
            energy -= taken;
            return taken;
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int received = super.receiveEnergy(toReceive, simulate);
            if (received > 0 && !simulate) setChanged();
            return received;
        }
    }
}
