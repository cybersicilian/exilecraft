package com.cybersicilian.exile_frontier.boss.warden;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * Where a volley of Sonic Lances runs (docs/bosses/09-warden.md § Phase 2, Triple Lance; § Difficulty, the hardest
 * combination). A volley is a fan of beams from the Warden's chest, {@link #SPREAD} degrees apart, the middle one
 * through the locked spot. The plan turns the whole fan by {@link #TURN} degrees at a time until a 2 x 2 patch of
 * floor within {@link #PATCH_REACH} blocks of the target is clear of every beam and of every live Sound Mark, so the
 * struck player has somewhere to step in the 14 ticks after the lock. A player's own marks can cover every such
 * patch by themselves; then there is no fan to find and the plan is empty: the Warden holds the volley until a patch
 * exists (Ian, 2026-12-14). Plain geometry, seen from above.
 */
public final class LancePlan {
    public static final double SPREAD = 25.0, TURN = 12.0, LENGTH = 24.0, HALF_WIDTH = 0.75, PATCH_REACH = 3.0,
            MARK_RADIUS = 0.75;

    private LancePlan() {
    }

    /** One beam: from the chest to where it ends, on the floor's plane. */
    public record Beam(Vec3 from, Vec3 to) {
        /** How far {@code at} lies from the beam, seen from above. */
        public double distance(Vec3 at) {
            double ax = to.x - from.x, az = to.z - from.z;
            double len2 = ax * ax + az * az;
            double t = len2 < 1.0E-6 ? 0.0 : Math.max(0.0, Math.min(1.0, ((at.x - from.x) * ax + (at.z - from.z) * az) / len2));
            double dx = at.x - (from.x + ax * t), dz = at.z - (from.z + az * t);
            return Math.sqrt(dx * dx + dz * dz);
        }

        public boolean strikes(Vec3 at) {
            return distance(at) <= HALF_WIDTH;
        }
    }

    /**
     * The fan of {@code beams} beams from {@code from} at the spot {@code target}, turned until a clear patch exists
     * among {@code marks} (the live Sound Marks' spots). With one beam it is the plain lance through the spot. Empty
     * when no turn of the fan leaves a patch: the volley is held, not fired (see {@link WardenMoves}).
     */
    public static List<Beam> fan(Vec3 from, Vec3 target, int beams, List<Vec3> marks) {
        double base = Math.atan2(target.z - from.z, target.x - from.x);
        List<Beam> out = at(from, base, beams);
        if (beams <= 1) return out;
        for (int turn = 0; turn < 30; turn++) {
            // Turn one way, then the other, a step further each pair, so the fan stays as near the locked spot as it can.
            double by = Math.toRadians(TURN) * ((turn + 1) / 2) * (turn % 2 == 0 ? 1 : -1);
            if (turn == 0) by = 0.0;
            out = at(from, base + by, beams);
            if (clearPatch(out, target, marks) != null) return out;
        }
        return List.of();
    }

    private static List<Beam> at(Vec3 from, double angle, int beams) {
        List<Beam> out = new ArrayList<>();
        for (int i = 0; i < beams; i++) {
            double a = angle + Math.toRadians(SPREAD) * (i - (beams - 1) / 2.0);
            out.add(new Beam(from, from.add(Math.cos(a) * LENGTH, 0.0, Math.sin(a) * LENGTH)));
        }
        return out;
    }

    /**
     * The middle of a 2 x 2 patch within {@link #PATCH_REACH} of {@code target} that no beam and no mark touches, or
     * null when there is none.
     */
    public static Vec3 clearPatch(List<Beam> beams, Vec3 target, List<Vec3> marks) {
        for (double r = 1.0; r <= PATCH_REACH - 1.0 + 1.0E-6; r += 0.25) {
            for (int i = 0; i < 32; i++) {
                double a = i * Math.PI / 16.0;
                Vec3 mid = target.add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
                if (patchClear(mid, beams, marks)) return mid;
            }
        }
        return null;
    }

    private static boolean patchClear(Vec3 mid, List<Beam> beams, List<Vec3> marks) {
        for (int ix = -1; ix <= 1; ix++) {
            for (int iz = -1; iz <= 1; iz++) {
                Vec3 p = mid.add(ix, 0.0, iz);
                for (Beam b : beams) if (b.distance(p) <= HALF_WIDTH) return false;
                for (Vec3 m : marks) {
                    double dx = m.x - p.x, dz = m.z - p.z;
                    if (dx * dx + dz * dz <= MARK_RADIUS * MARK_RADIUS) return false;
                }
            }
        }
        return true;
    }
}
