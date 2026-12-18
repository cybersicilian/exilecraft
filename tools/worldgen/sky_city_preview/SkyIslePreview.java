package com.cybersicilian.exile_command.role.growth;

import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Dumps a sky settlement's isles, bridges and dock as voxels for tools/worldgen/sky_city_preview.py, from the real
 * {@link SkyCluster}, {@link SkyIsle}, {@link SkyRelief} and {@link SkyBridge}. The block choice and the jetty repeat SkyIslePiece and
 * SkyBridgePiece (which need the game's classes to compile); keep them in step. Codes: 1 top, 2 soil, 4 water, 10.. the
 * rock's bands, 20 deck, 21 rail, 22 mast, 23 lantern.
 *
 * <pre>java SkyIslePreview margin hall depth floor seed bands out.vox gardens form minX minZ maxX maxZ ...</pre>
 * {@code form} is a {@link SkyCluster.Form}'s name, or {@code -} for the seed's own. The file: x0, y0, z0, w, h, d,
 * n, the form's ordinal, the isle count, the reach (ints), n times dx, dy, dz (how far each building moved), then
 * w*h*d bytes, x outermost, z innermost. Prints how many bridges pass over an isle not their own.
 */
public final class SkyIslePreview {
    static final int JETTY = 14, LANDWARD = 3, HALF = 2, MAST = 7, HEAD = 44;

    public static void main(String[] a) throws Exception {
        int floor = Integer.parseInt(a[3]), bands = Integer.parseInt(a[5]);
        List<int[]> rects = new ArrayList<>();
        for (int i = 9; i + 3 < a.length; i += 4) {
            rects.add(new int[] {Integer.parseInt(a[i]), Integer.parseInt(a[i + 1]), Integer.parseInt(a[i + 2]), Integer.parseInt(a[i + 3])});
        }
        SkyCluster.Plan plan = (SkyCluster.plan(rects, Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2]), floor,
                Long.parseLong(a[4]), Integer.parseInt(a[7]), a[8].equals("-") ? null : SkyCluster.Form.valueOf(a[8]))).shaped(com.cybersicilian.exile_wilderness.world.wayworks.ReliefLand.of(Long.parseLong(a[4])));
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE, deep = 0, high = 0;
        for (SkyIsle i : plan.isles()) {
            high = Math.max(high, i.floor() - floor);
            minX = Math.min(minX, i.cx() - i.reachX() - JETTY - 1);
            maxX = Math.max(maxX, i.cx() + i.reachX() + JETTY + 1);
            minZ = Math.min(minZ, i.cz() - i.reachZ() - JETTY - 1);
            maxZ = Math.max(maxZ, i.cz() + i.reachZ() + JETTY + 1);
            deep = Math.max(deep, floor - (i.floor() - i.deepest()));
        }
        int x0 = minX, z0 = minZ, y0 = floor - deep - 1, w = maxX - minX + 1, d = maxZ - minZ + 1, h = deep + high + HEAD;
        byte[] g = new byte[w * h * d];
        int over = 0;
        for (SkyBridge b : plan.bridges()) {
            boolean crosses = false;
            for (SkyIsle i : plan.isles()) {
                boolean ends = i.on(b.x0(), b.z0()) || i.on(b.x1(), b.z1());
                if (!ends && b.cells().keySet().stream().anyMatch(k -> i.on(SkyBridge.x(k), SkyBridge.z(k)))) crosses = true;
            }
            if (crosses) over++;
        }
        System.out.println(plan.form() + ": " + plan.isles().size() + " isles, " + plan.bridges().size() + " bridges, reach "
                + plan.reach() + ", " + over + " over another isle");
        for (int n = 0; n < plan.isles().size(); n++) {
            SkyIsle isle = plan.isles().get(n);
            SkyRelief relief = plan.reliefs().get(n);
            int top = isle.floor() - 1;
            for (int x = isle.cx() - isle.reachX(); x <= isle.cx() + isle.reachX(); x++) {
                for (int z = isle.cz() - isle.reachZ(); z <= isle.cz() + isle.reachZ(); z++) {
                    int bottom = isle.bottom(x, z);
                    if (bottom == Integer.MAX_VALUE) continue;
                    int rise = relief.rise(isle, x, z), surface = top + rise;
                    boolean tarn = relief.tarn(rise);
                    for (int y = bottom; y <= surface; y++) {
                        int code = y == surface && relief.crag(rise) ? 10 + isle.band(x, y, z, bands) : y == surface && tarn ? 2
                                : y == surface ? 1 : y >= surface - SkyIsle.SOIL ? 2 : 10 + isle.band(x, y, z, bands);
                        g[((x - x0) * h + (y - y0)) * d + (z - z0)] = (byte) code;
                    }
                    for (int y = surface + 1; tarn && y <= top; y++) g[((x - x0) * h + (y - y0)) * d + (z - z0)] = 4;
                }
            }
        }
        for (SkyBridge b : plan.bridges()) {   // the bridges after the isles, as the pieces go
            b.cells().forEach((key, cell) -> {
                int at = ((SkyBridge.x(key) - x0) * h + (cell.y() - y0)) * d + (SkyBridge.z(key) - z0);
                g[at] = 20;
                if (cell.rail()) g[at + d] = 21;
            });
        }
        for (int i = 0; i < plan.isles().size(); i++) {   // the flyers' works, as SkyIslePiece lays them
            List<SkyWorks.Cell> works = new ArrayList<>();
            if (plan.ledges().get(i) >= 0) works.addAll(SkyWorks.ledge(plan.isles().get(i), plan.ledges().get(i)));
            if (plan.roost() == i) works.addAll(SkyWorks.roost(plan.isles().get(i)));
            for (SkyWorks.Cell c : works) {
                g[((c.x() - x0) * h + (c.y() - y0)) * d + (c.z() - z0)] = (byte) switch (c.kind()) {
                    case PLANKS -> 20;
                    case FENCE -> 21;
                    case POST -> 22;
                    case LANTERN -> 23;
                };
            }
        }
        SkyIsle isle = plan.isles().get(plan.dock());
        int[][] steps = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};   // south, west, north, east: Direction.from2DDataValue
        int sx = steps[plan.side()][0], sz = steps[plan.side()][1], rim = isle.rim(sx, sz), top = isle.floor() - 1;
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
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(a[6]))) {
            for (int v : new int[] {x0, y0, z0, w, h, d, plan.parts().size(), plan.form().ordinal(), plan.isles().size(), plan.reach()}) out.writeInt(v);
            for (SkyCluster.Part p : plan.parts()) {
                out.writeInt(p.dx());
                out.writeInt(p.dy());
                out.writeInt(p.dz());
            }
            out.write(g);
        }
    }
}
