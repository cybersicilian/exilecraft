package com.cybersicilian.exile.rules;

import java.util.List;

/**
 * Base-defence turrets (Ian, 2026-11-29; {@code docs/ammo-and-turrets.md}): blocks that hold no ammo of their own,
 * draw it from the ammo stores touching them, and fire at the nearest hostile in range and in sight, raiders first.
 * What a turret fires is its launcher's business (an arrow, or a Create Big Cannons mount it aims and fires by
 * redstone); these are the rules every launcher shares: whom to shoot, how to aim a shot that falls, how often.
 * Turret kills train no skill (a machine).
 */
public final class Turrets {
    private Turrets() {}

    /**
     * A launcher's numbers. {@code range}: blocks to a target. {@code interval}: ticks between shots (or, for fire
     * control, between re-aims). {@code speed}: the round's muzzle speed in blocks per tick. {@code gravity}: blocks
     * per tick per tick it falls (0 for a flat shot).
     */
    public record Profile(double range, int interval, double speed, double gravity) {
        public Profile {
            if (range <= 0 || interval <= 0 || speed <= 0 || gravity < 0) throw new IllegalArgumentException("bad turret profile");
        }
    }

    /** The arrow turret: a bow's full draw (vanilla's 3 blocks a tick, arrows' gravity 0.05), once a second, 16 blocks. */
    public static final Profile ARROW = new Profile(16, 20, 3.0, 0.05);
    /**
     * Fire control for a CBC autocannon: 48 blocks, re-aimed four times a second. CBC's real muzzle speed depends on the
     * barrel; this is a flat-ish autocannon round, to be tuned in a pack run (#477).
     */
    public static final Profile CANNON = new Profile(48, 5, 4.0, 0.025);
    /** The coin turret (#505): the Coin Cannon's flat shot (gravity 0.01), a little quicker than the arrow turret, 16 blocks. */
    public static final Profile COIN = new Profile(16, 15, 2.5, 0.01);
    /**
     * The musket turret (#478): Iron's Arms' musket shot (18 blocks a tick, its bullets' gravity 0.05), so nearly flat,
     * out to 24 blocks; one shot every two seconds, a single barrel loaded between shots.
     */
    public static final Profile GUN = new Profile(24, 40, 18.0, 0.05);

    /**
     * Someone a turret might shoot: the offset from the muzzle to them, whether they are a raider, whether in sight,
     * whether they fly, and their health (for {@link Priority#STRONGEST}).
     */
    public record Candidate(double dx, double dy, double dz, boolean raider, boolean visible, boolean flier, double health) {
        public Candidate(double dx, double dy, double dz, boolean raider, boolean visible) {
            this(dx, dy, dz, raider, visible, false, 0);
        }

        double distSq() { return dx * dx + dy * dy + dz * dz; }
    }

    /**
     * Whom a turret shoots first, set on its card in the Command Post (docs/plans/command-post-rts.md §3, #1924). Ties
     * fall to raiders, then the nearest, under every priority.
     */
    public enum Priority {
        /** An invasion's army before any other hostile (the default). */
        RAIDERS,
        /** Whoever is nearest. */
        NEAREST,
        /** Fliers first: the answer to Storm Night's fliers before the storm lens. */
        FLIERS,
        /** The most health first: the leader, the ravager, the ogre at the gate. */
        STRONGEST;

        /** The next priority round, as the card's peg steps. */
        public Priority next() { return values()[(ordinal() + 1) % values().length]; }
    }

    /**
     * The index of the candidate to shoot, or -1: only those in sight and within {@code range}; raiders (an invasion's
     * army) before any other hostile; then the nearest.
     */
    public static int pick(List<Candidate> candidates, double range) {
        return pick(candidates, range, Priority.RAIDERS);
    }

    /** As {@link #pick(List, double)}, first by {@code priority}. */
    public static int pick(List<Candidate> candidates, double range, Priority priority) {
        int best = -1;
        for (int i = 0; i < candidates.size(); i++) {
            Candidate c = candidates.get(i);
            if (!c.visible() || c.distSq() > range * range) continue;
            if (best < 0 || better(c, candidates.get(best), priority)) best = i;
        }
        return best;
    }

    private static boolean better(Candidate a, Candidate b, Priority priority) {
        switch (priority) {
            case FLIERS -> {
                if (a.flier() != b.flier()) return a.flier();
            }
            case STRONGEST -> {
                if (a.health() != b.health()) return a.health() > b.health();
            }
            case NEAREST -> {
                return a.distSq() < b.distSq();
            }
            case RAIDERS -> {
            }
        }
        if (a.raider() != b.raider()) return a.raider();
        return a.distSq() < b.distSq();
    }

    /**
     * An aim in Minecraft's angles: {@code yaw} as an entity's yRot (0 faces +Z, 90 faces -X), {@code elevation} in
     * degrees above level (an entity's xRot is its negative).
     */
    public record Aim(float yaw, float elevation) {
        /** The entity xRot for this aim (positive looks down). */
        public float xRot() { return -elevation; }
    }

    /**
     * The aim that puts a round of {@code speed} and {@code gravity} on a target at offset (dx, dy, dz), on the low
     * (direct) arc; {@code null} when the target is out of the round's reach. Drag is left out: at a turret's range an
     * arrow loses under a tenth of its speed, and the low arc forgives it.
     */
    public static Aim aim(double dx, double dy, double dz, double speed, double gravity) {
        double flat = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        if (flat < 1e-6) return new Aim(yaw, dy >= 0 ? 90f : -90f);
        if (gravity <= 0) return new Aim(yaw, (float) Math.toDegrees(Math.atan2(dy, flat)));
        double v2 = speed * speed;
        double disc = v2 * v2 - gravity * (gravity * flat * flat + 2 * dy * v2);
        if (disc < 0) return null;
        double tan = (v2 - Math.sqrt(disc)) / (gravity * flat);
        return new Aim(yaw, (float) Math.toDegrees(Math.atan(tan)));
    }

    /**
     * A structure's trap turret (#1197): ticks from its tell (a click and a puff of dust) to its shot. The shot goes
     * where the tell aimed, so a player who reads the tell and moves is missed (the boss brief's fairness rule).
     */
    public static final int TRAP_TELL = 10;

    /** Half the angle, in degrees, of the cone before a trap's face in which it sees a player for itself. */
    public static final double TRAP_CONE = 35;

    /** Half the angle of the trap's front, in degrees: a plate or tripwire sets it on whoever stands there. */
    public static final double TRAP_FRONT = 90;

    /**
     * Whether the offset (dx, dy, dz) from a trap's muzzle lies within {@code halfAngle} degrees of the level direction
     * (fx, fz) its face points. A point on the muzzle itself counts as in front.
     */
    public static boolean inCone(double dx, double dy, double dz, double fx, double fz, double halfAngle) {
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz), face = Math.sqrt(fx * fx + fz * fz);
        if (len < 1e-6) return true;
        if (face < 1e-6) return false;
        return (dx * fx + dz * fz) / (len * face) >= Math.cos(Math.toRadians(halfAngle)) - 1e-9;
    }

    /** Whether a turret that last fired at {@code last} may fire at {@code now} (game ticks). */
    public static boolean ready(long now, long last, int interval) {
        return now - last >= interval || now < last;   // a clock that went back (a /time set) never jams it
    }
}
