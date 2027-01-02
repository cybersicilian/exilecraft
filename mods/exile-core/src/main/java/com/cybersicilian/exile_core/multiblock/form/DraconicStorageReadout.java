package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Observes the core's cached native validity flags; does not validate or form the shell. */
final class DraconicStorageReadout {
    private DraconicStorageReadout() {}
    private static final ClassValue<Optional<Method>> VALIDITY = new ClassValue<>() {
        @Override protected Optional<Method> computeValue(Class<?> type) {
            if (!type.getName().equals("com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore")) return Optional.empty();
            try {
                Method method = type.getMethod("isStructureValid");
                return method.getReturnType() == boolean.class ? Optional.of(method) : Optional.empty();
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return Optional.empty();
            }
        }
    };
    static String read(BlockEntity owner) {
        if (owner == null || owner.isRemoved()) return null;
        var method = VALIDITY.get(owner.getClass());
        if (method.isEmpty()) return null;
        try {
            Object value = method.get().invoke(owner);
            if (!(value instanceof Boolean valid)) return null;
            return valid ? "Energy core • Structure valid" : "Energy core • Structure invalid";
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
    }
}
