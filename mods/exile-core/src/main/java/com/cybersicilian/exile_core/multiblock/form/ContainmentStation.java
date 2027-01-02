package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Read-only view of an initialized Oritech reactor. Absence is never a safe reading. */
final class ContainmentStation {
    private static final String CONTROLLER = "rearth.oritech.block.entity.reactor.ReactorControllerBlockEntity";
    private static final String FUEL = "rearth.oritech.block.entity.reactor.ReactorFuelPortEntity";
    private static final String COOLANT = "rearth.oritech.block.entity.reactor.ReactorAbsorberPortEntity";
    private static final int MAX_SIDE = 32;

    private ContainmentStation() {}

    static boolean valid(ServerLevel level, BlockPos root, Direction outward) {
        return report(level, root, outward) != null;
    }

    record Report(String text,int signal) {}
    static Report report(ServerLevel level, BlockPos root, Direction outward) {
        if (level == null || root == null || outward == null || !outward.getAxis().isHorizontal()
                || !level.hasChunkAt(root)) return null;
        try {
            var state = level.getBlockState(root);
            if (!id(state.getBlock()).equals("oritech:reactor_controller")
                    || !state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                    || state.getValue(BlockStateProperties.HORIZONTAL_FACING) != outward) return null;
            var controller = level.getBlockEntity(root);
            if (!entity(controller, level, root, CONTROLLER) || !bool(controller, "active")) return null;
            var min = (BlockPos) field(controller, "areaMin");
            var max = (BlockPos) field(controller, "areaMax");
            if (!bounds(min, max, root, outward)) return null;
            var stats = field(controller, "componentStats");
            if (!(stats instanceof Map<?, ?> components) || components.isEmpty() || components.size()>MAX_SIDE*MAX_SIDE) return null;
            var positions = new HashMap<Long, Object>();
            for (var entry : components.entrySet()) {
                var key = entry.getKey();
                if (key == null || !key.getClass().getName().equals("org.joml.Vector2i")) return null;
                int x = integer(key, "x"), z = integer(key, "y");
                if (x < 0 || z < 0 || x >= max.getX() - min.getX() - 1
                        || z >= max.getZ() - min.getZ() - 1) continue; // old simulation entries
                if (positions.put(positionKey(x, z), entry.getValue()) != null) return null;
            }
            int hottest = 0;
            int redstonePorts = 0;
            boolean redstoneInput = false;
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    var column = new BlockPos(x, min.getY(), z);
                    if (!level.hasChunkAt(column)) return null;
                    for (int y = min.getY(); y <= max.getY(); y++) {
                        if (x != min.getX() && x != max.getX() && z != min.getZ() && z != max.getZ()
                                && y != min.getY() && y != max.getY()) continue;
                        var pos = new BlockPos(x, y, z);
                        if (id(level.getBlockState(pos).getBlock()).equals("oritech:reactor_redstone_port")) {
                            // A neighbor may be a conductor, which checks its own neighbors.
                            if (!level.hasChunksAt(pos.offset(-2,0,-2),pos.offset(2,0,2))) return null;
                            redstonePorts++;
                            redstoneInput |= level.hasNeighborSignal(pos);
                        }
                    }
                }
            }
            int rods = 0, absorbers = 0, vents = 0, pipes = 0;
            long fuel = 0, fuelCapacity = 0, coolant = 0, coolantCapacity = 0;
            for (int x = min.getX() + 1; x < max.getX(); x++) {
                for (int z = min.getZ() + 1; z < max.getZ(); z++) {
                    var bottom = new BlockPos(x, min.getY() + 1, z);
                    var top = new BlockPos(x, max.getY(), z);
                    if (!level.hasChunkAt(bottom) || !level.hasChunkAt(top)) return null;
                    String part = id(level.getBlockState(bottom).getBlock());
                    boolean rod = part.equals("oritech:reactor_rod") || part.equals("oritech:reactor_double_rod")
                            || part.equals("oritech:reactor_quad_rod");
                    boolean absorber = part.equals("oritech:reactor_condenser");
                    if (part.equals("oritech:reactor_vent")) vents++;
                    if (part.equals("oritech:reactor_heat_pipe")) pipes++;
                    boolean thermal = rod || absorber || part.equals("oritech:reactor_vent")
                            || part.equals("oritech:reactor_heat_pipe");
                    if (thermal) {
                        for (int y = min.getY() + 2; y < max.getY(); y++) {
                            if (!id(level.getBlockState(new BlockPos(x, y, z)).getBlock()).equals(part)) return null;
                        }
                        var value = positions.get(positionKey(x - min.getX() - 1, z - min.getZ() - 1));
                        if (value == null || !value.getClass().getName().equals(CONTROLLER + "$ComponentStatistics")) return null;
                        int heat = (Integer) value.getClass().getMethod("storedHeat").invoke(value);
                        if (heat < 0) return null;
                        hottest = Math.max(hottest, heat);
                    }
                    if (!rod && !absorber) continue;
                    String portId = rod ? "oritech:reactor_fuel_port" : "oritech:reactor_absorber_port";
                    if (!id(level.getBlockState(top).getBlock()).equals(portId)) return null;
                    var port = level.getBlockEntity(top);
                    if (!entity(port, level, top, rod ? FUEL : COOLANT)) return null;
                    int available = integer(port, "availableFuel");
                    int capacity = integer(port, "currentFuelOriginalCapacity");
                    if (available < 0 || capacity < 0 || available > capacity) return null;
                    if (rod) { rods++; fuel += available; fuelCapacity += capacity; }
                    else { absorbers++; coolant += available; coolantCapacity += capacity; }
                }
            }
            if (rods == 0) return null;
            int maximum = controller.getClass().getField("MAX_HEAT").getInt(null);
            int warning = integer(controller, "warningHeatThreshold");
            long disabledUntil = controller.getClass().getField("disabledUntil").getLong(controller);
            if (maximum <= 0 || warning < 0 || disabledUntil < 0) return null;
            var saved=controller.saveWithoutMetadata(level.registryAccess());
            String sampled=!saved.contains("redstone_disabled")?"unavailable":
                    saved.getBoolean("redstone_disabled")?"disabled":"clear";
            return new Report("Fuel buffer " + fuel + "/" + fuelCapacity + " (" + rods + " rod columns); coolant buffer "
                    + coolant + "/" + coolantCapacity + " (" + absorbers + " absorbers); heat " + hottest
                    + "/" + maximum + " (warning " + warning + "); vents " + vents + ", heat pipes " + pipes
                    + "; cooldown " + (level.getGameTime() < disabledUntil ? "active until tick " + disabledUntil : "inactive")
                    + "; current signal input " + (redstoneInput ? "present" : "absent")
                    + " (" + redstonePorts + " ports) • last sampled signal interlock " + sampled
                    + (hottest>warning?" • HIGH HEAT":""),Math.clamp(hottest*15L/maximum,0,15));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static long positionKey(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    private static boolean bounds(BlockPos min, BlockPos max, BlockPos root, Direction out) {
        if (min == null || max == null) return false;
        long dx = (long) max.getX() - min.getX(), dy = (long) max.getY() - min.getY(), dz = (long) max.getZ() - min.getZ();
        if (dx < 2 || dy < 2 || dz < 2 || dx >= MAX_SIDE || dy >= MAX_SIDE || dz >= MAX_SIDE
                || root.getX() < min.getX() || root.getX() > max.getX()
                || root.getY() < min.getY() || root.getY() > max.getY()
                || root.getZ() < min.getZ() || root.getZ() > max.getZ()) return false;
        return switch (out) {
            case NORTH -> root.getZ() == min.getZ();
            case SOUTH -> root.getZ() == max.getZ();
            case WEST -> root.getX() == min.getX();
            case EAST -> root.getX() == max.getX();
            default -> false;
        };
    }

    private static String id(net.minecraft.world.level.block.Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }
    private static boolean entity(BlockEntity be, ServerLevel level, BlockPos pos, String name) {
        return be != null && !be.isRemoved() && be.getLevel() == level && pos.equals(be.getBlockPos())
                && be.getClass().getName().equals(name);
    }
    private static Object field(Object object, String name) throws ReflectiveOperationException {
        Field f = object.getClass().getField(name);
        return f.get(object);
    }
    private static int integer(Object object, String name) throws ReflectiveOperationException {
        return object.getClass().getField(name).getInt(object);
    }
    private static boolean bool(Object object, String name) throws ReflectiveOperationException {
        return object.getClass().getField(name).getBoolean(object);
    }
}
