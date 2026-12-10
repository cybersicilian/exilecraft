package com.cybersicilian.exile.rules.boss;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * A rally (#733, {@code docs/bosses/aether-side-bosses.md} § The Sun Spirit): a struck projectile kept in the air from
 * player to player until it is ready, then driven home. This rule is the touch log, the cone pick and the arc; the
 * boss's code moves the projectile and decides what a drive does. General: any struck projectile can be rallied.
 *
 * <ul>
 *   <li><b>Touches.</b> Each strike by a player is a touch. Once the rally holds {@link Need#touches} touches made by
 *       at least {@link Need#players} different players it is <b>ready</b>; the next strike <b>drives</b> it.</li>
 *   <li><b>Frost</b> is the shown stage: one at the throw, one more per touch ({@link #frost()}).</li>
 *   <li><b>Melt</b> (optional): with {@code meltEvery} above zero, a touch is lost for every {@code meltEvery} ticks
 *       without a touch, the last touch first.</li>
 *   <li><b>Pass:</b> {@link #pick} chooses the receiver, the nearest other player within a cone round where the striker
 *       looks; {@link #arc} gives the launch that reaches them at a set speed under gravity.</li>
 * </ul>
 *
 * @param <P> a player's identity
 */
public final class RallyPass<P> {
    /** Half the cone a pass looks for a receiver in, in degrees. */
    public static final double CONE_DEGREES = 30;

    /** What a strike did. */
    public enum Touch {
        /** A touch; not yet ready. */
        RALLY,
        /** This touch made it ready: the next strike drives. */
        READY,
        /** It was ready: this strike drives it home. */
        DRIVE
    }

    /**
     * How many touches, by how many different players, make a rally ready.
     *
     * @param touches touches before the drive
     * @param players different players among them
     */
    public record Need(int touches, int players) {
        public Need {
            touches = Math.max(1, touches);
            players = Math.max(1, Math.min(players, touches));
        }

        /**
         * The Sun Spirit's scaling: an ice crystal wants two touches alone, three by two players in a group, four by
         * three from eight players; the great crystal of the Last Cold one touch more, by up to three players. Never
         * more different players than are fighting.
         */
        public static Need forGroup(int fighters, boolean great) {
            int n = Math.max(1, fighters);
            int touches = n == 1 ? 2 : n >= 8 ? 4 : 3;
            int players = n == 1 ? 1 : n >= 8 ? 3 : 2;
            if (great) {
                touches++;
                players = 3;
            }
            return new Need(touches, Math.min(players, n));
        }
    }

    private final Need need;
    private final int meltEvery;
    private final List<P> touches = new ArrayList<>();
    private long lastChange;
    private boolean driven;

    /** A rally thrown at {@code now}, ready at {@code need}, melting one touch per {@code meltEvery} ticks (0: never). */
    public RallyPass(Need need, int meltEvery, long now) {
        this.need = Objects.requireNonNull(need);
        this.meltEvery = Math.max(0, meltEvery);
        this.lastChange = now;
    }

    /** A strike by {@code who} at {@code now}. A driven rally takes no more touches (it answers {@link Touch#DRIVE}). */
    public Touch touch(P who, long now) {
        if (driven || ready()) {
            driven = true;
            lastChange = now;
            return Touch.DRIVE;
        }
        touches.add(who);
        lastChange = now;
        return ready() ? Touch.READY : Touch.RALLY;
    }

    /** Melts one touch if {@code meltEvery} ticks have passed without one; true if one melted. Never melts a drive. */
    public boolean melt(long now) {
        if (meltEvery == 0 || driven || touches.isEmpty() || now - lastChange < meltEvery) return false;
        touches.remove(touches.size() - 1);
        lastChange = now;
        return true;
    }

    /** Ready: enough touches by enough different players. */
    public boolean ready() {
        return touches.size() >= need.touches() && new HashSet<>(touches).size() >= need.players();
    }

    public boolean driven() {
        return driven;
    }

    /** The shown stage: one at the throw, one more per touch. */
    public int frost() {
        return 1 + touches.size();
    }

    public int touches() {
        return touches.size();
    }

    /** Different players among the touches. */
    public int players() {
        return new HashSet<>(touches).size();
    }

    /** Who made the last touch, or null before any. */
    public P last() {
        return touches.isEmpty() ? null : touches.get(touches.size() - 1);
    }

    public Need need() {
        return need;
    }

    /**
     * The receiver of a pass: the index of the nearest of {@code others} (offsets from the striker's eye to each other
     * player, {x, y, z}) within {@code coneDegrees} of {@code look}, or -1 for nobody in the cone.
     */
    public static int pick(double[] look, double[][] others, double coneDegrees) {
        double ll = Math.sqrt(look[0] * look[0] + look[1] * look[1] + look[2] * look[2]);
        if (ll == 0) return -1;
        double cos = Math.cos(Math.toRadians(coneDegrees));
        int best = -1;
        double bestDist = Double.MAX_VALUE;
        for (int i = 0; i < others.length; i++) {
            double[] o = others[i];
            double d = Math.sqrt(o[0] * o[0] + o[1] * o[1] + o[2] * o[2]);
            if (d == 0) continue;
            double c = (o[0] * look[0] + o[1] * look[1] + o[2] * look[2]) / (d * ll);
            if (c >= cos && d < bestDist) {
                best = i;
                bestDist = d;
            }
        }
        return best;
    }

    /**
     * The launch that carries a projectile over {@code offset} ({x, y, z}, start to end) at {@code speed} blocks a tick
     * along the ground, falling {@code gravity} blocks a tick per tick: {vx, vy, vz, ticks}. At least one tick.
     */
    public static double[] arc(double[] offset, double speed, double gravity) {
        double flat = Math.sqrt(offset[0] * offset[0] + offset[2] * offset[2]);
        double t = Math.max(1, Math.ceil(flat / Math.max(1e-6, speed)));
        double vx = offset[0] / t, vz = offset[2] / t;
        // Position after t ticks of explicit Euler (velocity applied, then gravity): y = vy*t - g*t*(t-1)/2.
        double vy = (offset[1] + gravity * t * (t - 1) / 2) / t;
        return new double[] {vx, vy, vz, t};
    }
}
