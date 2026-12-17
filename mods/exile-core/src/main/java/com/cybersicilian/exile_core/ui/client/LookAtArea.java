package com.cybersicilian.exile_core.ui.client;

import javax.annotation.Nullable;
import net.minecraft.client.renderer.Rect2i;

/**
 * Where the look-at panel was last drawn, in GUI pixels, for what stands at the same edge to keep clear of. Set by
 * {@code compat/jade/LookAtFit}; nothing here names Jade, so the HUD can ask whether or not Jade is loaded.
 */
public final class LookAtArea {
    /** A panel not drawn for this long is gone. */
    private static final long STALE_NANOS = 100_000_000L;
    @Nullable private static Rect2i at;
    private static long drawnAt;

    private LookAtArea() {}

    public static void drawn(Rect2i area) {
        at = area;
        drawnAt = System.nanoTime();
    }

    /** The panel's place, or null while it isn't showing. */
    @Nullable
    public static Rect2i get() { return at != null && System.nanoTime() - drawnAt < STALE_NANOS ? at : null; }
}
