package com.cybersicilian.exile.compat.ars;

import net.minecraft.Util;

/**
 * When Ars Nouveau's sky pass is worth drawing. Ars draws the sky, clouds and rain a second time every frame into a
 * full-screen target that only Sky Weave blocks read (its {@code ars_nouveau_sky} render type): on every graphics
 * profile, with or without a Sky Weave anywhere near. The pass now runs while a Sky Weave was drawn in the last
 * {@link #HOLD_MS} milliseconds, and always once, since Ars makes the target in its first pass and the Sky Weave shader
 * reads it unchecked. A Sky Weave coming into view shows the sky of its last pass for one frame.
 */
public final class SkyWeaveSky {
    /** How long after the last Sky Weave drawn the pass keeps running. */
    public static final long HOLD_MS = 1000L;

    private static volatile long lastDrawn = Long.MIN_VALUE / 2;
    private static boolean drawnOnce;

    private SkyWeaveSky() {
    }

    /** A Sky Weave was drawn this frame. */
    public static void drawn() {
        lastDrawn = Util.getMillis();
    }

    /** Render thread, at Ars's sky pass: whether to draw it this frame. */
    public static boolean wanted() {
        if (!drawnOnce) {
            drawnOnce = true;
            return true;
        }
        return Util.getMillis() - lastDrawn <= HOLD_MS;
    }
}
