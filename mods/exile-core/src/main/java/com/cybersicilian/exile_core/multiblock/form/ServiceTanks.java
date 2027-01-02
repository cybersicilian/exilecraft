package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

/** Supported pressure shells. The caller must still validate a loaded, live, sided fluid handler.
 * The shell is never a source of inventory, power, higher pump rate or additional owner rights. */
final class ServiceTanks {
    private ServiceTanks() {}
    static boolean accepts(BlockState state) {
        return switch (BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString()) {
            case "create:fluid_tank","exile_core:reinforced_fluid_tank","exile_core:laminated_fluid_tank" -> true;
            default -> false;
        };
    }
}
