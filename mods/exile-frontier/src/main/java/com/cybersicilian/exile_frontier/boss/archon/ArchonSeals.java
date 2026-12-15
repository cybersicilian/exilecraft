package com.cybersicilian.exile_frontier.boss.archon;

import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Seal Arc (docs/bosses/22-archon.md § Phase 2; #3112). His hand traces the order's seal for {@link #TELL} ticks
 * while glyphs run along the floor; then a wall of sigil light {@link #HEIGHT} blocks high stands for {@link #STAND}
 * ticks on a 120° arc {@link #RADIUS} blocks from where he stood, toward the player he looked at. It never closes:
 * walk round its ends. It stops movement and shots and nothing else: the Count's put-back carries a player over it
 * ({@link #forget}). It is never drawn within {@link #GAP} blocks of an unbroken pattern, so a pattern always stands
 * in a doorway of it, and the doorway shuts when the pattern goes.
 *
 * <p>The wall is no block: each tick a player who touches it, or who has come through it since the last tick, is set
 * back a block on the side they came from and takes 5% (once a second at most, on the arms where the body keeps
 * parts); a shot that reaches it is spent there. He and his Spent Iterations pass it.
 */
final class ArchonSeals {
    static final double RADIUS = 9.0, HALF = 60.0, THICK = 0.6, GAP = 1.5, HEIGHT = 4.0, PUSH = 1.0;
    static final int TELL = 30, STAND = 160, TOUCH_EVERY = 20;
    static final float TOUCH = 0.05F;
    /** Degrees between two glyphs of the drawn arc: about 0.8 of a block at its radius. */
    private static final double STEP = 5.0;

    private static final class Seal {
        final Vec3 centre;
        final float yaw;
        int left = STAND;
        /** The side each player in its span is on: -1 inside the arc, 1 outside. */
        final Map<UUID, Integer> side = new HashMap<>();

        Seal(Vec3 centre, float yaw) {
            this.centre = centre;
            this.yaw = yaw;
        }
    }

    private final ArchonEntity archon;
    private final List<Seal> seals = new ArrayList<>();
    private final Map<UUID, Long> touched = new HashMap<>();

    ArchonSeals(ArchonEntity archon) {
        this.archon = archon;
    }

    boolean none() {
        return seals.isEmpty();
    }

    // ---- the arc's shape: plain numbers, so a test reads them without a room --------------------------------------

    /** The yaw at which {@code at} lies from {@code centre}, as an entity's yaw runs (south 0, west 90). */
    static float bearing(Vec3 centre, Vec3 at) {
        return (float) (Mth.atan2(at.z - centre.z, at.x - centre.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    /** Whether a spot lies within the arc's 120°, by its bearing alone. */
    static boolean inSpan(Vec3 centre, float yaw, Vec3 at) {
        return Math.abs(Mth.wrapDegrees(bearing(centre, at) - yaw)) <= HALF;
    }

    static double flat(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** The point of the arc at {@code degrees} off its middle. */
    static Vec3 point(Vec3 centre, float yaw, double degrees) {
        double a = Math.toRadians(yaw + degrees);
        return new Vec3(centre.x - Math.sin(a) * RADIUS, centre.y, centre.z + Math.cos(a) * RADIUS);
    }

    /** Whether the wall is left open where {@code at} would meet it: an unbroken pattern stands within {@link #GAP}. */
    static boolean open(Vec3 centre, Vec3 at, List<Vec3> patterns) {
        double d = flat(centre, at);
        if (d < 1.0E-4) return false;
        Vec3 on = new Vec3(centre.x + (at.x - centre.x) / d * RADIUS, centre.y, centre.z + (at.z - centre.z) / d * RADIUS);
        for (Vec3 spot : patterns) {
            if (flat(on, spot) <= GAP) return true;
        }
        return false;
    }

    /** Whether the wall stands where {@code at} would meet it: in the span, at its height, and not a pattern's doorway. */
    static boolean stands(Vec3 centre, float yaw, Vec3 at, List<Vec3> patterns) {
        return inSpan(centre, yaw, at) && at.y > centre.y - 1.0 && at.y < centre.y + HEIGHT && !open(centre, at, patterns);
    }

    /** -1 inside the arc's radius, 1 outside it. */
    static int sideOf(Vec3 centre, Vec3 at) {
        return flat(centre, at) < RADIUS ? -1 : 1;
    }

    /** Where a player stopped at the wall is set: {@link #PUSH} clear of it, on {@code side}. */
    static Vec3 setBack(Vec3 centre, Vec3 at, int side) {
        double d = Math.max(1.0E-4, flat(centre, at)), r = RADIUS + side * (THICK + PUSH);
        return new Vec3(centre.x + (at.x - centre.x) / d * r, at.y, centre.z + (at.z - centre.z) / d * r);
    }

    // ---- the fight ---------------------------------------------------------------------------------------------

    /** The tell: glyphs running out along the floor from the arc's middle to its ends (and the pair's behind him). */
    GroundTell tell(Vec3 centre, float yaw, boolean pair) {
        return (level, progress) -> {
            List<Vec3> patterns = archon.patterns().spots();
            for (int k = 0; k < (pair ? 2 : 1); k++) {
                float y = yaw + 180.0F * k;
                for (double a = 0.0; a <= HALF * Math.min(1.0, progress + 0.1); a += STEP) {
                    for (int sign = -1; sign <= 1; sign += 2) {
                        Vec3 p = point(centre, y, a * sign);
                        if (open(centre, p, patterns)) continue;
                        level.sendParticles(ArchonRig.fx(ArchonRig.P_SEAL), p.x,
                                GroundTell.surface(level, p.x, p.y, p.z) + 0.1, p.z, 1, 0.1, 0.0, 0.1, 0.0);
                    }
                }
            }
        };
    }

    /** The wall rises on the arc round {@code centre} facing {@code yaw}. */
    void raise(ServerLevel level, Vec3 centre, float yaw) {
        seals.add(new Seal(centre, yaw));
        BossSound.play(level, point(centre, yaw, 0.0), ArchonRig.S_SEAL_RISE, 3.0F, 1.0F);
    }

    /** A put-back carries its player over any seal: which side they were on is forgotten. */
    void forget(UUID player) {
        for (Seal s : seals) s.side.remove(player);
    }

    void clear() {
        seals.clear();
        touched.clear();
    }

    void tick(ServerLevel level) {
        if (seals.isEmpty()) return;
        List<Vec3> patterns = archon.patterns().spots();
        List<Player> players = archon.players();
        long now = level.getGameTime();
        for (Iterator<Seal> it = seals.iterator(); it.hasNext();) {
            Seal s = it.next();
            if (--s.left <= 0) {
                it.remove();
                continue;
            }
            if (s.left % 4 == 0) draw(level, s, patterns);
            for (Player p : players) stop(level, s, p, patterns, now);
            shots(level, s, patterns);
        }
        if (seals.isEmpty()) touched.clear();
    }

    private void draw(ServerLevel level, Seal s, List<Vec3> patterns) {
        boolean fading = s.left < 20;
        for (double a = -HALF; a <= HALF; a += STEP) {
            Vec3 p = point(s.centre, s.yaw, a);
            if (open(s.centre, p, patterns)) continue;
            level.sendParticles(ArchonRig.fx(ArchonRig.P_SEAL), p.x, p.y + HEIGHT / 2.0, p.z, fading ? 1 : 3, 0.1,
                    HEIGHT / 2.5, 0.1, 0.0);
        }
    }

    /** A player at the wall, or through it since the last tick, is set back on the side they came from. */
    private void stop(ServerLevel level, Seal s, Player p, List<Vec3> patterns, long now) {
        Vec3 at = p.position();
        if (!stands(s.centre, s.yaw, at, patterns)) {
            s.side.remove(p.getUUID()); // round an end, over the top or through a doorway: free to cross
            return;
        }
        int here = sideOf(s.centre, at);
        Integer was = s.side.putIfAbsent(p.getUUID(), here);
        int side = was == null ? here : was;
        if (side == here && Math.abs(flat(s.centre, at) - RADIUS) > THICK) return;
        Vec3 to = setBack(s.centre, at, side);
        p.teleportTo(to.x, to.y, to.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        level.sendParticles(ArchonRig.fx(ArchonRig.P_SEAL), at.x, at.y + 1.0, at.z, 8, 0.2, 0.6, 0.2, 0.02);
        if (now - touched.getOrDefault(p.getUUID(), Long.MIN_VALUE / 2) >= TOUCH_EVERY
                && archon.attacks().hit(level, p, ArchonAttacks.Blow.SEAL, TOUCH, false, null, 0.0)) {
            touched.put(p.getUUID(), now);
        }
    }

    /** A shot that reaches the wall, or has crossed it this tick, is spent on it. */
    private void shots(ServerLevel level, Seal s, List<Vec3> patterns) {
        AABB box = new AABB(s.centre.x - RADIUS - 2.0, s.centre.y - 1.0, s.centre.z - RADIUS - 2.0,
                s.centre.x + RADIUS + 2.0, s.centre.y + HEIGHT, s.centre.z + RADIUS + 2.0);
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, box, Projectile::isAlive)) {
            Vec3 at = shot.position(), before = new Vec3(shot.xo, shot.yo, shot.zo);
            if (!stands(s.centre, s.yaw, at, patterns)) continue;
            boolean crossed = sideOf(s.centre, at) != sideOf(s.centre, before) && before.distanceToSqr(at) < 100.0;
            if (!crossed && Math.abs(flat(s.centre, at) - RADIUS) > THICK) continue;
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.03);
            shot.discard();
        }
    }
}
