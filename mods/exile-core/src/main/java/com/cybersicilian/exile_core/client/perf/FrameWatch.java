package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/**
 * Writes the render thread's stack to the log when a frame stalls, so a menu that "wedges" names what holds it: a frame
 * that has not finished {@link #STALL_MS} after it started, while the window has focus (an unfocused window is held to
 * a frame a second on purpose, by Dynamic FPS), is reported once, then every {@link #AGAIN_MS} while it lasts (a few
 * times at most), and its whole length when it ends. A watcher thread reads the stack; the render thread only stamps
 * the time each frame starts.
 *
 * <p>A slow menu can also be a frame rate held low, not a stalled frame: Dynamic FPS draws one frame a second when it
 * believes the window is unfocused. So every {@link #RATE_MS} a rate under {@link #LOW_FPS} is logged with the game's
 * idea of focus beside the window system's ({@code glfwGetWindowAttrib}, read on the render thread as macOS requires).
 */
public final class FrameWatch {
    private static final long STALL_MS = 1500, AGAIN_MS = 5000, TICK_MS = 250;
    private static final int MOST_REPORTS = 6, DEPTH = 45, LOW_FPS = 15;
    private static final long RATE_MS = 10_000;

    private static volatile long frameAt;
    private static volatile Thread render;
    private static long rateFrom;
    private static int frames;

    private FrameWatch() {}

    public static void init() {
        PlayCapture.init();
        // The benchmark is opt-in and should also tolerate a stripped runtime.
        if (ModuleLayer.boot().findModule("jdk.jfr").isPresent()) ClientFrameTrace.init();
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre e) -> {
            if (render == null) start(Thread.currentThread());
            frameAt = System.nanoTime();
            rate(frameAt);
        });
    }

    private static void start(Thread renderThread) {
        render = renderThread;
        Thread t = new Thread(FrameWatch::watch, "Exile-FrameWatch");
        t.setDaemon(true);
        t.setPriority(Thread.MAX_PRIORITY);
        t.start();
    }

    private static void watch() {
        long stalled = 0, nextReport = 0;
        int reports = 0;
        while (true) {
            try {
                Thread.sleep(TICK_MS);
            } catch (InterruptedException e) {
                return;
            }
            String snapshot = CompactPacing.sample(System.nanoTime());
            if (snapshot != null) ExileCore.LOGGER.info(snapshot);
            long at = frameAt, ms = (System.nanoTime() - at) / 1_000_000;
            if (stalled != 0 && stalled != at) {   // the stalled frame finished
                ExileCore.LOGGER.warn("Frame stall over: one frame took about {} ms", (at - stalled) / 1_000_000);
                stalled = 0;
            }
            if (ms < STALL_MS || !Minecraft.getInstance().isWindowActive()) continue;
            if (stalled != at) {
                stalled = at;
                reports = 0;
                nextReport = 0;
            }
            if (ms >= nextReport && reports < MOST_REPORTS) {
                report(ms);
                reports++;
                nextReport = ms + AGAIN_MS;
            }
        }
    }

    /** Counts frames on the render thread; a window of {@link #RATE_MS} under {@link #LOW_FPS} is logged. */
    private static void rate(long now) {
        frames++;
        if (rateFrom == 0) rateFrom = now;
        long ms = (now - rateFrom) / 1_000_000;
        if (ms < RATE_MS) return;
        float fps = frames * 1000f / ms;
        if (fps < LOW_FPS) {
            Minecraft mc = Minecraft.getInstance();
            long w = mc.getWindow().getWindow();
            boolean focused = GLFW.glfwGetWindowAttrib(w, GLFW.GLFW_FOCUSED) != 0, hovered = GLFW.glfwGetWindowAttrib(w, GLFW.GLFW_HOVERED) != 0;
            Screen screen = mc.screen;
            if (focused || hovered || mc.isWindowActive())   // someone is at the window: not a game left in the background
                ExileCore.LOGGER.warn("Low frame rate: {} fps over {} s (game focused {}, window focused {}, hovered {}, screen {})",
                        String.format("%.1f", fps), ms / 1000, mc.isWindowActive(), focused, hovered,
                        screen == null ? "none" : screen.getClass().getName());
        }
        rateFrom = now;
        frames = 0;
    }

    private static void report(long ms) {
        Thread t = render;
        Screen screen = Minecraft.getInstance().screen;
        StringBuilder b = new StringBuilder();
        StackTraceElement[] stack = t.getStackTrace();
        for (int i = 0; i < Math.min(DEPTH, stack.length); i++) b.append("\n\tat ").append(stack[i]);
        ExileCore.LOGGER.warn("Frame stalled for {} ms (screen {}, render thread {}):{}", ms,
                screen == null ? "none" : screen.getClass().getName(), t.getState(), b);
    }
}
