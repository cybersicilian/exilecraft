package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashSet;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Validate only the native machine's declared cells, including the drill's reversed facing.
 * No formation calls, global searches, private fields or chunk loads. */
final class OritechCores {
    private OritechCores() {}
    private record Api(Method connected,Method positions,Method facing,Method rotate) {}

    private static final ClassValue<Optional<Api>> API=new ClassValue<>() {
        @Override protected Optional<Api> computeValue(Class<?> type) {
            try {
                var loader=type.getClassLoader();
                if (!Class.forName("rearth.oritech.util.MultiblockMachineController",false,loader).isAssignableFrom(type))
                    return Optional.empty();
                var geometry=Class.forName("rearth.oritech.util.Geometry",false,loader);
                return Optional.of(new Api(type.getMethod("getConnectedCores"),type.getMethod("getCorePositions"),
                        type.getMethod("getFacingForMultiblock"),geometry.getMethod("rotatePosition",Vec3i.class,Direction.class)));
            } catch (ReflectiveOperationException | LinkageError | SecurityException ex) {
                return Optional.empty();
            }
        }
    };
    private static final ClassValue<Optional<Method>> CONTROLLER=new ClassValue<>() {
        @Override protected Optional<Method> computeValue(Class<?> type) {
            try {
                return Optional.of(type.getMethod("getControllerPos"));
            } catch (ReflectiveOperationException | LinkageError | SecurityException ex) {
                return Optional.empty();
            }
        }
    };

    static boolean attached(BlockEntity owner) {
        var level=owner.getLevel();
        var root=owner.getBlockPos();
        var api=API.get(owner.getClass()).orElse(null);
        if (api==null || owner.isRemoved() || level==null || !level.hasChunkAt(root) || level.getBlockEntity(root)!=owner)
            return false;
        try {
            if (!(api.facing.invoke(owner) instanceof Direction facing)
                    || !(api.positions.invoke(owner) instanceof Collection<?> required)
                    || required.isEmpty() || required.size()>128
                    || !(api.connected.invoke(owner) instanceof Collection<?> assigned) || assigned.size()!=required.size())
                return false;
            var pending=new HashSet<>(assigned);
            if (pending.size()!=assigned.size()) return false;
            for (var step:required) {
                if (!(step instanceof Vec3i local) || !(api.rotate.invoke(null,local,facing) instanceof Vec3i delta))
                    return false;
                var at=root.offset(delta);
                if (!pending.remove(at) || !level.hasChunkAt(at)) return false;
                var state=level.getBlockState(at);
                if (!(state.getBlock().getStateDefinition().getProperty("core_used") instanceof BooleanProperty used)
                        || !state.getValue(used)) return false;
                var cell=level.getBlockEntity(at);
                if (cell==null || cell.isRemoved() || cell.getLevel()!=level || !cell.getBlockPos().equals(at)) return false;
                var method=CONTROLLER.get(cell.getClass()).orElse(null);
                if (method==null || !root.equals(method.invoke(cell))) return false;
            }
            return pending.isEmpty();
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            return false;
        }
    }
}
