package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;

/** Reads a pinned native working flag on an already-loaded owner. Caller authorizes access. */
public final class MineTorioReadout {
    private MineTorioReadout() {}

    private static final Map<String, String> OWNERS = Map.ofEntries(
        Map.entry("boiler", "machine.BoilerBlockEntity"),
        Map.entry("nuclear_reactor", "heat.ReactorBlockEntity"),
        Map.entry("offshore_pump", "machine.OffshorePumpBlockEntity"),
        Map.entry("pump", "fluid.PumpBlockEntity"),
        Map.entry("steam_engine", "machine.SteamEngineBlockEntity"),
        Map.entry("steam_turbine", "machine.SteamEngineBlockEntity")
    );
    private static final ClassValue<Optional<Method>> WORKING = new ClassValue<>() {
        @Override protected Optional<Method> computeValue(Class<?> type) {
            try {
                Method method = type.getMethod("isWorking");
                return method.getReturnType() == boolean.class ? Optional.of(method) : Optional.empty();
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    };

    public static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)) return null;
        var state = level.getBlockState(pos);
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!"minetorio".equals(id.getNamespace())) return null;
        String expected = OWNERS.get(id.getPath());
        if (expected == null) return null;
        var entity = level.getBlockEntity(pos);
        if (entity == null || entity.isRemoved() || entity.getLevel() != level
                || !pos.equals(entity.getBlockPos()) || state != entity.getBlockState()
                || !entity.getClass().getName().equals("com.projectreddog.minetorio." + expected)) return null;
        var method = WORKING.get(entity.getClass());
        if (method.isEmpty()) return null;
        try {
            Object value = method.get().invoke(entity);
            if (!(value instanceof Boolean working)) return null;
            return working ? "Machine active" : "Machine idle";
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
