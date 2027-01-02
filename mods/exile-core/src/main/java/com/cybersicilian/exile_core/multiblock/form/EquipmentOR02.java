package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Read-only native observations for an authenticated diagnostic caller.
 * A missing or mismatched block entity returns null. No value here is a safety verdict.
 */
public final class EquipmentOR02 {
    private EquipmentOR02() {}

    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        BlockState state = level.getBlockState(at);
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        String entityClass = switch (id) {
            case "oritech:deep_drill_block" -> "rearth.oritech.block.entity.interaction.DeepDrillEntity";
            case "oritech:refinery_block" -> "rearth.oritech.block.entity.processing.RefineryBlockEntity";
            case "oritech:tainted_refinery_block" -> "rearth.oritech.block.entity.processing.TaintedRefineryBlockEntity";
            case "oritech:reactor_controller" -> "rearth.oritech.block.entity.reactor.ReactorControllerBlockEntity";
            default -> null;
        };
        if (entityClass == null) return null;
        var entity = level.getBlockEntity(at);
        if (entity == null || entity.isRemoved() || !entity.getClass().getName().equals(entityClass)) return null;
        try {
            if (id.equals("oritech:reactor_controller")) {
                boolean active = entity.getClass().getField("active").getBoolean(entity);
                return "Reactor controller initialized: " + (active ? "yes" : "no")
                    + " • Heat and safety unknown; use native controls";
            }
            Boolean assembled = assembled(state);
            if (assembled == null) return null;
            int progress = entity.getClass().getField("progress").getInt(entity);
            String result = "Assembly: " + (assembled ? "formed" : "unformed") + " • Progress: " + progress + " steps";
            if (id.equals("oritech:refinery_block")) {
                try {
                    int modules = (Integer) entity.getClass().getMethod("getModuleCount").invoke(entity);
                    result += " • Native fraction modules: " + modules + "/2";
                } catch (ReflectiveOperationException | SecurityException | ClassCastException e) {
                    result += " • Native fraction modules: unknown";
                }
            }
            if (id.equals("oritech:tainted_refinery_block")) {
                int selected = entity.getClass().getField("selectedOutput").getInt(entity);
                result += " • Output selection: " + (selected + 1);
            }
            return result;
        } catch (ReflectiveOperationException | SecurityException | IllegalArgumentException e) {
            return null;
        }
    }

    private static Boolean assembled(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property.getName().equals("machine_assembled")) {
                Comparable<?> value = state.getValue(property);
                return value instanceof Boolean b ? b : null;
            }
        }
        return null;
    }
}
