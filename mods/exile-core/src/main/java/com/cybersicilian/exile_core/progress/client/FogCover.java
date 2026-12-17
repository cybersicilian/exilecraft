package com.cybersicilian.exile_core.progress.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/**
 * Where the fog has to end so a chunk never loads in clear view (Ian, 2026-12-17: "chunks are popping in before the
 * fog covers them"). Where nothing is drawn beyond the loaded chunks (no Distant Horizons, or no far terrain made
 * there yet: {@link HorizonCover}), the edge sits a chunk and a half inside the nearest chunk still missing ahead,
 * within the render distance (the smaller of the client's and the server's), so new chunks arrive inside the fog.
 * Where far terrain stands behind them, a chunk loads over its own far shape and the view stays open. The edge closes
 * in half a second and opens over about two, so it never snaps. Vanilla's fog ({@link ActFogClient}), Distant
 * Horizons' ({@link ActFogDh}) and shader packs ({@link #uniform}, {@code exileFogFar}) all take it. Names no other
 * mod's classes.
 */
public final class FogCover {
    /** Blocks the fog ends inside the loaded edge: a chunk and a half. */
    private static final int MARGIN = 24;
    /** Degrees either side of the view that count: a wide field of view and a little turn. */
    private static final int SPREAD = 60;

    private static Object level;
    private static float edge = Float.POSITIVE_INFINITY;

    private FogCover() {}

    /**
     * Once a tick. {@code beyond} is how far the view reaches while far terrain is drawn past the loaded chunks, else
     * 0; {@code sectors} is what is known of that terrain ({@link HorizonCover#sweep}), or null when it can't be
     * asked, which leaves the view open.
     */
    static void tick(Minecraft mc, int beyond, int[] sectors) {
        if (mc.level == null) {
            level = null;
            edge = Float.POSITIVE_INFINITY;
            return;
        }
        var camera = mc.gameRenderer.getMainCamera();
        float view = mc.gameRenderer.getRenderDistance(), yaw = camera.getYRot();
        float open = Math.max(view, beyond), target;
        if (beyond <= view) target = inside(mc, view, yaw);
        else if (sectors == null) target = open;
        else {
            int far = HorizonCover.facing(sectors, yaw, SPREAD);
            target = far == HorizonCover.CLOSED ? inside(mc, view, yaw) : Math.min(far, open);
        }
        float now = mc.level != level ? target : Math.min(edge, open);
        level = mc.level;
        now = target < now ? Math.max(target, now * 0.8F) : Math.min(target, now * 1.06F + 0.5F);
        edge = now >= open ? Float.POSITIVE_INFINITY : now;
    }

    /** A chunk and a half inside the nearest chunk still missing ahead, never under half the render distance. */
    private static float inside(Minecraft mc, float view, float yaw) {
        var eye = mc.gameRenderer.getMainCamera().getPosition();
        var chunks = mc.level.getChunkSource();
        float loaded = view;
        for (int a = -SPREAD; a <= SPREAD; a += 30) {
            double angle = Math.toRadians(yaw + a), sin = Math.sin(angle), cos = Math.cos(angle);
            for (float d = 24; d < loaded; d += 16) {
                if (chunks.hasChunk(Mth.floor(eye.x - sin * d) >> 4, Mth.floor(eye.z + cos * d) >> 4)) continue;
                loaded = d;
                break;
            }
        }
        return Math.max(Math.max(16, view * 0.5F), loaded - MARGIN);
    }

    /** The edge in blocks; infinite while the view is open. */
    static float edge() {
        return edge;
    }

    /** For shader packs ({@code uniform float exileFogFar}): the edge in blocks, or 0 while the view is open. */
    public static float uniform() {
        return Float.isInfinite(edge) ? 0.0F : edge;
    }
}
