package com.cybersicilian.exile_wilderness.client.sky;

import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * The cloud deck's geometry, relative to an origin near the camera ({@link DeckBuffer} keeps it on the GPU): the
 * overworld's blocky banks (a box per chunk, sides only where the bank ends, shaded like vanilla's clouds) and the
 * Welkin's sea (a grid on whole cells round the camera, fine enough for per-vertex fog and for the weather's dark swells
 * and flashes, {@link SeaWeather}).
 */
final class DeckMesh {
    private static final float BOTTOM = 0.7f;
    private static final float SIDE_X = 0.9f;
    private static final float SIDE_Z = 0.8f;
    /** Cells across the Welkin's sea grid. */
    private static final int GRID = 64;
    /** The light of a flash inside the cloud. */
    private static final float GLOW_R = 0.97f, GLOW_G = 0.97f, GLOW_B = 1f;
    /** The sea's grid points, one frame's: height, then red, green, blue (render thread only). */
    private static final float[] POINTS = new float[(GRID + 1) * (GRID + 1) * 4];

    private DeckMesh() {
    }

    /** Blocks between the Welkin's sea grid points for a sea of {@code radius}. */
    static float cell(float radius) {
        return 2 * radius / GRID;
    }

    /**
     * The overworld's banks, relative to (ox, 0, oz): one box per chunk under cloud, from {@code base} to {@code top};
     * the tops only when they can be seen ({@code tops}: the camera is above them).
     */
    static void banks(VertexConsumer b, double ox, double oz, double drift, Vec3 c, LongSet cells, int base, int top,
            boolean tops) {
        float y0 = base;
        float y1 = top;
        cells.forEach((long key) -> {
            int cx = ChunkPos.getX(key);
            int cz = ChunkPos.getZ(key);
            float x0 = (float) ((cx << 4) - ox);
            float z0 = (float) ((cz << 4) - oz);
            float x1 = x0 + 16;
            float z1 = z0 + 16;
            double wx = cx << 4;
            double wz = cz << 4;
            // underside and top
            quadY(b, x0, z0, x1, z1, y0, wx, wz, drift, c, BOTTOM, -1);
            if (tops) {
                quadY(b, x0, z0, x1, z1, y1, wx, wz, drift, c, 1f, 1);
            }
            if (!cells.contains(ChunkPos.asLong(cx - 1, cz))) {
                quadX(b, x0, z0, z1, y0, y1, wz, base, c, SIDE_X, -1);
            }
            if (!cells.contains(ChunkPos.asLong(cx + 1, cz))) {
                quadX(b, x1, z0, z1, y0, y1, wz, base, c, SIDE_X, 1);
            }
            if (!cells.contains(ChunkPos.asLong(cx, cz - 1))) {
                quadZ(b, z0, x0, x1, y0, y1, wx, base, c, SIDE_Z, -1);
            }
            if (!cells.contains(ChunkPos.asLong(cx, cz + 1))) {
                quadZ(b, z1, x0, x1, y0, y1, wx, base, c, SIDE_Z, 1);
            }
        });
    }

    /** What the weather does to a point of the sea's top, into {@code out}: darkness and flash glow, 0 to 1; rise, blocks. */
    @FunctionalInterface
    interface Weather {
        void at(double x, double z, float[] out);
    }

