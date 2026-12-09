package com.cybersicilian.exile_earlywindow;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import net.neoforged.fml.earlydisplay.RenderElement;
import net.neoforged.fml.earlydisplay.SimpleBufferBuilder;

/**
 * One layer of the startup window, painted each frame into the window's framebuffer, in framebuffer pixels with y
 * down. The window's shader is active; a painter picks its own render type and texture unit.
 */
@FunctionalInterface
interface Painter {
    void paint(SimpleBufferBuilder bb, RenderElement.DisplayContext ctx, Fade fade);

    /** How opaque the window is drawn: 255 while loading, falling to 0 as the main menu fades in. */
    record Fade(int alpha) {
        int of(int a) {
            return a * alpha / 255;
        }
    }

    /**
     * This painter as one of the stock window's draw elements. {@link RenderElement} builds its renderer from two
     * package-private interfaces, so they are met with proxies, made in NeoForge's own package as the JDK does for
     * non-public interfaces. The element never retires.
     */
    default RenderElement asElement() {
        try {
            ClassLoader loader = RenderElement.class.getClassLoader();
            Class<?> initializer = Class.forName(RenderElement.class.getName() + "$Initializer", false, loader);
            Class<?> renderer = Class.forName(RenderElement.class.getName() + "$Renderer", false, loader);
            Object draw = proxy(loader, renderer, "accept", args -> {
                paint((SimpleBufferBuilder) args[0], (RenderElement.DisplayContext) args[1], new Fade(globalAlpha()));
                return null;
            });
            Object init = proxy(loader, initializer, "get", args -> draw);
            Constructor<RenderElement> make = RenderElement.class.getConstructor(initializer);
            return make.newInstance(init);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot make a startup window element", e);
        }
    }

    private static Object proxy(ClassLoader loader, Class<?> type, String method, Call call) {
        InvocationHandler handler = (self, m, args) -> switch (m.getName()) {
            case "hashCode" -> System.identityHashCode(self);
            case "equals" -> self == args[0];
            case "toString" -> "Exilecraft startup window " + type.getSimpleName();
            default -> {
                if (!m.getName().equals(method)) {
                    throw new UnsupportedOperationException(m.getName());
                }
                yield call.run(args);
            }
        };
        return Proxy.newProxyInstance(loader, new Class<?>[] {type}, handler);
    }

    @FunctionalInterface
    interface Call {
        Object run(Object[] args);
    }

    /** RenderElement.globalAlpha: the fade the in-game overlay sets while the menu comes in. */
    private static int globalAlpha() {
        try {
            return Alpha.FIELD.getInt(null);
        } catch (IllegalAccessException e) {
            return 255;
        }
    }

    final class Alpha {
        static final java.lang.reflect.Field FIELD = Hidden.field(RenderElement.class, "globalAlpha");

        private Alpha() {}
    }
}
