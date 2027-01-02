package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Read-only diagnostics. Caller authenticates, rate limits, and presents the result. */
public final class EquipmentOR11 {
    private EquipmentOR11() {}

    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        BlockState state = level.getBlockState(at);
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        String expected = switch (id) {
            case "oritech:tech_door" -> "rearth.oritech.block.entity.decorative.TechDoorBlockEntity";
            case "oritech:treefeller_block" -> "rearth.oritech.block.entity.interaction.TreefellerBlockEntity";
            default -> null;
        };
        if (expected == null) return null;
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null || !entity.getClass().getName().equals(expected)) return null;
        String facing = property(state, "facing");
        if (facing == null) return null;
        if (id.equals("oritech:tech_door")) {
            String open = property(state, "open");
            if (!"true".equals(open) && !"false".equals(open)) return null;
            return "Door: " + (open.equals("true") ? "open" : "closed") + "; facing: " + facing;
        }
        try {
            // Native getter returns the existing storage; it does not transfer energy.
            Object storage = entity.getClass().getMethod("getEnergyStorage", Direction.class).invoke(entity, side);
            Object amount = storage.getClass().getField("amount").get(storage);
            Object capacity = storage.getClass().getField("capacity").get(storage);
            if (!(amount instanceof Long) || !(capacity instanceof Long)) return null;
            return "Tree feller energy: " + GaugeScale.energy(amount,capacity) + "; facing: " + facing;
        } catch (ReflectiveOperationException | SecurityException | LinkageError | NullPointerException e) {
            return null;
        }
    }

    private static String property(BlockState state, String name) {
        for (Property<?> property : state.getProperties()) {
            if (property.getName().equals(name)) return state.getValue(property).toString();
        }
        return null;
    }
}
