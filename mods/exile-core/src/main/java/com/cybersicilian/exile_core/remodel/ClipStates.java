package com.cybersicilian.exile_core.remodel;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.VariantHolder;
import net.minecraft.world.item.DyeColor;

/**
 * Reads a foreign mob's state without compiling against its mod. A clip named {@code walk} plays while the mob's own
 * {@code walkAnimationState} field (vanilla's {@link AnimationState}, which most mods since 1.19.4 animate by) is
 * started, so a remodel follows the mob's own sense of when it sits, rears or sleeps. A mob without that field falls
 * back to what vanilla can tell: {@code sleep}, {@code sit}, {@code swim}, {@code run}, {@code walk}, and {@code idle}
 * always. A {@link Remodel#once once} clip holds until its length has run since its state started; a
 * {@link Remodel#hold hold} clip while its state lasts. The original renderer advanced each state's clock as it drew;
 * ours does it here. The variant is vanilla's {@link VariantHolder} when the mob is one, else its {@code getVariantString()}
 * (Naturalist's data-driven variants), namespace dropped.
 */
public final class ClipStates {
    private static final double RUN_SPEED_SQR = 0.06 * 0.06; // blocks a tick, squared: faster than a walk
    private static final double MOVE_SPEED_SQR = 1.0E-5;
    private static final ClassValue<Map<String, Optional<Field>>> FIELDS = new ClassValue<>() {
        @Override
        protected Map<String, Optional<Field>> computeValue(Class<?> type) {
            return new HashMap<>();
        }
    };
    private static final ClassValue<Map<String, Optional<Method>>> FLAGS = new ClassValue<>() {
        @Override
        protected Map<String, Optional<Method>> computeValue(Class<?> type) {
            return new HashMap<>();
        }
    };
    private static final ClassValue<Optional<Method>> VARIANT = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            try {
                Method m = type.getMethod("getVariantString");
                return m.getReturnType() == String.class ? Optional.of(m) : Optional.empty();
            } catch (NoSuchMethodException e) {
                return Optional.empty();
            }
        }
    };

    private ClipStates() {}

    /** The first of the remodel's clips whose state holds, or the last when none does; {@code ticks} is a clip's length. */
    public static String pick(Entity entity, Remodel remodel, ToDoubleFunction<String> ticks) {
        List<String> clips = remodel.clips();
        for (String clip : clips) {
            if (holds(entity, clip, remodel.once().contains(clip) ? ticks.applyAsDouble(clip) : -1)) return clip;
        }
        return clips.getLast();
    }

    /** The mob's no-argument boolean method {@code name} (or {@code "always"}), false when it has none. */
    public static boolean flag(Entity entity, String name) {
        if ("always".equals(name)) return true;
        Optional<Method> m = FLAGS.get(entity.getClass()).computeIfAbsent(name, n -> method(entity.getClass(), n));
        try {
            return m.isPresent() && Boolean.TRUE.equals(m.get().invoke(entity));
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** The mob's dye ({@code getDyeColor()}, Naturalist's hats), or null. */
    public static DyeColor dye(Entity entity) {
        Optional<Method> m = FLAGS.get(entity.getClass()).computeIfAbsent("getDyeColor", n -> method(entity.getClass(), n));
        try {
            return m.isPresent() && m.get().invoke(entity) instanceof DyeColor c ? c : null;
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    /** The mob's variant (path only), or {@code null} when it has none. */
    public static String variant(Entity entity) {
        Object v = null;
        if (entity instanceof VariantHolder<?> holder) {
            v = holder.getVariant();
        } else {
            Optional<Method> m = VARIANT.get(entity.getClass());
            if (m.isPresent()) {
                try {
                    v = m.get().invoke(entity);
                } catch (ReflectiveOperationException e) {
                    return null;
                }
            }
        }
        String name = v instanceof StringRepresentable s ? s.getSerializedName() : v instanceof String s ? s : null;
        return name == null ? null : name.substring(name.indexOf(':') + 1);
    }

    /** Whether the clip's state holds; a once clip ({@code ticks >= 0}) only until that many ticks have run. */
    private static boolean holds(Entity entity, String clip, double ticks) {
        Optional<Field> field = FIELDS.get(entity.getClass()).computeIfAbsent(clip, c -> find(entity.getClass(), c));
        if (field.isPresent()) {
            try {
                if (!(field.get().get(entity) instanceof AnimationState state) || !state.isStarted()) return false;
                state.updateTime(entity.tickCount, 1.0F);
                return ticks < 0 || state.getAccumulatedTime() < ticks * 50.0;
            } catch (IllegalAccessException e) {
                return false;
            }
        }
        double speed = entity.getDeltaMovement().horizontalDistanceSqr();
        return switch (clip) {
            case "sleep" -> entity instanceof LivingEntity living && living.isSleeping();
            case "sit" -> entity instanceof TamableAnimal tame && tame.isInSittingPose();
            case "howl" -> entity.isCrouching() && speed <= MOVE_SPEED_SQR;   // the beast shape's howl (#2837)
            case "swim" -> entity.isInWater();
            case "run" -> speed > RUN_SPEED_SQR || entity.isSprinting() && speed > MOVE_SPEED_SQR;
            case "walk" -> speed > MOVE_SPEED_SQR;
            default -> "idle".equals(clip);
        };
    }

    private static Optional<Method> method(Class<?> type, String name) {
        try {
            Method m = type.getMethod(name);
            m.setAccessible(true);
            return Optional.of(m);
        } catch (NoSuchMethodException | RuntimeException e) {
            return Optional.empty();
        }
    }

    private static Optional<Field> find(Class<?> type, String clip) {
        for (Class<?> c = type; c != null && c != Entity.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(clip + "AnimationState");
                if (!AnimationState.class.isAssignableFrom(f.getType())) return Optional.empty();
                f.setAccessible(true);
                return Optional.of(f);
            } catch (NoSuchFieldException ignored) {
                // look in the superclass
            } catch (RuntimeException e) { // a module that refuses access: read the mob as vanilla would
                return Optional.empty();
            }
        }
        return Optional.empty();
    }
}
