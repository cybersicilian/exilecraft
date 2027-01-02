package com.cybersicilian.exile_core.compat.punchy;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.anim.client.ReloadPose;
import com.cybersicilian.exile_core.anim.client.WorkPose;
import com.cybersicilian.exile_core.technique.client.TechniqueClient;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.world.entity.Entity;

/**
 * Tells Punchy! Moves to step aside while a player works a station, so our {@link WorkPose} poses them and every
 * watcher sees the strike, stir or crank (docs/animation.md § Who sees what, #2893).
 *
 * <p>Moves 1.1's one Java API is {@code punchymoves.api.client.AnimationIntent}: {@code register(Function<
 * AbstractClientPlayer, Kind>)} returns an {@link AutoCloseable}, and {@code Kind} is {@code UNSPECIFIED},
 * {@code BASE_MOVEMENT} or {@code SPECIAL_ACTION}. Moves has no Maven artifact we compile against, so it is reached by
 * reflection: absent, or shaped otherwise, this logs once and our pose still adds to whatever Moves draws.
 */
final class MovesYield {
    static final String API = "punchymoves.api.client.AnimationIntent";

    /** Kept so the registration lives as long as the client; Moves would drop it on {@code close()}. */
    private static AutoCloseable registration;

    private MovesYield() {}

    static void install() {
        if (registration != null) return;
        Class<?> api;
        try {
            api = Class.forName(API);
        } catch (ClassNotFoundException | LinkageError e) {
            return;   // Moves not installed: nothing to yield to
        }
        try {
            Method register = register(api);
            Object special = kind(api, "SPECIAL_ACTION"), none = kind(api, "UNSPECIFIED");
            if (register == null || special == null || none == null) {
                ExileCore.LOGGER.warn("Punchy! Moves' AnimationIntent has another shape: work beats add to Moves' pose");
                return;
            }
            Function<Object, Object> reader = p -> p instanceof Entity e
                    && (ReloadPose.playing(e) || WorkPose.playing(e) || TechniqueClient.playing(e)) ? special : none;
            Object handle = register.invoke(null, reader);
            registration = handle instanceof AutoCloseable c ? c : () -> {};
            ExileCore.LOGGER.info("Punchy! Moves yields to work beats and techniques (AnimationIntent)");
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            ExileCore.LOGGER.warn("Punchy! Moves' AnimationIntent refused us: work beats add to Moves' pose", e);
        }
    }

    /** The static {@code register} that takes a reader function. */
    private static Method register(Class<?> api) {
        for (Method m : api.getMethods())
            if (m.getName().equals("register") && Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 1
                    && m.getParameterTypes()[0].isAssignableFrom(Function.class)) return m;
        return null;
    }

    /** A {@code Kind} constant by name: from {@code query}'s return type, a nested enum, or a sibling {@code Kind}. */
    private static Object kind(Class<?> api, String name) {
        List<Class<?>> enums = new ArrayList<>();
        for (Method m : api.getMethods()) if (m.getName().equals("query") && m.getReturnType().isEnum()) enums.add(m.getReturnType());
        for (Class<?> c : api.getClasses()) if (c.isEnum()) enums.add(c);
        try {
            enums.add(Class.forName(api.getPackageName() + ".Kind"));
        } catch (ClassNotFoundException | LinkageError ignored) {
            // nested, as above
        }
        for (Class<?> c : enums) {
            Object[] constants = c.getEnumConstants();
            if (constants == null) continue;
            for (Object k : constants) if (((Enum<?>) k).name().equals(name)) return k;
        }
        return null;
    }
}
