package com.cybersicilian.exile_wilderness.world.island;

import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.util.Random;

/**
 * Draws one floating island into a voxel file without Minecraft, from the real {@link IslandShape}
 * (tools/worldgen/island_preview.py compiles the two together and renders the file). The blocks follow
 * {@code SkyIslandPiece} and the choices follow {@code IslandPlan.draw}, simplified: keep them in step when either
 * changes how it uses the shape.
 *
 * <p>Arguments: seed, radius, depth (share of the radius), kind (island, lake or minor), output file. Codes: 0 air,
 * 1 top, 2 soil, 3 stone, 4 water, 5 bed, 6 brick, 7 copper, 8 andesite, 9 tuff, 10 roots, 11 vine, 12 oxidized copper,
 * 13 grate, 14 wood, 18 glow berries.
 */
public final class IslandPreview {
    private static final int[] STRATA = {3, 3, 8, 3, 3, 9};
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    public static void main(String[] a) throws Exception {
        long seed = Long.parseLong(a[0]);
        int radius = Integer.parseInt(a[1]);
        float share = Float.parseFloat(a[2]);
        String kind = a[3];
        Random rnd = new Random(seed);
        int depth = Math.max(3, Math.round(radius * share));
        IslandShape base = new IslandShape(rnd.nextLong(), radius, depth);
        boolean skyLake = kind.equals("lake");
        IslandShape.Lake lake = null;
        if (skyLake || kind.equals("island") && rnd.nextFloat() < 0.4f) {
            int r = Math.max(2, Math.round(radius * (skyLake ? 0.42f + rnd.nextFloat() * 0.16f : 0.14f + rnd.nextFloat() * 0.1f)));
            double ang = rnd.nextDouble() * Math.PI * 2;
            double off = radius * (skyLake ? 0.08 : 0.4) * rnd.nextDouble();
            int cx = (int) Math.round(Math.cos(ang) * off);
            int cz = (int) Math.round(Math.sin(ang) * off);
            while (r >= 2 && !IslandShape.Lake.fits(base, cx, cz, r)) {
                r--;
            }
            if (r >= 2) {
                lake = new IslandShape.Lake(cx, cz, r, skyLake ? 4 + rnd.nextInt(3) : 2 + rnd.nextInt(2),
                        Math.floorMod((int) Math.round(Math.toDegrees(ang)), 360));
            }
        }
        IslandShape.Pad pad = kind.equals("island") ? pad(base.with(lake, null), lake, radius, rnd) : null;
        IslandShape s = base.with(lake, pad);
        int e = s.extent() + 30;
        int y0 = s.maxBelow() + 25;
        byte[][][] g = new byte[2 * e + 1][s.maxBelow() + s.maxAbove() + 50][2 * e + 1];
        draw(g, s, e, y0, e);
        int islets = kind.equals("minor") ? 0 : rnd.nextInt(skyLake ? 3 : 4);
        for (int i = 0; i < islets; i++) {
            int r = 3 + rnd.nextInt(Math.max(1, radius / 5));
            double an = rnd.nextDouble() * Math.PI * 2;
            double d = s.rim(an) + r + 2 + rnd.nextInt(10);
            int dy = rnd.nextInt(19) - 14;
            IslandShape is = new IslandShape(rnd.nextLong(), r, Math.max(3, Math.round(r * Math.max(1.2f, share * 1.6f))));
            draw(g, is, e + (int) Math.round(Math.cos(an) * d), y0 + dy, e + (int) Math.round(Math.sin(an) * d));
        }
        for (int dx = -s.extent(); dx <= s.extent(); dx++) {
            for (int dz = -s.extent(); dz <= s.extent(); dz++) {
                if (s.lip(dx, dz)) {
                    for (int[] d : SIDES) {
                        if (!s.inside(dx + d[0], dz + d[1])) {
                            for (int y = 0; y > -30; y--) {
                                set(g, e + dx + d[0], y0 + y, e + dz + d[1], 4);
                            }
                        }
                    }
                }
            }
        }
        if (pad != null) {
            aerie(g, e + pad.cx(), y0 + s.padTop(), e + pad.cz());
        }
        try (DataOutputStream o = new DataOutputStream(new FileOutputStream(a[4]))) {
            o.writeInt(g.length);
            o.writeInt(g[0].length);
            o.writeInt(g[0][0].length);
            for (byte[][] plane : g) {
                for (byte[] row : plane) {
                    o.write(row);
                }
            }
        }
    }

