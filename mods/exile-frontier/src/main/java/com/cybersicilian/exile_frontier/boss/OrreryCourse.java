package com.cybersicilian.exile_frontier.boss;

import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Where the Gale Orrery flies (Ian, 2026-12-03: fights that don't feel flat; it had hung eleven blocks up, turning like
 * a turret). It comes down into the fight and travels: low over the party, its plumb bob in a sword's reach, it glides an
 * epicycle round the party's middle, a big slow circle with a quick loop riding on it, so it is never where it was and
 * always near someone. Between the links of a string it glides to the next move's mark ({@link #glideTo}); for its big
 * move it rises out of reach ({@link #rise}) and comes back down after; and after a heavy move it settles low and askew
 * ({@link #settle}), its storm glass at head height, the window to punish it. A move that carries it itself (the low
 * pass) or plants it (a sweep, a downdraft) holds its ground here, and only its height is eased. Server side.
 */
final class OrreryCourse {
    /** Its feet over the party's ground while it glides: the bob hangs about 2.5 blocks up. */
    static final double HOVER = 3.25;
    /** Its feet over the ground while it settles: the bob on the ground, the glass at head height. */
    static final double LOW = 0.75;
    /** The big circle round the party's middle, by phase, and the loop riding on it. */
    private static final double DEFERENT = 7.0;
    private static final double DEFERENT_LATER = 8.5;
    private static final double EPICYCLE = 2.5;
    /** Ticks a lap of the big circle takes; the loop goes round four times a lap. */
    private static final int LAP = 400;
    /** Blocks a tick at most: gliding, gliding to a mark, and climbing or sinking. */
    private static final double GLIDE = 0.3;
    private static final double DART = 0.45;
    private static final double CLIMB = 0.25;
    /** Degrees a tick it turns toward its target while it glides. */
    private static final float TURN = 6.0F;

    private final GaleOrreryEntity orrery;
    /** The party's ground, as their feet stand on it. */
    private double groundY = Double.NaN;
    private double lift;
    private @Nullable Vec3 mark;
    private int markTicks;
    private int settle;

    OrreryCourse(GaleOrreryEntity orrery) {
        this.orrery = orrery;
    }

    /** The party's ground under it: where its tells are drawn. */
    Vec3 ground() {
        return new Vec3(orrery.getX(), Double.isNaN(groundY) ? orrery.getY() - HOVER : groundY, orrery.getZ());
    }

    double groundY() {
        return ground().y;
    }

    /** Glides to stand {@link #HOVER} over {@code at} within {@code ticks}, between a string's links. */
    void glideTo(Vec3 at, int ticks) {
        mark = at;
        markTicks = ticks;
    }

    /** Rises {@code by} blocks over its glide (its big move), until {@link #land}. */
    void rise(double by) {
        lift = by;
    }

    void land() {
        lift = 0.0;
    }

    /** Sinks low and hangs there {@code ticks}: its lull, the window to punish it. */
    void settle(int ticks) {
        settle = Math.max(settle, ticks);
        mark = null;
    }

    boolean settling() {
        return settle > 0;
    }

    /** Ends a lull and a glide at once (a phase, its death). */
    void reset() {
        settle = 0;
        mark = null;
        lift = 0.0;
    }

    /**
     * Server, each tick of the fight it carries itself: glides on its course, or holds its ground ({@code held}) while
     * a move plants it, easing only its height.
     */
    void tick(@Nullable LivingEntity target, boolean held) {
        List<Player> party = orrery.playersInReach();
        Vec3 middle = middle(party, target);
        if (middle != null) groundY = middle.y;
        if (settle > 0) settle--;
        Vec3 at = orrery.position();
        Vec3 goal;
        double speed = GLIDE;
        if (held || settle > 0 || middle == null) {
            goal = new Vec3(at.x, 0.0, at.z);
        } else if (mark != null && markTicks-- > 0) {
            goal = mark;
            speed = DART;
        } else {
            mark = null;
            goal = epicycle(middle);
        }
        double y = groundY() + (settle > 0 ? LOW : HOVER + lift);
        Vec3 flat = new Vec3(goal.x - at.x, 0.0, goal.z - at.z);
        double d = flat.length();
        Vec3 want = d < 1.0E-3 ? Vec3.ZERO : flat.scale(Math.min(speed, d * 0.15) / d);
        double climb = Mth.clamp((y - at.y) * 0.2, -CLIMB, CLIMB);
        Vec3 now = orrery.getDeltaMovement();
        orrery.setDeltaMovement(now.x + (want.x - now.x) * 0.3, now.y + (climb - now.y) * 0.4, now.z + (want.z - now.z) * 0.3);
        if (!held && target != null && !orrery.windingUp()) face(target.position()); // a wind-up holds its facing
    }

    /** Where the epicycle puts it now: the big circle round the party's middle, the loop riding on it, by world time. */
    private Vec3 epicycle(Vec3 middle) {
        double t = orrery.level().getGameTime() + orrery.getId() * 37L;
        double big = t * Mth.TWO_PI / LAP;
        double loop = big * 4.0;
        double r = orrery.phase() >= 2 ? DEFERENT_LATER : DEFERENT;
        return new Vec3(middle.x + Math.cos(big) * r + Math.cos(loop) * EPICYCLE, 0.0,
                middle.z + Math.sin(big) * r + Math.sin(loop) * EPICYCLE);
    }

    /** The middle of the party in reach (their feet), or its target's feet, or null with nobody. */
    private static @Nullable Vec3 middle(List<Player> party, @Nullable LivingEntity target) {
        if (party.isEmpty()) return target == null ? null : target.position();
        Vec3 sum = Vec3.ZERO;
        for (Player p : party) sum = sum.add(p.position());
        return sum.scale(1.0 / party.size());
    }

    /** Turns its front a little toward {@code at}: the model faces what it will strike next. */
    void face(Vec3 at) {
        float want = (float) (Mth.atan2(at.z - orrery.getZ(), at.x - orrery.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float yaw = Mth.approachDegrees(orrery.getYRot(), want, TURN);
        orrery.setYRot(yaw);
        orrery.setYBodyRot(yaw);
        orrery.setYHeadRot(yaw);
    }
}
