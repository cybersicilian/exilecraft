package com.cybersicilian.exile_tinkers.forge.client;

import com.cybersicilian.exile.rules.artifact.ArtRecipe.Wear;
import com.cybersicilian.exile.rules.artifact.HeirloomStyle;

import java.util.Arrays;

/** Per-host engraving cut into the *resolved* inventory silhouette. Pure, with no client/atlas dependency.
 * The same relic retains its stone on transfer. The host selects the crest, mounting, trim and damage sites. */
record GearEtching(String item, HeirloomStyle style, Wear wear) {
    private record Mount(int x, int y, int radius, int lean) {}

    /** Target the working end of a tool, the brow of a helm, the clasp of a cuirass, etc. */
    private enum Mounting {
        BROW(8, 4), CLASP(8, 6), KNEE(5, 9), ANKLE(11, 11), GRIP(8, 8),
        EDGE(11, 5), SOCKET(10, 4), STOCK(6, 10), TIP(12, 3), BELL(10, 6), BROOCH(8, 8);

        final int x, y;
        Mounting(int x, int y) { this.x = x; this.y = y; }

        static Mounting forHost(String name) {
            if (name.matches(".*(helmet|hood|hat|mask)$")) return BROW;
            if (name.matches(".*(chestplate|coat|mantle|robes|wings)$")) return CLASP;
            if (name.matches(".*(leggings|bindings)$")) return KNEE;
            if (name.matches(".*(boots|footwraps)$")) return ANKLE;
            if (name.matches(".*(crossbow|repeater|sling|rod|whip|lash)$")) return STOCK;
            if (name.matches(".*(bow|shield|bulwark|gauntlet.*|chakram|disc|shuriken)$")) return GRIP;
            if (name.matches(".*(pick|axe|mattock|hammer|mallet|maul|mace|scythe|hoe|excavator|kama|pickadze)$")) return SOCKET;
            if (name.matches(".*(staff|wand|spear|trident|arrow|javelin|lance|harpoon)$")) return TIP;
            if (name.matches(".*(horn|whistle|lute|lyre)$")) return BELL;
            if (name.matches(".*(blade|edge|dagger|sword.*|cleaver|knife|knives|cutter|shovel|stake)$")) return EDGE;
            return BROOCH;
        }
    }

    // Avalanche similar registry paths (including the four slots of one set) without depending on load order.
    private static int mix(int v) {
        v = (v ^ (v >>> 16)) * 0x7feb352d;
        v = (v ^ (v >>> 15)) * 0x846ca68b;
        return v ^ (v >>> 16);
    }

    int[] inlay(boolean[] mask, int n) {
        if (n < 1 || mask.length != n * n) throw new IllegalArgumentException("Expected square gear mask");
        return new Drawing(mask, n).paint();
    }

    /** A small hanging cartouche for entity models with no flat inventory surface. */
    int[] badge() {
        boolean[] mask = new boolean[64];
        for (int y = 0; y < 8; y++) {
            int margin = y == 0 || y == 6 ? 1 : y == 7 ? 3 : 0;
            Arrays.fill(mask, y * 8 + margin, y * 8 + 8 - margin, true);
        }
        int[] out = inlay(mask, 8);
        for (int i = 0; i < out.length; i++) {
            if (mask[i] && out[i] == 0) out[i] = 0xff251d26;
        }
        return out;
    }

    private final class Drawing {
        final int signature = mix(item.hashCode());
        final int roll = mix(signature ^ (style.bearing() * 37 + style.offset() * 11 + style.band()));
        final String name = item.substring(item.indexOf(':') + 1);
        final GearPatterns crest = GearPatterns.crest(name, signature, style);
        final int n, scale;
        final boolean[] mask;
        final int[] ink;
        final int[] depth;
        int size;

        Drawing(boolean[] mask, int n) {
            this.n = n;
            this.mask = mask;
            scale = n >= 32 && populated(mask) >= 90 ? 2 : 1;
            ink = new int[n * n];
            depth = new int[ink.length];
            for (int i = 0; i < ink.length; i++) {
                if (!mask[i]) continue;
                size++;
                int x = i % n, y = i / n;
                depth[i] = on(x - 1, y) + on(x + 1, y) + on(x, y - 1) + on(x, y + 1);
            }
        }

        int populated(boolean[] pixels) {
            int count = 0;
            for (boolean p : pixels) if (p) count++;
            return count;
        }

        int on(int x, int y) {
            return x >= 0 && y >= 0 && x < n && y < n && mask[y * n + x] ? 1 : 0;
        }

        int[] paint() {
            if (size == 0) return ink;
            Mount mount = locate();
            engrave(mount);
            braid(mount);
            if (wear != Wear.FINE) scar(mount);
            return ink;
        }

