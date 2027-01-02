package com.cybersicilian.exile_core.multiblock.form;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Passive, local snapshots. A remote clock may own newer work during handover. */
final class ManifoldReadout {
    private ManifoldReadout() {}
    private static final String ROOT = "io.github.stainlessstasis.manifold.factory_component.";
    private record Access(Method component, Method first, Method second) {}

    private static final ClassValue<Optional<Access>> ACCESS = new ClassValue<>() {
        @Override protected Optional<Access> computeValue(Class<?> type) {
            try {
                String name = type.getName();
                if (name.equals(ROOT + "machine.MachineBlockEntity")) {
                    Method component = type.getMethod("getFactoryComponent");
                    Class<?> machine = component.getReturnType();
                    if (!machine.getName().equals(ROOT + "machine.Machine")) return Optional.empty();
                    return Optional.of(new Access(component, machine.getMethod("remainingWork"), null));
                }
                if (name.equals(ROOT + "consumer.ConsumerBlockEntity")) {
                    Method component = type.getMethod("getFactoryComponent");
                    Class<?> consumer = component.getReturnType();
                    if (!consumer.getName().equals(ROOT + "consumer.Consumer")) return Optional.empty();
                    return Optional.of(new Access(component, consumer.getMethod("getBufferedCount"),
                            consumer.getMethod("isProcessing")));
                }
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return Optional.empty();
            }
            return Optional.empty();
        }
    };

    /** Caller verifies target identity, loaded chunk and read permission. */
    static String read(ResourceLocation id, BlockEntity owner) {
        if (owner == null || !id.getNamespace().equals("manifold")) return null;
        String path = id.getPath();
        if (!path.equals("machine") && !path.equals("lab")) return null;
        var access = ACCESS.get(owner.getClass());
        if (access.isEmpty()) return null;
        try {
            Access a = access.get();
            Object component = a.component().invoke(owner);
            if (component == null) return null;
            Object first = a.first().invoke(component);
            if (path.equals("machine") && a.second() == null && first instanceof Long ticks)
                return machine(ticks);
            if (path.equals("lab") && a.second() != null && first instanceof Integer entries) {
                Object processing = a.second().invoke(component);
                if (processing instanceof Boolean active) return lab(entries, active);
            }
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException | LinkageError unavailable) {
            return null;
        }
        return null;
    }

    static String machine(long ticks) {
        if (ticks < -1) return null;
        if (ticks == -1) return "Machine • no local pending work";
        if (ticks == 0) return "Machine • local output stalled";
        return "Machine • local pending " + ticks + " ticks";
    }

    static String lab(int entries, boolean processing) {
        if (entries < 0) return null;
        return "Lab • local buffer " + entries + " entries • local processing " + (processing ? "yes" : "no");
    }
}
