package com.cybersicilian.exile_core.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Method handles to another mod's public methods by class name, so Core needs no compile dependency on it (Complicated
 * Bees, Dynamic Trees). Types are a {@link Class} or a class name; null comes back when the mod or method is missing,
 * and the caller treats that as the mod being absent.
 */
public final class ByName {
    private ByName() {}

    /** A static ({@code isStatic}) or instance method {@code owner.name(args)} returning {@code returns}, or null. */
    public static MethodHandle method(String owner, String name, boolean isStatic, Object returns, Object... args) {
        try {
            Class<?> c = type(owner);
            MethodType t = MethodType.methodType(type(returns), types(args));
            return isStatic ? MethodHandles.publicLookup().findStatic(c, name, t) : MethodHandles.publicLookup().findVirtual(c, name, t);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    /** The public constructor {@code new owner(args)}, or null. */
    public static MethodHandle constructor(String owner, Object... args) {
        try {
            return MethodHandles.publicLookup().findConstructor(type(owner), MethodType.methodType(void.class, types(args)));
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    private static Class<?>[] types(Object[] args) throws ClassNotFoundException {
        Class<?>[] a = new Class<?>[args.length];
        for (int i = 0; i < args.length; i++) a[i] = type(args[i]);
        return a;
    }

    private static Class<?> type(Object t) throws ClassNotFoundException {
        return t instanceof Class<?> k ? k : Class.forName((String) t, false, ByName.class.getClassLoader());
    }
}