        // Search three shears. A narrow engraving can follow a blade instead of floating off its edge.
        Mount locate() {
            Mounting region = n < 16 ? Mounting.BROOCH : Mounting.forHost(name);
            int tx = (region.x + ((roll >>> 6) % 3) - 1) * n / 16;
            int ty = (region.y + ((roll >>> 9) % 3) - 1) * n / 16;
            int best = Integer.MIN_VALUE;
            Mount choice = null;
            for (int i = 0; i < mask.length; i++) {
                if (!mask[i]) continue;
                int x = i % n, y = i / n;
                int distance = (Math.abs(x - tx) + Math.abs(y - ty)) / scale;
                for (int lean = -1; lean <= 1; lean++) {
                    int inner = 0, outer = 0;
                    for (int dy = -2; dy <= 2; dy++) {
                        int cx = x + lean * dy * scale, cy = y + dy * scale;
                        for (int dx = -2; dx <= 2; dx++) {
                            int value = on(cx + dx * scale, cy);
                            if (Math.abs(dx) < 2) inner += value;
                            else outer += value;
                        }
                    }
                    int score = inner * 5 + outer * 2 + depth[i] * 3 - distance * 4 - Math.abs(lean) * 5;
                    if (score > best) {
                        best = score;
                        choice = new Mount(x, y, inner + outer >= 22 && size >= 54 * scale * scale ? 2 : 1, lean);
                    }
                }
            }
            return choice;
        }

        void engrave(Mount m) {
            for (int i = 0; i < ink.length; i++) {
                if (!mask[i]) continue;
                int y = Math.floorDiv(i / n - m.y, scale);
                int x = Math.floorDiv(i % n - m.x, scale) - y * m.lean;
                if (Math.abs(x) > m.radius || Math.abs(y) > 2) continue;
                int p = crest.pixel(x, y, m.radius, style, signature);
                if (Math.abs(x) + Math.abs(y) <= 1) {
                    int gem = style.seal(x + 2, y + 2);
                    if (gem != 0) p = gem;
                }
                ink[i] = p;
            }
        }

        // Chasing follows the rim on broad faces and crosses thin shafts in wraps.
        void braid(Mount m) {
            int period = 5 + ((signature >>> 16) % 4);
            int design = (roll >>> 1) % 12;
            for (int i = 0; i < ink.length; i++) {
                if (!mask[i] || ink[i] != 0) continue;
                int x = Math.floorDiv(i % n - m.x, scale), y = Math.floorDiv(i / n - m.y, scale);
                if (Math.abs(x - y * m.lean) <= m.radius && Math.abs(y) <= 2) continue;
                int step = switch (design) {
                    case 0 -> x + y;
                    case 1 -> x - y;
                    case 2 -> Math.abs(x) + y;
                    case 3 -> Math.abs(x) - y;
                    case 4 -> y + (x & 1);
                    case 5 -> x - (y & 1);
                    case 6 -> Math.abs(x) + Math.abs(y);
                    case 7 -> x + Math.floorDiv(y, 2);
                    case 8 -> y - Math.floorDiv(x, 2);
                    case 9 -> y + Math.abs(x % 3);
                    case 10 -> x - Math.abs(y % 3);
                    default -> Math.max(Math.abs(x), Math.abs(y));
                };
                int stripe = Math.floorMod(step + style.offset(), period);
                if (stripe == 0 && (depth[i] >= 3 || (design & 1) == 0))
                    ink[i] = GearPatterns.metal(style, signature, (x + y & 1) == 0 ? 2 : 1);
                else if (stripe == 1 && depth[i] == 4 && ((x ^ y ^ roll) & 1) == 0)
                    ink[i] = GearPatterns.metal(style, signature, 0);
            }
        }

        // Two clusters on opposite edges. Prefer exposed metal; never overwrite the engraved crest.
        void scar(Mount mount) {
            int salt = mix(signature ^ style.stone() * 101 ^ roll);
            int first = strike(mount, salt, -1);
            if (first >= 0 && size > 18 * scale * scale) strike(mount, mix(salt), first);
        }

        boolean reserved(Mount m, int x, int y) {
            int dy = Math.floorDiv(y - m.y, scale);
            int dx = Math.floorDiv(x - m.x, scale) - dy * m.lean;
            return Math.abs(dx) <= m.radius && Math.abs(dy) <= 2;
        }

