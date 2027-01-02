package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Read-only Oritech diagnostics. The caller owns authentication and polling. */
public final class EquipmentOR10 {
    private EquipmentOR10() {}

    /** Reads only a loaded controller. The side argument is reserved for the caller. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        BlockState state = level.getBlockState(at);
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        String expected = switch (id) {
            case "oritech:refinery_module_block" -> "rearth.oritech.block.entity.processing.RefineryModuleBlockEntity";
            case "oritech:shrinker_block" -> "rearth.oritech.block.entity.interaction.ShrinkerBlockEntity";
            case "oritech:simple_augment_station" -> "rearth.oritech.block.entity.augmenter.AugmentResearchStationBlockEntity";
            case "oritech:steam_engine_block" -> "rearth.oritech.block.entity.generators.SteamEngineEntity";
            default -> null;
        };
        if (expected == null) return null;
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null || !entity.getClass().getName().equals(expected)) return null;
        String assembled = property(state, "machine_assembled");
        String facing = property(state, "facing");
        if (assembled == null || facing == null) return null;
        String label = switch (id) {
            case "oritech:refinery_module_block" -> "Refinery module";
            case "oritech:shrinker_block" -> "Addon splicer";
            case "oritech:simple_augment_station" -> "Basic augment station";
            case "oritech:steam_engine_block" -> "Steam engine";
            default -> throw new IllegalStateException();
        };
        String result = label + ": " + (assembled.equals("true") ? "assembled" : "unassembled") + "; facing: " + facing;
        if (!id.equals("oritech:steam_engine_block") || !assembled.equals("true")) return result;
        try {
            Object working = entity.getClass().getMethod("isActivelyWorking").invoke(entity);
            return working instanceof Boolean active ? result + "; activity: " + (active ? "recently working" : "idle") : result;
        } catch (ReflectiveOperationException | SecurityException | LinkageError e) {
            return result;
        }
    }

    private static String property(BlockState state, String name) {
        for (Property<?> property : state.getProperties()) {
            if (property.getName().equals(name)) return state.getValue(property).toString();
        }
        return null;
    }
}
