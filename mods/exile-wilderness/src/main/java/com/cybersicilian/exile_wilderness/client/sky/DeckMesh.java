package com.cybersicilian.exile_wilderness.client.sky;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

/**
 * The cloud layer's geometry, relative to an origin near the camera ({@link DeckBuffer} keeps it on the GPU): a square
 * grid on whole cells round the camera, fine enough for per-vertex fog, cover and weather. The overworld sees the
 * layer's underside, broken where the sky is open; the Welkin sees the sea's top, dark and swollen over the weather
 * ({@link SeaWeather}).
 */
final class DeckMesh {
    /** Cells across the grid. */
    private static final int GRID = 64;
    /** The light of a flash inside the cloud. */
    private static final float GLOW_R = 0.97f, GLOW_G = 0.97f, GLOW_B = 1f;
    /** The underside's shade where the cloud is thick, and where it thins out. */
    private static final float THICK = 0.72f, THIN = 0.92f;
    /** Blocks the underside rises where the cloud thins out, so the layer's edges curl up into it. */
    private static final float CURL = 6f;
    /**
     * The share of the radius over which the underside fades out at its rim, so the sheet never ends in a hard line
     * across the sky (Ian, 2026-12-11, bands low in the sky).
     */
    private static final float RIM = 0.35f;
    /** The shader discards fragments fainter than this: a cell this faint all round is left out. */
    private static final float FAINT = 0.1f;
    /** The grid's points, one frame's: height, red, green, blue, alpha (render thread only). */
    private static final float[] POINTS = new float[(GRID + 1) * (GRID + 1) * 5];

    private DeckMesh() {
    }

    /** Blocks between the grid points for a grid of {@code radius}. */
    static float cell(float radius) {
        return 2 * radius / GRID;
    }

    /** What the weather does to a point of the sea's top, into {@code out}: darkness and glow, 0 to 1; rise, blocks. */
    @FunctionalInterface
    interface Weather {
        void at(double x, double z, float[] out);
    }

    /** How much cloud the layer holds over a point, 0 to 1. */
    @FunctionalInterface
    interface Cover {
        float at(double x, double z);
    }

    /**
     * The Welkin's sea, relative to (ox, 0, oz): a grid of {@code radius} round that point at {@code y}, seen from
     * above, darkened, swollen and lit by the weather at each point, as opaque as {@code alpha}. The point stands on a
     * whole {@link #cell}, so the grid stays put in the world as the camera moves.
     */
    static void sea(VertexConsumer b, double ox, double oz, double drift, Vec3 c, float radius, int y, float alpha,
            Weather weather) {
        float cell = cell(radius);
        int n = GRID + 1;
        float[] w = new float[3];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                weather.at(ox - radius + i * cell, oz - radius + j * cell, w);
                float lit = 1 - w[0];
                set((i * n + j) * 5, y + w[2], lerp((float) c.x * lit, GLOW_R, w[1]),
                        lerp((float) c.y * lit, GLOW_G, w[1]), lerp((float) c.z * lit, GLOW_B, w[1]), alpha);
            }
        }
        quads(b, ox, oz, drift, radius, 1, false);
    }

    /**
     * The overworld's layer seen from below, relative to (ox, 0, oz): a grid of {@code radius} round that point at
     * {@code base}, as much cloud as {@code cover} says at each point, darker where it is thick and curling up where it
     * thins, faded by {@code alpha} and, over the last {@link #RIM} of the radius, to nothing at a circle round the
     * origin. Cells of open sky all round are left out.
     */
    static void underside(VertexConsumer b, double ox, double oz, double drift, Vec3 c, float radius, int base,
            float alpha, Cover cover) {
        float cell = cell(radius);
        int n = GRID + 1;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                float k = cover.at(ox - radius + i * cell, oz - radius + j * cell);
                float shade = lerp(THIN, THICK, k);
                set((i * n + j) * 5, base + CURL * (1 - k), (float) c.x * shade, (float) c.y * shade,
                        (float) c.z * shade, k * alpha * rim(i * cell - radius, j * cell - radius, radius));
            }
        }
        quads(b, ox, oz, drift, radius, -1, true);
    }

    /** 1 inside the rim, easing to 0 at {@code radius} from the origin and beyond. */
    static float rim(float x, float z, float radius) {
        float t = (radius - (float) Math.sqrt(x * x + z * z)) / (radius * RIM);
        if (t <= 0f) {
            return 0f;
        }
        if (t >= 1f) {
            return 1f;
        }
        return t * t * (3f - 2f * t);
    }

    private static void set(int k, float y, float r, float g, float bl, float a) {
        POINTS[k] = y;
        POINTS[k + 1] = r;
        POINTS[k + 2] = g;
        POINTS[k + 3] = bl;
        POINTS[k + 4] = a;
    }

    /** The grid's quads from {@link #POINTS}; with {@code skipFaint}, cells too faint at every corner are left out. */
    private static void quads(VertexConsumer b, double ox, double oz, double drift, float radius, int ny,
            boolean skipFaint) {
        float cell = cell(radius);
        int n = GRID + 1;
        float d = cell / CloudDeck.TILE;
        for (int i = 0; i < GRID; i++) {
            for (int j = 0; j < GRID; j++) {
                int k00 = (i * n + j) * 5;
                int k10 = ((i + 1) * n + j) * 5;
                int k11 = ((i + 1) * n + j + 1) * 5;
                int k01 = (i * n + j + 1) * 5;
                if (skipFaint && POINTS[k00 + 4] < FAINT && POINTS[k10 + 4] < FAINT
                        && POINTS[k11 + 4] < FAINT && POINTS[k01 + 4] < FAINT) {
                    continue;
                }
                float x0 = -radius + i * cell;
                float z0 = -radius + j * cell;
                float u0 = (float) ((ox + x0 + drift) / CloudDeck.TILE % 1024);
                float v0 = (float) ((oz + z0) / CloudDeck.TILE % 1024);
                point(b, x0, z0, u0, v0, k00, ny);
                point(b, x0 + cell, z0, u0 + d, v0, k10, ny);
                point(b, x0 + cell, z0 + cell, u0 + d, v0 + d, k11, ny);
                point(b, x0, z0 + cell, u0, v0 + d, k01, ny);
            }
        }
    }

    private static void point(VertexConsumer b, float x, float z, float u, float v, int k, int ny) {
        b.addVertex(x, POINTS[k], z).setUv(u, v)
                .setColor(POINTS[k + 1], POINTS[k + 2], POINTS[k + 3], POINTS[k + 4])
                .setNormal(0, ny, 0);
    }

    private static float lerp(float from, float to, float t) {
        return from + (to - from) * t;
    }
}
