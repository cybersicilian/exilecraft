package com.cybersicilian.exile_wilderness.world.keep;

import static com.cybersicilian.exile_wilderness.world.keep.KeepPalette.*;

import net.minecraft.core.Direction;

/**
 * One of the two colossi of Kaplan flanking the Causeway's head, 38 blocks tall on its pedestal, facing the
 * approach: a hooded giant with the charcoal clamp on his back still smoking, both hands on the haft of a felling axe
 * planted head-down before him. Drawn by vanilla's rules: no recoloured mob, only blocks.
 */
final class KeepColossus {
    private KeepColossus() {
    }

    static void build(KeepCanvas c, int cx, int cz) {
        if (!c.touches(cx, cz, 9)) {
            return;
        }
        // Pedestal, founded on the rock, with a chiseled band and gilded corners.
        for (int x = cx - 7; x <= cx + 7; x++) {
            for (int z = cz - 7; z <= cz + 7; z++) {
                c.found(x, 0, z, 16, BLACKSTONE);
            }
        }
        c.fill(cx - 7, 0, cz - 7, cx + 7, 3, cz + 7, (x, y, z) -> {
            boolean corner = Math.abs(x - cx) == 7 && Math.abs(z - cz) == 7;
            return y == 3 ? (corner ? GILDED : CHISELED) : BRICKS;
        });
        // Feet and legs.
        for (int s : new int[] {-1, 1}) {
            int x0 = Math.min(cx + s, cx + 4 * s);
            c.fill(x0, 4, cz - 2, x0 + 3, 5, cz + 3, DEEPSLATE);
            c.fill(x0, 6, cz - 2, x0 + 3, 15, cz + 1, BASALT);
        }
        // Belt with a gilded buckle, torso, the strap of the axe's sling across it.
        c.fill(cx - 5, 16, cz - 3, cx + 5, 18, cz + 2, (x, y, z) -> y == 17 ? (x == cx && z == cz + 2 ? GILDED : POLISHED) : BLACKSTONE);
        c.fill(cx - 6, 19, cz - 3, cx + 6, 28, cz + 2, KeepPalette::wall);
        c.limb(cx - 5, 27, cz + 2.6, cx + 5, 19, cz + 2.6, 0.6, (x, y, z) -> log(SILL, Direction.Axis.X));
        // The clamp on his back: earth over a burning stack, ember seams, smoke from its vents.
        double ky = 25;
        double kz = cz - 4;
        c.fill(cx - 7, 18, cz - 10, cx + 7, 32, cz - 2, (x, y, z) -> {
            double d = Math.sqrt(Math.pow((x - cx) / 7.0, 2) + Math.pow((y - ky) / 7.0, 2) + Math.pow((z - kz) / 5.0, 2));
            return d > 1.0 ? null : d > 0.8 ? clamp(x, y, z) : COAL;
        });
        c.set(cx - 3, 32, cz - 5, CAMPFIRE);
        c.set(cx + 3, 32, cz - 5, CAMPFIRE);
        c.set(cx, 33, cz - 4, CAMPFIRE);
        // Shoulders and arms reaching down to the haft.
        c.fill(cx - 8, 27, cz - 3, cx + 8, 30, cz + 2, BLACKSTONE);
        for (int s : new int[] {-1, 1}) {
            c.limb(cx + 7 * s, 28, cz, cx + 3 * s, 21, cz + 5, 1.6, KeepPalette::wall);
            c.fill(Math.min(cx + s, cx + 3 * s), 19, cz + 5, Math.max(cx + s, cx + 3 * s), 21, cz + 7, BLACKSTONE);
        }
        // The hood, its peak, and the mask: lit eyes and the ember of his breath.
        c.fill(cx - 3, 31, cz - 3, cx + 3, 37, cz + 3, POLISHED);
        c.fill(cx - 1, 38, cz - 2, cx + 1, 38, cz + 1, POLISHED);
        c.set(cx, 39, cz - 1, POLISHED);
        c.fill(cx - 2, 32, cz + 3, cx + 2, 35, cz + 3, BASALT);
        c.set(cx - 1, 35, cz + 3, GLOW);
        c.set(cx + 1, 35, cz + 3, GLOW);
        c.set(cx, 33, cz + 3, MAGMA);
        // The felling axe, planted head-down: a bearded blade on the pedestal, the haft up through his hands.
        int az = cz + 6;
        for (int y = 4; y <= 10; y++) {
            int w = y <= 5 ? 4 : y <= 7 ? 3 : 2;
            for (int x = cx - w; x <= cx + w; x++) {
                c.set(x, y, az, y == 4 ? TILES : DEEPSLATE);
            }
        }
        c.fill(cx, 11, az, cx, 24, az, log(SILL, Direction.Axis.Y));
        c.set(cx, 25, az, GILDED);
    }
}
