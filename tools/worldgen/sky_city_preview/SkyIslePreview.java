package com.cybersicilian.exile_command.role.growth;

import java.io.DataOutputStream;
import java.io.FileOutputStream;

/**
 * Dumps a sky settlement's isle and dock as voxels for tools/worldgen/sky_city_preview.py, from the real
 * {@link SkyIsle}. The block choice and the jetty repeat SkyIslePiece (which needs the game's classes to compile);
 * keep the two in step. Codes: 1 top, 2 soil, 10.. the rock's bands, 20 deck, 21 rail, 22 mast, 23 lantern.
 *
 * <pre>java SkyIslePreview minX minZ maxX maxZ margin least floor depth seed bands out.vox</pre>
 * The file: cx, cz, a, b, x0, y0, z0, w, h, d (ints), then w*h*d bytes, x outermost, z innermost.
 */
public final class SkyIslePreview {
    static final int JETTY = 14, LANDWARD = 3, HALF = 2, MAST = 7, HEAD = 40;

    public static void main(String[] a) throws Exception {
        int floor = Integer.parseInt(a[6]), bands = Integer.parseInt(a[9]);
        long seed = Long.parseLong(a[8]);
        SkyIsle isle = SkyIsle.fit(Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]),
                Integer.parseInt(a[4]), Integer.parseInt(a[5]), floor, Integer.parseInt(a[7]), seed);
        int rx = isle.reachX() + JETTY + 1, rz = isle.reachZ() + JETTY + 1;
        int x0 = isle.cx() - rx, z0 = isle.cz() - rz, y0 = floor - isle.deepest();
        int w = 2 * rx + 1, d = 2 * rz + 1, h = isle.deepest() + HEAD;
        byte[] g = new byte[w * h * d];
        int top = floor - 1;
        for (int x = x0; x < x0 + w; x++) {
            for (int z = z0; z < z0 + d; z++) {
                int bottom = isle.bottom(x, z);
                if (bottom == Integer.MAX_VALUE) continue;
                for (int y = bottom; y <= top; y++) {
                    int code = y == top ? 1 : y >= top - SkyIsle.SOIL ? 2 : 10 + isle.band(x, y, z, bands);
                    g[((x - x0) * h + (y - y0)) * d + (z - z0)] = (byte) code;
                }
            }
        }
        int side = (int) (seed >>> 32 & 3);
        int[][] steps = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};   // south, west, north, east: Direction.from2DDataValue
        int sx = steps[side][0], sz = steps[side][1], rim = isle.rim(sx, sz);
        for (int dd = rim - LANDWARD; dd <= rim + JETTY; dd++) {
            for (int wd = -HALF; wd <= HALF; wd++) {
                int x = isle.cx() + sx * dd - sz * wd, z = isle.cz() + sz * dd + sx * wd;
                boolean ground = isle.on(x, z), end = dd == rim + JETTY;
                int at = ((x - x0) * h + (top - y0)) * d + (z - z0);
                if (!ground) g[at] = 20;
                if (!ground && (Math.abs(wd) == HALF || end) && !(end && wd == 0)) g[at + d] = 21;
                if (end && wd == 0) {
                    for (int y = 1; y <= MAST; y++) g[at + y * d] = 22;
                    g[at + (MAST + 1) * d] = 23;
                }
            }
        }
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(a[10]))) {
            for (int v : new int[] {isle.cx(), isle.cz(), isle.a(), isle.b(), x0, y0, z0, w, h, d}) out.writeInt(v);
            out.write(g);
        }
    }
}
