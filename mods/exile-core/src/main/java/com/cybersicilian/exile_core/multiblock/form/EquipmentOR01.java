package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Read-only optional Oritech diagnostics. The caller owns authorization and polling. */
public final class EquipmentOR01 {
    private EquipmentOR01() {}

    /** Reads only the loaded controller itself. Side is reserved for the caller's contract. */
    public static String read(ServerLevel level, BlockPos at, Direction side) {
        if (level == null || at == null || !level.hasChunkAt(at)) return null;
        BlockState state = level.getBlockState(at);
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        String expected = switch (id) {
            case "oritech:accelerator_controller" -> "rearth.oritech.block.entity.accelerator.AcceleratorControllerBlockEntity";
            case "oritech:assembler_block" -> "rearth.oritech.block.entity.processing.AssemblerBlockEntity";
            case "oritech:centrifuge_block" -> "rearth.oritech.block.entity.processing.CentrifugeBlockEntity";
            case "oritech:cooler_block" -> "rearth.oritech.block.entity.processing.CoolerBlockEntity";
            default -> null;
        };
        if (expected == null) return null;
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null || !entity.getClass().getName().equals(expected)) return null;
        try {
            if (id.equals("oritech:accelerator_controller")) {
                Object inventory = field(entity, "inventory");
                Object contents = field(inventory, "heldStacks");
                if (!(contents instanceof List<?> slots) || slots.size() < 2
                    || !(slots.get(0) instanceof ItemStack input)
                    || !(slots.get(1) instanceof ItemStack output)) return null;
                return "Accelerator input: " + (input.isEmpty() ? "empty" : "occupied")
                    + "; output: " + (output.isEmpty() ? "empty" : "occupied");
            }
            Boolean assembled = assembled(state);
            Object progress = field(entity, "progress");
            Object storage = field(entity, "energyStorage");
            Object amount = field(storage, "amount");
            Object capacity = field(storage, "capacity");
            if (assembled == null || !(progress instanceof Integer ticks)
                || !(amount instanceof Long energy) || !(capacity instanceof Long maximum)) return null;
            String result = (assembled ? "Assembled" : "Unassembled") + "; progress: " + ticks
                + " ticks · energy " + EnergyUnits.joules(energy) + " / " + EnergyUnits.joules(maximum);
            if (id.equals("oritech:centrifuge_block")) {
                Object addon = field(entity, "hasFluidAddon");
                if (!(addon instanceof Boolean fluid)) return null;
                result += "; fluid addon: " + (fluid ? "installed" : "absent");
                // Native animation uses a recent-work window, not a fault state.
                try {
                    Object recent = entity.getClass().getMethod("isActivelyWorking").invoke(entity);
                    if (recent instanceof Boolean worked)
                        result += "; recent work: " + (worked ? "yes" : "no");
                } catch (ReflectiveOperationException | SecurityException | LinkageError ignored) {
                    // Preserve the existing diagnostic if the optional method is unavailable.
                }
            }
            return result;
        } catch (ReflectiveOperationException | SecurityException | LinkageError e) {
            return null;
        }
    }

    private static Object field(Object target, String name) throws ReflectiveOperationException {
        if (target == null) throw new NoSuchFieldException(name);
        Field field = target.getClass().getField(name);
        return field.get(target);
    }

    private static Boolean assembled(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property.getName().equals("machine_assembled")) {
                Comparable<?> value = state.getValue(property);
                return value instanceof Boolean result ? result : null;
            }
        }
        return null;
    }
}