    /**
     * The Welkin's sea, relative to (ox, 0, oz): a square grid of {@code radius} round that point at {@code y}, seen
     * from above, darkened, swollen and lit by the weather at each point of the grid. The point stands on a whole
     * {@link #cell}, so the grid stays put in the world as the camera moves.
     */
    static void sea(VertexConsumer b, double ox, double oz, double drift, Vec3 c, float radius, int y, Weather weather) {
        float yy = y;
        float cell = cell(radius);
        int n = GRID + 1;
        float[] w = new float[3];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                weather.at(ox - radius + i * cell, oz - radius + j * cell, w);
                int k = (i * n + j) * 4;
                float lit = 1 - w[0];
                POINTS[k] = yy + w[2];
                POINTS[k + 1] = lerp((float) c.x * lit, GLOW_R, w[1]);
                POINTS[k + 2] = lerp((float) c.y * lit, GLOW_G, w[1]);
                POINTS[k + 3] = lerp((float) c.z * lit, GLOW_B, w[1]);
            }
        }
        for (int i = 0; i < GRID; i++) {
            for (int j = 0; j < GRID; j++) {
                float x0 = -radius + i * cell;
                float z0 = -radius + j * cell;
                float u0 = (float) ((ox + x0 + drift) / CloudDeck.TILE % 1024);
                float v0 = (float) ((oz + z0) / CloudDeck.TILE % 1024);
                float d = cell / CloudDeck.TILE;
                point(b, x0, z0, u0, v0, (i * n + j) * 4);
                point(b, x0 + cell, z0, u0 + d, v0, ((i + 1) * n + j) * 4);
                point(b, x0 + cell, z0 + cell, u0 + d, v0 + d, ((i + 1) * n + j + 1) * 4);
                point(b, x0, z0 + cell, u0, v0 + d, (i * n + j + 1) * 4);
            }
        }
    }

    private static void point(VertexConsumer b, float x, float z, float u, float v, int k) {
        b.addVertex(x, POINTS[k], z).setUv(u, v).setColor(POINTS[k + 1], POINTS[k + 2], POINTS[k + 3], 1f).setNormal(0, 1, 0);
    }

    private static float lerp(float from, float to, float t) {
        return from + (to - from) * t;
    }

    private static void quadY(VertexConsumer b, float x0, float z0, float x1, float z1, float y, double wx, double wz,
            double drift, Vec3 c, float shade, int ny) {
        float u0 = (float) ((wx + drift) / CloudDeck.TILE % 1024);
        float v0 = (float) (wz / CloudDeck.TILE % 1024);
        float du = (x1 - x0) / CloudDeck.TILE;
        float dv = (z1 - z0) / CloudDeck.TILE;
        vertex(b, x0, y, z0, u0, v0, c, shade, 0, ny, 0);
        vertex(b, x1, y, z0, u0 + du, v0, c, shade, 0, ny, 0);
        vertex(b, x1, y, z1, u0 + du, v0 + dv, c, shade, 0, ny, 0);
        vertex(b, x0, y, z1, u0, v0 + dv, c, shade, 0, ny, 0);
    }

    private static void quadX(VertexConsumer b, float x, float z0, float z1, float y0, float y1, double wz, int base,
            Vec3 c, float shade, int nx) {
        float u0 = (float) (wz / CloudDeck.TILE % 1024);
        float du = (z1 - z0) / CloudDeck.TILE;
        float v0 = (float) (base / CloudDeck.TILE);
        float dv = (y1 - y0) / CloudDeck.TILE;
        vertex(b, x, y0, z0, u0, v0, c, shade, nx, 0, 0);
        vertex(b, x, y0, z1, u0 + du, v0, c, shade, nx, 0, 0);
        vertex(b, x, y1, z1, u0 + du, v0 + dv, c, shade, nx, 0, 0);
        vertex(b, x, y1, z0, u0, v0 + dv, c, shade, nx, 0, 0);
    }

    private static void quadZ(VertexConsumer b, float z, float x0, float x1, float y0, float y1, double wx, int base,
            Vec3 c, float shade, int nz) {
        float u0 = (float) (wx / CloudDeck.TILE % 1024);
        float du = (x1 - x0) / CloudDeck.TILE;
        float v0 = (float) (base / CloudDeck.TILE);
        float dv = (y1 - y0) / CloudDeck.TILE;
        vertex(b, x0, y0, z, u0, v0, c, shade, 0, 0, nz);
        vertex(b, x1, y0, z, u0 + du, v0, c, shade, 0, 0, nz);
        vertex(b, x1, y1, z, u0 + du, v0 + dv, c, shade, 0, 0, nz);
        vertex(b, x0, y1, z, u0, v0 + dv, c, shade, 0, 0, nz);
    }

    private static void vertex(VertexConsumer b, float x, float y, float z, float u, float v, Vec3 c, float shade,
            float nx, float ny, float nz) {
        b.addVertex(x, y, z).setUv(u, v)
                .setColor((float) c.x * shade, (float) c.y * shade, (float) c.z * shade, 1f)
                .setNormal(nx, ny, nz);
    }
}
