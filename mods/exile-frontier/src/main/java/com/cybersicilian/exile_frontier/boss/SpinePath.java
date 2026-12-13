package com.cybersicilian.exile_frontier.boss;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A path a head draws and a body follows (docs/bosses/13-sapper-leviathan.md § Build plan, "should become shared";
 * #2999): the head's way is kept as points a fixed step apart, each with whether the head was under the ground there,
 * and any length of body reads its place, its heading and its burrow off the path by how far behind the head it rides.
 * The Sapper Leviathan's rings ride it; the Crucible Wyrm's beads and the Mossback's burrow can.
 *
 * <p>Its sync is the head. Each side keeps its own path and feeds it the head's place every tick ({@link #advance}),
 * so nothing but the entity's own position crosses the wire; a head that jumps (it surfaces elsewhere) is laid out
 * straight again ({@link #lay}). Plain arithmetic, so a GameTest checks it without a world. The Hundredcar's
 * {@code TrainPath} (Exile Core's rules) is the same idea cut for cars and couplings.
 */
public final class SpinePath {
    private final double step, keep;
    /** Points {@link #step} apart along the path, newest first; the live head rides ahead of the first. */
    private final List<Vec3> points = new ArrayList<>();
    private final List<Boolean> under = new ArrayList<>();
    private Vec3 head = Vec3.ZERO;
    private boolean headUnder;

    /** A path resampled every {@code step} blocks that keeps {@code keep} blocks behind the head. */
    public SpinePath(double step, double keep) {
        this.step = step;
        this.keep = keep;
    }

    /** True until it is first laid. */
    public boolean empty() {
        return points.isEmpty();
    }

    /** Lays the whole path out straight: the head at {@code head}, the body running {@code back} (a unit way) from it. */
    public void lay(Vec3 head, Vec3 back, boolean under) {
        points.clear();
        this.under.clear();
        this.head = head;
        headUnder = under;
        for (double d = 0.0; d <= keep + step; d += step) {
            points.add(head.add(back.scale(d)));
            this.under.add(under);
        }
    }

    /** The head has moved to {@code to}: the path grows behind it, and what lies past its kept length is forgotten. */
    public void advance(Vec3 to, boolean under) {
        if (points.isEmpty()) {
            lay(to, new Vec3(0.0, 0.0, -1.0), under);
            return;
        }
        head = to;
        headUnder = under;
        Vec3 last = points.get(0);
        double gap = to.distanceTo(last);
        while (gap >= step) {
            last = last.add(to.subtract(last).scale(step / gap));
            points.add(0, last);
            this.under.add(0, under);
            gap -= step;
        }
        int most = Mth.ceil(keep / step) + 2;
        while (points.size() > most) {
            points.remove(points.size() - 1);
            this.under.remove(this.under.size() - 1);
        }
    }

    public Vec3 head() {
        return head;
    }

    /** Where the body is {@code arc} blocks of path behind the head (straight on past the path's end). */
    public Vec3 at(double arc) {
        if (points.isEmpty()) return head;
        double lead = head.distanceTo(points.get(0));
        if (arc <= lead) return lead < 1.0E-6 ? head : head.lerp(points.get(0), arc / lead);
        double along = (arc - lead) / step;
        int i = (int) along;
        if (i >= points.size() - 1) {
            Vec3 end = points.get(points.size() - 1);
            if (points.size() < 2) return end;
            Vec3 way = end.subtract(points.get(points.size() - 2));
            return way.lengthSqr() < 1.0E-8 ? end : end.add(way.normalize().scale((along - (points.size() - 1)) * step));
        }
        return points.get(i).lerp(points.get(i + 1), along - i);
    }

    /** Which way the body heads {@code arc} blocks behind the head: a unit way, toward the head. */
    public Vec3 way(double arc) {
        Vec3 d = at(Math.max(0.0, arc - step)).subtract(at(arc + step));
        return d.lengthSqr() < 1.0E-8 ? new Vec3(0.0, 0.0, 1.0) : d.normalize();
    }

    /** The heading {@code arc} blocks behind the head, as an entity's yaw in degrees. */
    public float yaw(double arc) {
        Vec3 w = way(arc);
        return (float) (Mth.atan2(w.z, w.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    /** Whether the head was under the ground where the body now is, {@code arc} blocks behind it. */
    public boolean under(double arc) {
        if (points.isEmpty()) return headUnder;
        double lead = head.distanceTo(points.get(0));
        if (arc <= lead) return headUnder;
        return under.get(Math.min(under.size() - 1, (int) ((arc - lead) / step)));
    }

    /** How far the head is, in a straight line, from the body {@code arc} blocks behind it. */
    public double span(double arc) {
        return head.distanceTo(at(arc));
    }

    /** Whether a body {@code length} long lies at full stretch: it spans at least {@code share} of its length. */
    public boolean stretched(double length, double share) {
        return span(length) >= share * length;
    }
}
