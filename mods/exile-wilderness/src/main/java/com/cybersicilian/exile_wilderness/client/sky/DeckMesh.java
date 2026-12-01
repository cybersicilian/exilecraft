package com.cybersicilian.exile_wilderness.client.sky;

import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * The cloud deck's geometry, camera-relative: the overworld's blocky banks (a box per chunk, sides only where the bank
 * ends, shaded like vanilla's clouds) and the Welkin's sea (a grid round the camera, fine enough for per-vertex fog).
 */
final class DeckMesh {
    private static final float BOTTOM = 0.7f;
    private static final float SIDE_X = 0.9f;
    private static final float SIDE_Z = 0.8f;
    /** Cells across the Welkin's sea grid. */
    private static final int GRID = 48;

    private DeckMesh() {
    }

    /** The overworld's banks: one box per chunk under cloud, from {@code base} to {@code top}. */
    static void banks(VertexConsumer b, Vec3 cam, double drift, Vec3 c, LongSet cells, int base, int top) {
        float y0 = (float) (base - cam.y);
        float y1 = (float) (top - cam.y);
        cells.forEach((long key) -> {
            int cx = ChunkPos.getX(key);
            int cz = ChunkPos.getZ(key);
            float x0 = (float) ((cx << 4) - cam.x);
            float z0 = (float) ((cz << 4) - cam.z);
            float x1 = x0 + 16;
            float z1 = z0 + 16;
            double wx = cx << 4;
            double wz = cz << 4;
            // underside and top
            quadY(b, x0, z0, x1, z1, y0, wx, wz, drift, c, BOTTOM, -1);
            quadY(b, x0, z0, x1, z1, y1, wx, wz, drift, c, 1f, 1);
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

    /** The Welkin's sea: a square grid of {@code radius} round the camera at {@code y}, seen from above. */
    static void sea(VertexConsumer b, Vec3 cam, double drift, Vec3 c, float radius, int y) {
        float yy = (float) (y - cam.y);
        float cell = 2 * radius / GRID;
        for (int i = 0; i < GRID; i++) {
            for (int j = 0; j < GRID; j++) {
                float x0 = -radius + i * cell;
                float z0 = -radius + j * cell;
                quadY(b, x0, z0, x0 + cell, z0 + cell, yy, cam.x + x0, cam.z + z0, drift, c, 1f, 1);
            }
        }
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
