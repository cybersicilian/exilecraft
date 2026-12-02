package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;

/**
 * How sheltered the water off a shore is, read the way SeaShape reads a bay but at harbour scale: rays on sixteen
 * bearings from the water by the shore, each until it meets land or runs out of reach. Water held by land on most
 * bearings and open one way (a single mouth) is a harbour; water open on every side is a bare coast, water open two ways
 * is a strait, and water shut in all round is a pond, not a landing. Reach is measured on the ball (Ball.step), so a cove
 * near the rim reads as one near the Foundry does. Pure: the terrain's ground is all it reads.
 */
final class Shelter {
    static final int BEARINGS = 16;

    private Shelter() {
    }

    /**
     * How many of the sixteen bearings from (x, z) meet land within reach blocks, when the open ones all lie together
     * (one mouth); -1 when the water opens more than one way or none.
     */
    static int hits(Terrain t, Ball ball, int x, int z, int reach, int step) {
        boolean[] land = new boolean[BEARINGS];
        int hits = 0;
        for (int i = 0; i < BEARINGS; i++) {
            double a = 2 * Math.PI * i / BEARINGS;
            double dx = Math.cos(a);
            double dz = Math.sin(a);
            double ground = Math.max(1e-6, ball.step(x, z, dx, dz)); // blocks of ground per map block on this bearing
            double stride = step / ground;
            for (double d = stride; d <= reach / ground; d += stride) {
                if (t.ground((int) Math.floor(x + dx * d), (int) Math.floor(z + dz * d)) != Ground.OCEAN) {
                    land[i] = true;
                    hits++;
                    break;
                }
            }
        }
        int mouths = 0;
        for (int i = 0; i < BEARINGS; i++) {
            if (!land[i] && land[(i + BEARINGS - 1) % BEARINGS]) {
                mouths++;
            }
        }
        return mouths == 1 ? hits : -1;
    }
}