    /** The aerie's pad, as IslandPlan.hut picks it: away from the lake, inside the rim, clear of water. */
    private static IslandShape.Pad pad(IslandShape wet, IslandShape.Lake lake, int radius, Random rnd) {
        double away = lake == null ? rnd.nextDouble() * Math.PI * 2 : Math.atan2(-lake.cz(), -lake.cx());
        int reach = 5 + IslandShape.Pad.BLEND;
        for (double share : new double[] {0.35, 0.25, 0.15, 0}) {
            int hx = (int) Math.round(Math.cos(away) * radius * share);
            int hz = (int) Math.round(Math.sin(away) * radius * share);
            boolean ok = true;
            for (int x = hx - reach; x <= hx + reach && ok; x++) {
                for (int z = hz - reach; z <= hz + reach && ok; z++) {
                    ok = wet.reach(x, z) < 0.85 && wet.water(x, z) == 0;
                }
            }
            if (ok) {
                return new IslandShape.Pad(hx, hz, 5);
            }
        }
        return null;
    }

    private static void draw(byte[][][] g, IslandShape s, int cx, int cy, int cz) {
        int e = s.extent();
        for (int dx = -e; dx <= e; dx++) {
            for (int dz = -e; dz <= e; dz++) {
                if (s.inside(dx, dz)) {
                    column(g, s, cx, cy, cz, dx, dz);
                } else {
                    vine(g, s, cx, cy, cz, dx, dz);
                }
            }
        }
    }

    private static void column(byte[][][] g, IslandShape s, int cx, int cy, int cz, int dx, int dz) {
        int w = s.water(dx, dz);
        int top = s.top(dx, dz);
        int below = Math.max(s.bottom(dx, dz), w + 2);
        int rock = top - 1 - s.soil(dx, dz);
        for (int dy = -below; dy <= top; dy++) {
            int c;
            if (w > 0 && dy > -w) {
                c = 4;
            } else if (w > 0 && dy == -w) {
                c = 5;
            } else if (dy == top) {
                c = 1;
            } else if (dy > rock) {
                c = dy == -below ? 10 : 2;
            } else {
                c = STRATA[Math.floorMod(s.stratum(dx, dy, dz), STRATA.length)];
            }
            set(g, cx + dx, cy + dy, cz + dz, c);
        }
        if (-below > rock) {
            if (s.roots(dx, dz)) {
                set(g, cx + dx, cy - below - 1, cz + dz, 10);
            }
            return;
        }
        int length = s.glowVine(dx, dz);
        for (int i = 1; i <= length; i++) {
            set(g, cx + dx, cy - below - i, cz + dz, i % 3 == 0 ? 18 : 11);
        }
    }

    private static void vine(byte[][][] g, IslandShape s, int cx, int cy, int cz, int dx, int dz) {
        int length = s.vine(dx, dz);
        int start = Integer.MAX_VALUE;
        for (int[] d : SIDES) {
            if (length > 0 && s.inside(dx + d[0], dz + d[1]) && s.water(dx + d[0], dz + d[1]) == 0) {
                start = Math.min(start, s.top(dx + d[0], dz + d[1]));
            }
        }
        for (int dy = start; start != Integer.MAX_VALUE && dy > start - length; dy--) {
            boolean held = false;
            for (int[] d : SIDES) {
                int nx = dx + d[0];
                int nz = dz + d[1];
                held |= s.inside(nx, nz) && s.water(nx, nz) == 0 && dy <= s.top(nx, nz) && dy >= -s.bottom(nx, nz);
            }
            if (!held) {
                return;
            }
            if (get(g, cx + dx, cy + dy, cz + dz) == 0) {
                set(g, cx + dx, cy + dy, cz + dz, 11);
            }
        }
    }

