package com.cybersicilian.exile_earlywindow;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Reflection into NeoForge's early display, whose draw list, font metrics and fade are not public. Its jar is an
 * automatic module, so every package is open to this. Each use names the member it reaches; a NeoForge update that
 * renames one fails here with that name, and {@link ExileWindow} then keeps the stock picture.
 */
final class Hidden {
    private Hidden() {}

    static Field field(Class<?> owner, String name) {
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException("NeoForge's early display has no field " + owner.getSimpleName() + "." + name, e);
        }
    }

    static Method method(Class<?> owner, String name, Class<?>... params) {
        try {
            Method m = owner.getDeclaredMethod(name, params);
            m.setAccessible(true);
            return m;
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException("NeoForge's early display has no method " + owner.getSimpleName() + "." + name, e);
        }
    }

    /** A field of the stock window, read through the class that declares it. */
    @SuppressWarnings("unchecked")
    static <T> T get(ExileWindow window, String name) {
        try {
            return (T) field(window.getClass().getSuperclass(), name).get(window);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    static void set(ExileWindow window, String name, Object value) {
        try {
            field(window.getClass().getSuperclass(), name).set(window, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    static int callInt(Method method, Object target) {
        try {
            return (int) method.invoke(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
