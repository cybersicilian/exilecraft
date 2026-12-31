package com.cybersicilian.exile_core.wiring;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.EnergyStorage;

/**
 * Test-only FE supplies at registered positions. Lodestones exercise wiring without an energy mod.
 * Barrels also have a block entity for the switch supply check. Neither gains FE in production.
 */
final class TestBatteries {
    private static final Map<BlockPos, EnergyStorage> AT = new ConcurrentHashMap<>();

    private TestBatteries() {}

    static void register(RegisterCapabilitiesEvent e) {
        e.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) -> AT.get(pos),
                Blocks.LODESTONE, Blocks.BARREL);
    }

    static void remove(BlockPos pos) {
        AT.remove(pos);
    }

    /** A battery of {@code capacity} FE holding {@code stored}, at absolute {@code pos}; place a lodestone or barrel there. */
    static EnergyStorage put(BlockPos pos, int capacity, int stored) {
        return put(pos, new EnergyStorage(capacity, capacity, capacity, stored));
    }

    /** Any storage at absolute {@code pos} (a slow battery, a machine that only takes); place a lodestone or barrel there. */
    static EnergyStorage put(BlockPos pos, EnergyStorage b) {
        AT.put(pos.immutable(), b);
        return b;
    }
}