    private static int get(byte[][][] g, int x, int y, int z) {
        boolean in = x >= 0 && y >= 0 && z >= 0 && x < g.length && y < g[0].length && z < g[0][0].length;
        return in ? g[x][y][z] : -1;
    }

    /**
     * The aerie's mass as Aerie builds it, door to +z: the brick hall with copper corners and grate windows under its
     * hipped roof, the lookout tower behind it with its deck, railing and own little roof, the rod on top.
     */
    private static void aerie(byte[][][] g, int hx, int fy, int hz) {
        int tz = -4;
        for (int x = -4; x <= 4; x++) {
            for (int z = -6; z <= 5; z++) {
                for (int y = 1; y <= 16; y++) {
                    set(g, hx + x, fy + y, hz + z, 0);
                }
                boolean tower = Math.abs(x) <= 1 && z >= tz - 1 && z <= tz + 1;
                int ring = Math.max(Math.abs(x), Math.abs(z));
                if (ring <= 3 || tower) {
                    set(g, hx + x, fy, hz + z, 6);
                }
                if (ring <= 3) {
                    set(g, hx + x, fy + 5, hz + z, 7);
                }
                if (ring == 3) {
                    for (int y = 1; y <= 4; y++) {
                        boolean corner = Math.abs(x) == 3 && Math.abs(z) == 3;
                        boolean window = (y == 2 || y == 3) && (Math.abs(x) == 3 ? Math.abs(z) == 1 : Math.abs(x) == 2);
                        set(g, hx + x, fy + y, hz + z, x == 0 && y <= 2 ? (z > 0 ? 14 : 0) : corner ? 7 : window ? 13 : 6);
                    }
                }
                if (ring <= 4 && !tower) {
                    boolean outer = ring >= 3;
                    set(g, hx + x, fy + (ring == 4 ? 5 : 9 - ring), hz + z, outer ? 7 : 12);
                }
            }
        }
        set(g, hx, fy + 9, hz, 12);
        for (int x = -1; x <= 1; x++) {
            for (int z = tz - 1; z <= tz + 1; z++) {
                for (int y = 1; y <= 9; y++) {
                    int c;
                    if (x == 0 && z == tz) {
                        c = 14;
                    } else if (x == 0 && z == tz + 1 && y <= 2) {
                        c = 0;
                    } else if (Math.abs(x) == 1 && z != tz) {
                        c = 7;
                    } else {
                        c = (y == 4 || y == 7) && !(x == 0 && z == tz + 1) ? 13 : 6;
                    }
                    set(g, hx + x, fy + y, hz + z, c);
                }
            }
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = tz - 2; z <= tz + 2; z++) {
                int ring = Math.max(Math.abs(x), Math.abs(z - tz));
                set(g, hx + x, fy + 10, hz + z, ring == 0 ? 14 : ring == 1 ? 7 : 6);
                if (ring == 2) {
                    set(g, hx + x, fy + 11, hz + z, 13);
                    if (Math.abs(x) == 2 && Math.abs(z - tz) == 2) {
                        set(g, hx + x, fy + 12, hz + z, 13);
                    }
                    set(g, hx + x, fy + 13, hz + z, 7);
                } else if (ring == 1) {
                    set(g, hx + x, fy + 14, hz + z, 12);
                }
            }
        }
        set(g, hx, fy + 15, hz + tz, 12);
        set(g, hx, fy + 16, hz + tz, 7);
    }

    private static void set(byte[][][] g, int x, int y, int z, int c) {
        if (x >= 0 && y >= 0 && z >= 0 && x < g.length && y < g[0].length && z < g[0][0].length) {
            g[x][y][z] = (byte) c;
        }
    }
}
