package com.cybersicilian.exile_core.vanity.dye.client;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.reflect.Method;

/**
 * Whether an Iris shader pack is in use (by reflection on {@code net.irisshaders.iris.api.v0.IrisApi}, no compile
 * dependency). A shader pack replaces the core shaders, so custom ones can draw nothing or crash under it.
 */
public final class ShaderPacks {
    private ShaderPacks() {}

    private static boolean looked;
    private static Object api;
    private static Method inUse;

    public static boolean inUse() {
        if (!looked) find();
        if (inUse == null) return false;
        try {
            return (boolean) inUse.invoke(api);
        } catch (ReflectiveOperationException | RuntimeException e) {
            inUse = null;
            return false;
        }
    }

    private static void find() {
        looked = true;
        try {
            Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            api = c.getMethod("getInstance").invoke(null);
            inUse = c.getMethod("isShaderPackInUse");
        } catch (ClassNotFoundException e) {
            inUse = null; // no Iris
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            ExileCore.LOGGER.warn("Iris is present but its API could not be read: {}", e.toString());
            inUse = null;
        }
    }
}
