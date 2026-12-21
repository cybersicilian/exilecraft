package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.drainage.DrainageGrid;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pure geometry and data extraction for the in-game fantasy atlas's bundle-driven overlays (#3207), porting the rules
 * of {@code tools/fantasy-map/lib/rivers.mjs} and {@code web/js/{paint,lines,marks}.js} to Java with no Minecraft
 * rendering types so unit tests run headless:
 * <ul>
 *   <li><b>Rivers by width</b> ({@link #extractStreams}): walks {@link DrainagePlan} from headwaters downstream to
 *   confluences, lakes or the sea, classifies width 1..6 by log2 catchment, and simplifies with Douglas-Peucker while
 *   keeping every width-class change.</li>
 *   <li><b>Dotted region borders</b> ({@link BorderGrid}): a compact grid of local region ids over the view window;
 *   adjacent cells holding different non-zero ids mark a dotted rubric border.</li>
 *   <li><b>Annal roads</b> ({@link RoadLine}): flat {@code [x, z, ...]} polylines (dashed for roads, dotted for trails
 *   and sea lanes), simplified for the wire.</li>
 *   <li><b>Annal seats &amp; delves</b> ({@link SeatMark}): living settlements sized by population (city/town/village/
 *   hamlet), fallen seats (delves), shrines and watchtowers.</li>
 * </ul>
 */
public final class FantasyPlate {
    private static final double LOG2 = Math.log(2.0);
    /** Max cells per side of a region-border grid (48x48 = 2304 bytes). */
    public static final int MAX_BORDER_SIDE = 48;

    private FantasyPlate() {}

    /** Cell size for a grid aligned down to its step, including the alignment loss at its near edge. */
    public static int borderStep(int span) {
        return Math.max(32, (int) ((Math.max(0L, (long) span) + MAX_BORDER_SIDE - 2) / (MAX_BORDER_SIDE - 1)));
    }

    /** A simplified stream polyline: flat {@code [x0, z0, w0, x1, z1, w1, ...]} where {@code w} is width class 1..6. */
    public record StreamLine(int[] xzw, int maxWidth) {
        public int points() {
            return xzw.length / 3;
        }
    }

    /** A road polyline: flat {@code [x0, z0, x1, z1, ...]} and whether it draws dotted (trail/sea lane) or dashed (road). */
    public record RoadLine(int[] xz, boolean dotted) {
        public int points() {
            return xz.length / 2;
        }
    }

    /** Symbol kinds matching {@code tools/fantasy-map/web/js/marks.js}. */
    public enum SeatKind {
        CITY, TOWN, VILLAGE, HAMLET, DELVE, SHRINE, TOWER;

        /** Population sizing matching {@code tools/fantasy-map/README.md}: city 700+, town 400+, village 150+, else hamlet. */
        public static SeatKind forPeople(int people) {
            if (people >= 700) return CITY;
            if (people >= 400) return TOWN;
            if (people >= 150) return VILLAGE;
            return HAMLET;
        }

        public static SeatKind byOrdinal(int ord) {
            SeatKind[] values = values();
            return ord >= 0 && ord < values.length ? values[ord] : HAMLET;
        }
    }

    /** One Annal seat, living settlement, fallen delve, shrine or watchtower on the plate. */
    public record SeatMark(int x, int z, SeatKind kind, String name) {}

    /**
     * Sampled region grid over the block box starting at {@code (x0, z0)} with {@code side} cells of {@code step}
     * blocks per side. Each entry is a local region id {@code 1..255}, or {@code 0} where no region is known (or in the
     * Boundary Seas).
     */
    public record BorderGrid(int x0, int z0, int step, int side, byte[] ids) {
        public static final BorderGrid EMPTY = new BorderGrid(0, 0, 1, 0, new byte[0]);

        public int idAt(int col, int row) {
            if (col < 0 || row < 0 || col >= side || row >= side) return 0;
            int idx = row * side + col;
            return idx >= ids.length ? 0 : (ids[idx] & 0xFF);
        }

        /** True when cell {@code (col, row)} and its neighbour {@code (col + dCol, row + dRow)} hold two distinct regions. */
        public boolean isBorderEdge(int col, int row, int dCol, int dRow) {
            int a = idAt(col, row);
            int b = idAt(col + dCol, row + dRow);
            return a != 0 && b != 0 && a != b;
        }
    }

    /** Width class 1..6 from catchment, matching {@code tools/fantasy-map/lib/rivers.mjs}. */
    public static int widthClass(double catchment, double minAcc) {
        double ratio = Math.max(1.0, catchment / Math.max(1e-6, minAcc));
        int w = (int) Math.round((Math.log(ratio) / LOG2) / 1.6) + 1;
        return Math.clamp(w, 1, 6);
    }

    /**
     * Minimum river width class shown at {@code ppb} GUI pixels per block: major rivers stay visible zoomed far out,
     * tributaries fill in as you zoom in (matching {@code lines.js}'s {@code minW}).
     */
    public static int minWidthForZoom(float ppb) {
        if (ppb < 0.09f) return 4;
        if (ppb < 0.18f) return 3;
        if (ppb < 0.35f) return 2;
        return 1;
    }

    /**
     * Walks {@code plan} to extract simplified river polylines intersecting {@code [x0..x1, z0..z1]} (plus a small
     * margin so rivers don't pop at the plate's edge). Sorted widest-first and capped at {@code maxStreams}.
     */
    public static List<StreamLine> extractStreams(DrainagePlan plan, int x0, int z0, int x1, int z1,
                                                  double simplifyTol, int maxStreams) {
        if (plan == null || maxStreams <= 0) return List.of();
        DrainageGrid g = plan.grid();
        int n = g.cells();
        if (n <= 0) return List.of();
        double minAcc = Math.max(1.0, plan.config().streamArea());
        int margin = Math.max(g.cell() * 2, 128);
        int bx0 = x0 - margin, bz0 = z0 - margin, bx1 = x1 + margin, bz1 = z1 + margin;

        boolean[] keep = new boolean[n];
        boolean[] fed = new boolean[n];
        for (int k = 0; k < n; k++) {
            DrainagePlan.Water water = plan.water(k);
            if (water == DrainagePlan.Water.STREAM && plan.catchment(k) >= minAcc) {
                keep[k] = true;
            }
        }
        for (int k = 0; k < n; k++) {
            if (!keep[k]) continue;
            int d = plan.parent(k);
            if (d >= 0 && d < n) fed[d] = true;
        }

        boolean[] seen = new boolean[n];
        List<StreamLine> out = new ArrayList<>();
        for (int h = 0; h < n; h++) {
            if (!keep[h] || fed[h]) continue;
            List<Integer> raw = new ArrayList<>();
            int k = h;
            int guard = 0;
            int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            int maxW = 1;
            while (k >= 0 && k < n && guard++ < n) {
                int rx = (int) Math.round(g.centre(g.col(k)));
                int rz = (int) Math.round(g.centre(g.row(k)));
                int w = widthClass(plan.catchment(k), minAcc);
                raw.add(rx);
                raw.add(rz);
                raw.add(w);
                if (rx < minX) minX = rx;
                if (rx > maxX) maxX = rx;
                if (rz < minZ) minZ = rz;
                if (rz > maxZ) maxZ = rz;
                if (w > maxW) maxW = w;
                if (seen[k] || !keep[k]) break;
                seen[k] = true;
                k = plan.parent(k);
            }
            if (raw.size() < 6) continue;
            if (maxX < bx0 || minX > bx1 || maxZ < bz0 || minZ > bz1) continue;
            int[] arr = new int[raw.size()];
            for (int i = 0; i < raw.size(); i++) arr[i] = raw.get(i);
            int[] simp = simplifyStream(arr, simplifyTol);
            if (simp.length >= 6) out.add(new StreamLine(simp, maxW));
        }

        if (out.size() > maxStreams) {
            out.sort(Comparator.comparingInt(StreamLine::maxWidth).reversed()
                    .thenComparingInt(s -> -s.points()));
            return List.copyOf(out.subList(0, maxStreams));
        }
        return List.copyOf(out);
    }

    /** Douglas-Peucker on a flat {@code [x, z, w, ...]} stream line, preserving every change of width class. */
    public static int[] simplifyStream(int[] pts, double tol) {
        int m = pts.length / 3;
        if (m < 3 || tol <= 0) return pts;
        boolean[] keep = new boolean[m];
        keep[0] = keep[m - 1] = true;
        for (int i = 1; i < m; i++) {
            if (pts[i * 3 + 2] != pts[(i - 1) * 3 + 2]) {
                keep[i] = true;
                keep[i - 1] = true;
            }
        }
        int[] stackA = new int[m * 2];
        int[] stackB = new int[m * 2];
        int sp = 0;
        stackA[sp] = 0;
        stackB[sp] = m - 1;
        sp++;
        while (sp > 0) {
            sp--;
            int a = stackA[sp], b = stackB[sp];
            if (b - a < 2) continue;
            double ax = pts[a * 3], az = pts[a * 3 + 1];
            double bx = pts[b * 3], bz = pts[b * 3 + 1];
            double len = Math.hypot(bx - ax, bz - az);
            if (len < 1e-6) len = 1.0;
            int best = -1;
            double bestD = tol;
            for (int i = a + 1; i < b; i++) {
                double d = Math.abs((bx - ax) * (az - pts[i * 3 + 1]) - (ax - pts[i * 3]) * (bz - az)) / len;
                if (d > bestD) {
                    bestD = d;
                    best = i;
                }
            }
            if (best >= 0) {
                keep[best] = true;
                stackA[sp] = a; stackB[sp] = best; sp++;
                stackA[sp] = best; stackB[sp] = b; sp++;
            }
        }
        int count = 0;
        for (boolean k : keep) if (k) count++;
        int[] out = new int[count * 3];
        int o = 0;
        for (int i = 0; i < m; i++) {
            if (keep[i]) {
                out[o++] = pts[i * 3];
                out[o++] = pts[i * 3 + 1];
                out[o++] = pts[i * 3 + 2];
            }
        }
        return out;
    }

    /** Douglas-Peucker on a flat {@code [x, z, ...]} road line, keeping endpoints and significant bends. */
    public static int[] simplifyRoad(int[] xz, double tol) {
        int m = xz.length / 2;
        if (m < 3 || tol <= 0) return xz;
        boolean[] keep = new boolean[m];
        keep[0] = keep[m - 1] = true;
        int[] stackA = new int[m * 2];
        int[] stackB = new int[m * 2];
        int sp = 0;
        stackA[sp] = 0;
        stackB[sp] = m - 1;
        sp++;
        while (sp > 0) {
            sp--;
            int a = stackA[sp], b = stackB[sp];
            if (b - a < 2) continue;
            double ax = xz[a * 2], az = xz[a * 2 + 1];
            double bx = xz[b * 2], bz = xz[b * 2 + 1];
            double len = Math.hypot(bx - ax, bz - az);
            if (len < 1e-6) len = 1.0;
            int best = -1;
            double bestD = tol;
            for (int i = a + 1; i < b; i++) {
                double d = Math.abs((bx - ax) * (az - xz[i * 2 + 1]) - (ax - xz[i * 2]) * (bz - az)) / len;
                if (d > bestD) {
                    bestD = d;
                    best = i;
                }
            }
            if (best >= 0) {
                keep[best] = true;
                stackA[sp] = a; stackB[sp] = best; sp++;
                stackA[sp] = best; stackB[sp] = b; sp++;
            }
        }
        int count = 0;
        for (boolean k : keep) if (k) count++;
        int[] out = new int[count * 2];
        int o = 0;
        for (int i = 0; i < m; i++) {
            if (keep[i]) {
                out[o++] = xz[i * 2];
                out[o++] = xz[i * 2 + 1];
            }
        }
        return out;
    }
}
