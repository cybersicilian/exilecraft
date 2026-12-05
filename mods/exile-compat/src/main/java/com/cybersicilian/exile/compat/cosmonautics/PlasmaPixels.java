package com.cybersicilian.exile.compat.cosmonautics;

/**
 * Create Cosmonautics' star plasma (the sun's 64x64 surface texture, {@code SkyHandler.ensureStarPlasmaTexture} in
 * cosmonautics 26.08.307) as a pure function of the game time, so it can be drawn off the render thread
 * ({@link StarPlasma}). Same picture, pixel for pixel: Ken Perlin's reference improved noise (public domain) with the
 * mod's fbm octaves, domain warp, torus mapping, 12 flat bands and palette. The torus coordinates, which never change,
 * are worked out once. No game classes, so it runs on any thread.
 */
public final class PlasmaPixels {
    /** Width and height of the texture. */
    public static final int SIZE = 64;

    private static final int[] PERM = new int[512];
    private static final double[] X = new double[SIZE * SIZE];
    private static final double[] Y = new double[SIZE * SIZE];
    private static final double[] Z = new double[SIZE * SIZE];

    static {
        int[] reference = {151, 160, 137, 91, 90, 15, 131, 13, 201, 95, 96, 53, 194, 233, 7, 225, 140, 36, 103, 30, 69,
            142, 8, 99, 37, 240, 21, 10, 23, 190, 6, 148, 247, 120, 234, 75, 0, 26, 197, 62, 94, 252, 219, 203, 117, 35,
            11, 32, 57, 177, 33, 88, 237, 149, 56, 87, 174, 20, 125, 136, 171, 168, 68, 175, 74, 165, 71, 134, 139, 48,
            27, 166, 77, 146, 158, 231, 83, 111, 229, 122, 60, 211, 133, 230, 220, 105, 92, 41, 55, 46, 245, 40, 244,
            102, 143, 54, 65, 25, 63, 161, 1, 216, 80, 73, 209, 76, 132, 187, 208, 89, 18, 169, 200, 196, 135, 130, 116,
            188, 159, 86, 164, 100, 109, 198, 173, 186, 3, 64, 52, 217, 226, 250, 124, 123, 5, 202, 38, 147, 118, 126,
            255, 82, 85, 212, 207, 206, 59, 227, 47, 16, 58, 17, 182, 189, 28, 42, 223, 183, 170, 213, 119, 248, 152, 2,
            44, 154, 163, 70, 221, 153, 101, 155, 167, 43, 172, 9, 129, 22, 39, 253, 19, 98, 108, 110, 79, 113, 224,
            232, 178, 185, 112, 104, 218, 246, 97, 228, 251, 34, 242, 193, 238, 210, 144, 12, 191, 179, 162, 241, 81,
            51, 145, 235, 249, 14, 239, 107, 49, 192, 214, 31, 181, 199, 106, 157, 184, 84, 204, 176, 115, 121, 50, 45,
            127, 4, 150, 254, 138, 236, 205, 93, 222, 114, 67, 29, 24, 72, 243, 141, 128, 195, 78, 66, 215, 61, 156,
            180};
        for (int i = 0; i < 256; i++) {
            PERM[256 + i] = PERM[i] = reference[i];
        }
        double scale = 1.8;
        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < SIZE; y++) {
                double angleX = (double) ((float) x / (float) SIZE) * 2.0 * Math.PI;
                double angleY = (double) ((float) y / (float) SIZE) * 2.0 * Math.PI;
                double ring = 1.0 + 0.5 * Math.cos(angleY);
                int i = y * SIZE + x;
                X[i] = ring * Math.cos(angleX) * scale;
                Y[i] = ring * Math.sin(angleX) * scale;
                Z[i] = 0.5 * Math.sin(angleY) * scale;
            }
        }
    }

    private PlasmaPixels() {
    }

    /** The texture at a game time, row by row ({@code y * SIZE + x}), each pixel in NativeImage's ABGR order. */
    public static int[] draw(long gameTime) {
        double t = (double) (gameTime % 10000L) * 0.05;
        int[] pixels = new int[SIZE * SIZE];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = colour(warped(X[i], Y[i], Z[i] + t));
        }
        return pixels;
    }

    /** One pixel's colour from its noise value: 12 flat bands from dark red through orange to white. */
    static int colour(double value) {
        float plasma = (float) ((value + 1.0) * 0.5);
        plasma = (float) Math.floor((double) (plasma * 12.0F)) / 12.0F;
        int r;
        int g;
        int b;
        if (plasma < 0.15F) {
            float p = plasma / 0.15F;
            r = (int) (95.0F + p * 60.0F);
            g = (int) (2.0F + p * 8.0F);
            b = (int) (p * 2.0F);
        } else if (plasma < 0.4F) {
            float p = (plasma - 0.15F) / 0.25F;
            r = 155 + (int) (p * 100.0F);
            g = 10 + (int) (p * 90.0F);
            b = 0;
        } else if (plasma < 0.7F) {
            float p = (plasma - 0.4F) / 0.3F;
            r = 255;
            g = 100 + (int) (p * 120.0F);
            b = (int) (p * 20.0F);
        } else if (plasma < 0.9F) {
            float p = (plasma - 0.7F) / 0.2F;
            r = 255;
            g = 220 + (int) (p * 35.0F);
            b = 20 + (int) (p * 180.0F);
        } else {
            float p = (plasma - 0.9F) / 0.1F;
            r = 255;
            g = 255;
            b = 200 + (int) (p * 55.0F);
        }
        r = Math.min(255, Math.max(0, r));
        g = Math.min(255, Math.max(0, g));
        b = Math.min(255, Math.max(0, b));
        return 0xFF000000 | b << 16 | g << 8 | r;
    }

    static double warped(double x, double y, double z) {
        double qx = fbm(x, y, z, 3);
        double qy = fbm(x + 5.2, y + 1.3, z + 2.8, 3);
        double qz = fbm(x + 1.8, y + 6.7, z + 1.1, 3);
        double rx = fbm(x + 4.0 * qx + 1.7, y + 4.0 * qy + 9.2, z + 4.0 * qz + 0.15, 3);
        double ry = fbm(x + 4.0 * qx + 8.3, y + 4.0 * qy + 2.8, z + 4.0 * qz + 1.26, 3);
        double rz = fbm(x + 4.0 * qx + 2.1, y + 4.0 * qy + 5.9, z + 4.0 * qz + 4.3, 3);
        return fbm(x + 4.0 * rx, y + 4.0 * ry, z + 4.0 * rz, 4);
    }

    private static double fbm(double x, double y, double z, int octaves) {
        double total = 0.0;
        double amplitude = 1.0;
        double frequency = 1.0;
        double max = 0.0;
        for (int i = 0; i < octaves; i++) {
            total += amplitude * noise(x * frequency, y * frequency, z * frequency);
            max += amplitude;
            amplitude *= 0.5;
            frequency *= 2.0;
        }
        return total / max;
    }

    private static double noise(double x, double y, double z) {
        int cx = (int) Math.floor(x) & 0xFF;
        int cy = (int) Math.floor(y) & 0xFF;
        int cz = (int) Math.floor(z) & 0xFF;
        x -= Math.floor(x);
        y -= Math.floor(y);
        z -= Math.floor(z);
        double u = fade(x);
        double v = fade(y);
        double w = fade(z);
        int a = PERM[cx] + cy;
        int aa = PERM[a] + cz;
        int ab = PERM[a + 1] + cz;
        int b = PERM[cx + 1] + cy;
        int ba = PERM[b] + cz;
        int bb = PERM[b + 1] + cz;
        return lerp(w,
                lerp(v, lerp(u, grad(PERM[aa], x, y, z), grad(PERM[ba], x - 1.0, y, z)),
                        lerp(u, grad(PERM[ab], x, y - 1.0, z), grad(PERM[bb], x - 1.0, y - 1.0, z))),
                lerp(v, lerp(u, grad(PERM[aa + 1], x, y, z - 1.0), grad(PERM[ba + 1], x - 1.0, y, z - 1.0)),
                        lerp(u, grad(PERM[ab + 1], x, y - 1.0, z - 1.0), grad(PERM[bb + 1], x - 1.0, y - 1.0, z - 1.0))));
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
    }

    private static double lerp(double t, double a, double b) {
        return a + t * (b - a);
    }

    private static double grad(int hash, double x, double y, double z) {
        int h = hash & 15;
        double u = h < 8 ? x : y;
        double v = h < 4 ? y : (h != 12 && h != 14 ? z : x);
        return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
    }
}
