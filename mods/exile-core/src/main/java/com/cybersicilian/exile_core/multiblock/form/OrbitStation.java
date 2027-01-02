package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;

/** Read-only Oritech 1.2.14 controller diagnostics. The caller owns the station footprint and power. */
final class OrbitStation {
    private static final String CONTROLLER = "oritech:accelerator_controller";
    private static final String RING = "oritech:accelerator_ring";
    private static final String MOTOR = "oritech:accelerator_motor";
    private static final String SENSOR = "oritech:accelerator_sensor";
    private static final String ENTITY = "rearth.oritech.block.entity.accelerator.AcceleratorControllerBlockEntity";

    private OrbitStation() {}

    /** Restricts the approach to the controller front; caller must validate every station cell. */
    static boolean valid(ServerLevel level, BlockPos root, Direction outward) {
        if (level == null || root == null || outward == null || !outward.getAxis().isHorizontal()
                || !level.hasChunkAt(root)) return false;
        BlockState state = level.getBlockState(root);
        return id(state).equals(CONTROLLER) && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                && state.getValue(BlockStateProperties.HORIZONTAL_FACING) == outward
                && controller(level, root) != null;
    }

    /** Returns null when the controller or the native serialized particle status is unavailable. */
    record Report(String text,int signal) {}
    static Report report(ServerLevel level, BlockPos root, Direction outward) {
        if (!valid(level, root, outward)) return null;
        BlockEntity entity = controller(level, root);
        BlockPos injection = root.relative(outward.getOpposite());
        String alignment = alignment(level, injection, outward.getCounterClockWise());
        try {
            // Oritech saves its current private particle, not getParticle()'s potentially stale lastParticle.
            CompoundTag tag = entity.saveWithoutMetadata(level.registryAccess());
            if (!tag.contains("particle")) return new Report("No serialized particle • " + alignment,0);
            CompoundTag particle = tag.getCompound("particle");
            if (!particle.contains("speed") || !particle.contains("lastGate") || !particle.contains("nextGate")
                    || !particle.contains("posX") || !particle.contains("posY") || !particle.contains("posZ")) return null;
            BlockPos last = BlockPos.of(particle.getLong("lastGate"));
            BlockPos next = BlockPos.of(particle.getLong("nextGate"));
            long speed=particle.getLong("speed");
            return new Report("Beam speed " + speed + ", position "
                    + particle.getFloat("posX") + ", " + particle.getFloat("posY") + ", "
                    + particle.getFloat("posZ") + "; gates " + coords(last) + " -> " + coords(next)
                    + " • " + alignment,Math.clamp(speed,0,15));
        } catch (RuntimeException unavailable) {
            // Native serialization can fail when a just-injected particle has no next gate.
            return null;
        }
    }

    private static BlockEntity controller(ServerLevel level, BlockPos root) {
        BlockEntity entity = level.getBlockEntity(root);
        return entity != null && !entity.isRemoved() && entity.getLevel() == level
                && root.equals(entity.getBlockPos()) && ENTITY.equals(entity.getClass().getName()) ? entity : null;
    }

    private static String alignment(ServerLevel level, BlockPos start, Direction travel) {
        if (!level.hasChunkAt(start)) return "Injection ring: unloaded";
        if (!id(level.getBlockState(start)).equals(RING)) return "Injection ring: missing behind controller";
        // Native initial speed is 1, so findNextGate searches at most two blocks.
        for (int distance = 1; distance <= 2; distance++) {
            BlockPos at = start.relative(travel, distance);
            if (!level.hasChunkAt(at)) return "Injection ring present; first gate: unloaded";
            BlockState state = level.getBlockState(at);
            String block = id(state);
            if (state.isAir()) continue;
            if (block.equals(MOTOR) || block.equals(SENSOR))
                return "Injection ring present; first gate: " + block;
            if (!block.equals(RING)) return "Injection ring present; first gate: obstructed by " + block;
            if (!state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return "First ring: facing unavailable";
            Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            int bent = number(state, "bent");
            int redstone = number(state, "redstone_state");
            if (bent < 0 || redstone < 0) return "First ring: alignment unavailable";
            boolean aligned = endpoint(at, facing.getOpposite(), null, distance).equals(start)
                    || endpoint(at, facing, bend(facing, bent), distance).equals(start)
                    || redstone != 3 && endpoint(at, facing, bend(facing, redstone), distance).equals(start);
            if (aligned) return "Injection ring present; first ring aligned at " + coords(at);
            // Native search continues past a misaligned ring.
        }
        return "Injection ring present; no aligned first gate within 2 blocks";
    }

    private static Direction bend(Direction facing, int value) {
        return value == 1 ? facing.getClockWise() : value == 2 ? facing.getCounterClockWise() : null;
    }

    private static BlockPos endpoint(BlockPos at, Direction forward, Direction side, int distance) {
        BlockPos result = at.relative(forward, distance);
        return side == null ? result : result.relative(side, distance);
    }

    private static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    private static int number(BlockState state, String name) {
        Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
        if (property == null) return -1;
        try { return Integer.parseInt(value(state, property)); }
        catch (NumberFormatException invalid) { return -1; }
    }

    private static String id(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    }

    private static String coords(BlockPos pos) {
        return pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }
}
