package com.cybersicilian.exile.rules.artifact;

import com.cybersicilian.exile.rules.artifact.ArtifactRequest.Deed;
import java.util.SplittableRandom;

/** Small jewelled settings for a silhouette. Identity travels with the relic, geometry follows its current host. */
public record HeirloomStyle(int stone, int metal, int cut, int band, int offset, int bearing) {
    // Shadow, body and sunward facet. Warm settings and cool gems can be paired independently.
    private static final int[][] STONES = {
        {0x612235, 0xc43c50, 0xffafa0}, {0x15444c, 0x24ab99, 0xbaffde},
        {0x2f335e, 0x477aca, 0xa3e8ff}, {0x472750, 0x9753b2, 0xffc2ee},
        {0x7b381e, 0xe88224, 0xffec92}, {0x24472e, 0x7ead36, 0xe7ff97},
        {0x3c3445, 0x696182, 0xf8e8ce}, {0x66304a, 0xe06f98, 0xffdbcd}
    };
    private static final int[][] METALS = {
        {0x804528, 0xd99a3e, 0xffdf87}, {0x4c5266, 0xa0b3c1, 0xf3f5ee},
        {0x6a342c, 0xb76243, 0xffbb88}, {0x403452, 0x877497, 0xd6c8de}
    };

    // Each remembered deed cuts a different jewel. Rows of five bits, centre bit always set.
    private static final int[][] CUTS = {
        {4, 14, 31, 14, 4},     // lozenge
        {0, 27, 31, 14, 4},     // heart
        {4, 4, 31, 4, 4},       // cross
        {1, 3, 6, 12, 8},       // slash
        {4, 0, 14, 4, 4},       // broken staff
        {0, 14, 6, 14, 0},      // crescent
        {4, 14, 21, 4, 14}      // rising sprig
    };

    public static HeirloomStyle roll(int id, HeirloomPower.Roll power) {
        var rng = new SplittableRandom(((long) id << 32) ^ Integer.toUnsignedLong(power.encode().hashCode()));
        return new HeirloomStyle(rng.nextInt(STONES.length), rng.nextInt(METALS.length),
                power.memory().map(HeirloomStyle::cutOf).orElseGet(() -> rng.nextInt(CUTS.length)),
                rng.nextInt(6), rng.nextInt(6), rng.nextInt(9));
    }

    private static int cutOf(Deed deed) {
        return switch (deed) {
            case TREASURED -> 0;
            case WED -> 1;
            case WAR -> 2;
            case PLUNDERED -> 3;
            case LOST -> 4;
            case STOLEN -> 5;
            case RECOVERED -> 6;
        };
    }

    /** A lighter wash for animated stand-ins whose mesh has no flat sprite plane. */
    public int wash() {
        return 0x808080 + ((STONES[stone][2] & 0xfefefe) >> 1);
    }

    /** Unclipped five-pixel seal for inventory views of animated models without a flat face. */
    public int seal(int x, int y) {
        if (x < 0 || x >= 5 || y < 0 || y >= 5 || (CUTS[cut][y] & (16 >> x)) == 0) return 0;
        return 0xff000000 | facet(x - 2, y - 2);
    }

    private int facet(int dx, int dy) {
        return STONES[stone][dx + dy < 0 ? 2 : dx + dy > 0 ? 0 : 1];
    }

    public void decorate(int[] argb, int n) {
        boolean[] mask = new boolean[argb.length];
        for (int i = 0; i < mask.length; i++) mask[i] = (argb[i] >>> 24) != 0;
        int[] design = inlay(mask, n);
        for (int i = 0; i < argb.length; i++) {
            if (design[i] != 0) argb[i] = (argb[i] & 0xff000000) | (design[i] & 0xffffff);
        }
    }

    /** Top left origin, square row-major mask. Clear pixels always stay clear, including holes in carved gear. */
    public int[] inlay(boolean[] mask, int n) {
        if (n <= 0 || mask.length != n * n) throw new IllegalArgumentException("Expected a square mask");
        int[] art = new int[mask.length];
        int anchor = -1, best = Integer.MIN_VALUE, count = 0;
        int tx = (2 + bearing % 3) * n / 6, ty = (2 + bearing / 3) * n / 6;
        for (int i = 0; i < mask.length; i++) {
            if (!mask[i]) continue;
            count++;
            int x = i % n, y = i / n;
            int score = neighbours(mask, n, x, y) * n - Math.abs(x - tx) - Math.abs(y - ty);
            if (score > best) {
                best = score;
                anchor = i;
            }
        }
        if (anchor < 0) return art;
        int scale = Math.max(1, n / 16);
        int[] setting = METALS[metal];
        for (int i = 0; i < mask.length; i++) {
            if (!mask[i]) continue;
            int x = i % n, y = i / n;
            int dx = Math.floorDiv(x - anchor % n, scale), dy = Math.floorDiv(y - anchor / n, scale);
            int depth = neighbours(mask, n, x, y);
            int line = switch (band) {
                case 0 -> dx + dy;
                case 1 -> dx - dy;
                case 2 -> dy;
                case 3 -> Math.abs(dx) + dy;
                case 4 -> Math.abs(dx) - dy;
                default -> dx;
            };
            int stripe = Math.floorMod(line + offset, 7);
            // Keep the dark outside edge on broad areas. Cinch narrow handles with contrasting wraps.
            int ink = 0;
            if (stripe == 0 && (depth == 4 || depth <= 2 || count < 40)) {
                ink = setting[depth >= 3 ? 2 : 1];
            } else if (stripe == 1 && depth == 4 && Math.abs(dx) + Math.abs(dy) < 5) {
                ink = setting[0];
            }
            if ((depth >= 3 || dx == 0 && dy == 0) && Math.abs(dx) <= 2 && Math.abs(dy) <= 2
                    && (count >= 35 || Math.abs(dx) + Math.abs(dy) <= 1)
                    && (CUTS[cut][dy + 2] & (16 >> (dx + 2))) != 0) {
                ink = facet(dx, dy);
            }
            if (ink != 0) art[i] = 0xff000000 | ink;
        }
        return art;
    }

    private static int neighbours(boolean[] mask, int n, int x, int y) {
        int i = y * n + x;
        return (x > 0 && mask[i - 1] ? 1 : 0) + (x + 1 < n && mask[i + 1] ? 1 : 0)
                + (y > 0 && mask[i - n] ? 1 : 0) + (y + 1 < n && mask[i + n] ? 1 : 0);
    }
}
