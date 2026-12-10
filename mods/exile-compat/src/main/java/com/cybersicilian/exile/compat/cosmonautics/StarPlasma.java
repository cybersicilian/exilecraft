package com.cybersicilian.exile.compat.cosmonautics;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.renderer.texture.DynamicTexture;
import com.mojang.blaze3d.platform.NativeImage;

/**
 * Create Cosmonautics' sun texture, redrawn on a background thread. The mod redrew it on the render thread whenever
 * the game time moved: about 6 ms of noise per redraw (4,096 pixels, 22 Perlin samples each), five times a second
 * after {@link #STEP}, and 15% of the render thread in the 1 Dec perf tour at every graphics profile, Low included.
 * Each sky frame now only copies the newest finished picture into the texture (4,096 writes and one upload) and asks
 * for the next step; one low-priority thread draws it with {@link PlasmaPixels}. Same picture, same animation speed;
 * under a busy CPU the sun's surface just updates a little less often.
 */
public final class StarPlasma {
    /** Game ticks per redraw: five a second, as the 30 Nov FPS pass set it (the plasma has 12 flat bands). */
    public static final long STEP = 4L;

    private static final AtomicReference<int[]> READY = new AtomicReference<>();
    private static final AtomicBoolean DRAWING = new AtomicBoolean();
    private static final ExecutorService PAINTER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Exile star plasma");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });
    /** The step last asked for; render thread only. */
    private static long asked = Long.MIN_VALUE;

    private StarPlasma() {
    }

    /** The game time read in whole steps. */
    public static long step(long gameTime) {
        return gameTime - Math.floorMod(gameTime, STEP);
    }

    /** Render thread, each sky frame: show the newest finished picture and ask for the current step's. */
    public static void frame(DynamicTexture texture, long gameTime) {
        int[] pixels = READY.getAndSet(null);
        NativeImage image = texture.getPixels();
        if (pixels != null && image != null && image.getWidth() == PlasmaPixels.SIZE
                && image.getHeight() == PlasmaPixels.SIZE) {
            for (int y = 0; y < PlasmaPixels.SIZE; y++) {
                for (int x = 0; x < PlasmaPixels.SIZE; x++) {
                    image.setPixelRGBA(x, y, pixels[y * PlasmaPixels.SIZE + x]);
                }
            }
            texture.upload();
        }
        long step = step(gameTime);
        if (step != asked && DRAWING.compareAndSet(false, true)) {
            asked = step;
            PAINTER.execute(() -> {
                try {
                    READY.set(PlasmaPixels.draw(step));
                } finally {
                    DRAWING.set(false);
                }
            });
        }
    }
}