        int strike(Mount m, int salt, int previous) {
            String[] chips = switch (wear) {
                case WORN -> SCORES;
                case BATTERED -> FRACTURES;
                case TARNISHED -> OXIDE;
                default -> throw new IllegalStateException();
            };
            String cut = chips[(salt >>> 16) % chips.length];
            int best = Integer.MIN_VALUE, anchor = -1;
            int targetX = (salt & 255) * n / 256, targetY = (salt >>> 8 & 255) * n / 256;
            for (int i = 0; i < ink.length; i++) {
                if (!mask[i]) continue;
                int x = i % n, y = i / n;
                if (reserved(m, x, y)) continue;
                int far = previous < 0 ? 0 : Math.abs(x - previous % n) + Math.abs(y - previous / n);
                int dist = Math.abs(x - targetX) + Math.abs(y - targetY);
                int score = Math.min(far, 7 * scale) * 3 - dist * 2
                        - Math.abs(3 - depth[i]) * scale * 5 + (mix(i ^ salt) & 7);
                // Prefer a place that supports both the light lip and the shadow of the cut.
                // On a thin shaft most of a stamp can otherwise fall into empty space.
                int hits = 0, tones = 0;
                int sx = x < n / 2 ? 1 : -1, sy = y < n / 2 ? 1 : -1;
                for (int v = 0; v < 4; v++) {
                    for (int u = 0; u < 4; u++) {
                        char mark = cut.charAt((salt & 65536) == 0 ? v * 4 + u : u * 4 + v);
                        if (mark == '.') continue;
                        int px = x + (u - 1) * sx * scale, py = y + (v - 1) * sy * scale;
                        if (on(px, py) == 0 || reserved(m, px, py)) continue;
                        hits++;
                        tones |= mark == '+' ? 1 : 2;
                    }
                }
                score += scale * (Math.min(hits, 5) * 4 + (tones == 3 ? 12 : 0));
                if (score > best) {
                    best = score;
                    anchor = i;
                }
            }
            if (anchor < 0) return -1;
            int ax = anchor % n, ay = anchor / n;
            int sx = ax < n / 2 ? 1 : -1, sy = ay < n / 2 ? 1 : -1;
            int finish = (signature >>> 4) & 7;
            int[] patina = switch (wear) {
                case WORN -> POLISH;
                case BATTERED -> CHIPS;
                case TARNISHED -> OXIDATION;
                default -> throw new IllegalStateException();
            };
            int face = 0xff000000 | patina[2 * finish], shade = 0xff000000 | patina[2 * finish + 1];
            for (int i = 0; i < ink.length; i++) {
                if (!mask[i] || reserved(m, i % n, i / n)) continue;
                int x = Math.floorDiv((i % n - ax) * sx, scale) + 1;
                int y = Math.floorDiv((i / n - ay) * sy, scale) + 1;
                if (x < 0 || y < 0 || x > 3 || y > 3) continue;
                char mark = cut.charAt((salt & 65536) == 0 ? y * 4 + x : x * 4 + y);
                if (mark != '.') ink[i] = mark == '+' ? face : shade;
            }
            return anchor;
        }
    }

    // Sunward and recessed pairs. A polish, a deep break or mineral bloom,
    // in different tints for each workshop. Shape also carries condition.
    private static final int[] POLISH = {0xfffadd, 0x635552, 0xedfbff, 0x4a5c76, 0xffe3cc, 0x79534e, 0xfbefff, 0x66526d,
            0xffeba6, 0x805936, 0xdefde8, 0x315351, 0xe1d8ff, 0x564163, 0xfad7bc, 0x644140};
    private static final int[] CHIPS = {0xffe29d, 0x201222, 0xd2f4ff, 0x101125, 0xf6c29a, 0x30131a, 0xfff8ec, 0x1b1a24,
            0xd0ecbf, 0x142423, 0xe8c9fd, 0x290d30, 0xfcad99, 0x3a1919, 0xffca7b, 0x210f07};
    private static final int[] OXIDATION = {0x58d5b6, 0x155346, 0x62ced6, 0x18425b, 0xa3cd6c, 0x324b26, 0xe78547, 0x60262b,
            0xa398f0, 0x433468, 0xcc964a, 0x5f3723, 0x37cc95, 0x094734, 0xdd6570, 0x5a252d};

    // Four rows per stamp, starting at the exposed lip. + catches the light and - cuts through it.
    private static final String[] SCORES = {
        "..+." + ".+-." + "+-.." + "....", ".+.." + ".+.." + "..-+" + "....",
        "...." + ".++." + "..-." + "...+", "...." + "++-." + "...+" + "....",
        "..+." + ".+-." + "...+" + "..+.", ".+.." + ".+-." + "..+." + "...-"
    };
    private static final String[] FRACTURES = {
        ".--+" + ".-+." + "..-+" + "..-.", "+..." + ".--." + ".+-+" + "...-",
        "-..." + ".--+" + "--+." + ".+..", "..-." + ".--+" + ".+-." + "..+-",
        "..-." + ".-+." + "++--" + ".-..", "...." + "+--." + ".--+" + "..-."
    };
    private static final String[] OXIDE = {
        ".+-." + "-++-" + ".-+." + "..-.", ".-+." + ".++-" + "-+-." + ".-..",
        "++.." + "-+-." + ".-++" + "...-", "...." + "++-." + "-+++" + "..-.",
        "..-." + "-++." + "+-+." + ".--.", ".+.." + ".++-" + ".+-+" + "--.."
    };
}
