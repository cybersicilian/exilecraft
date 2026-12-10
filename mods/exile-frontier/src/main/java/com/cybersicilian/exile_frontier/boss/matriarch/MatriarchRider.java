package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.matriarch.MatriarchWeb.Spot;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Mode;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * How the Splinter Matriarch moves on her web ({@link MatriarchWeb}): hanging under a strand, she dwells, then crawls
 * along it to the knot, across the hub ring and out along another; off it, she climbs a silk line straight up to the
 * nearest strand standing. She grips the point she makes for and her body hangs {@link SplinterMatriarchEntity#HANG}
 * under it.
 */
final class MatriarchRider {
    /** Blocks a tick: crawling on a strand, and climbing a silk line to one. */
    private static final double CRAWL = 0.18, CLIMB = 0.3;
    /** Ticks she dwells at a spot before crawling on. */
    private static final int DWELL_MIN = 80, DWELL_MAX = 140;

    /** A point she makes for, with the strand she is on while she makes for it. */
    private record Step(Vec3 at, int strand) {}

    private final SplinterMatriarchEntity her;
    private final MatriarchWeb web;
    private final Deque<Step> path = new ArrayDeque<>();
    /** The strand she is on (riding) or making for (climbing, or crossing the knot to it), and how far along it. */
    private int strand = -1;
    private double along, goalAlong;
    private int dwell;
    private @Nullable Vec3 climbTo;

    MatriarchRider(SplinterMatriarchEntity her, MatriarchWeb web) {
        this.her = her;
        this.web = web;
    }

    int strand() {
        return strand;
    }

    boolean crawling() {
        return !path.isEmpty();
    }

    /** She has let go of the web (a drop, a fall). */
    void off() {
        path.clear();
        strand = -1;
        climbTo = null;
    }

    /** A tick on the web. False when her strand is gone from under her. */
    boolean ride() {
        if (!web.whole(strand)) return false;
        if (her.windingUp()) {
            her.pose(true, false);
            return true;
        }
        Step next = path.peek();
        if (next != null) {
            strand = next.strand();
            Vec3 at = her.grip();
            Vec3 to = next.at();
            if (at.distanceTo(to) <= CRAWL) {
                her.setGrip(to);
                path.poll();
                if (path.isEmpty()) {
                    along = goalAlong;
                    dwell = DWELL_MIN + her.getRandom().nextInt(DWELL_MAX - DWELL_MIN + 1);
                }
            } else {
                her.setGrip(at.add(to.subtract(at).normalize().scale(CRAWL)));
                her.face(to);
            }
            her.pose(true, true);
            return true;
        }
        her.pose(true, false);
        LivingEntity target = her.getTarget();
        if (target != null) her.face(target.position());
        if (--dwell <= 0 && her.phase() < 2) plan(); // in phase two she moves only by shattering (MatriarchSwarm)
        return true;
    }

    /** She takes hold of strand {@code i} at {@code s} (a shatter-run or her reform ends there) and dwells. */
    void mount(int i, double s) {
        path.clear();
        climbTo = null;
        strand = i;
        along = s;
        dwell = DWELL_MIN;
        her.setGrip(web.strand(i).at(s));
    }

    /** Picks another strand (or this one when it's the last) and a point on it, and sets out there by the knot. */
    private void plan() {
        int goal = web.pick(her.getRandom(), strand);
        if (goal < 0) return;
        MatriarchWeb.Strand cur = web.strand(strand), to = web.strand(goal);
        goalAlong = 2.0 + her.getRandom().nextDouble() * Math.max(0.0, to.length() - 4.0);
        path.clear();
        boolean sameSide = goal == strand && (along <= cur.lowLength()) == (goalAlong <= cur.lowLength());
        if (!sameSide) {
            path.add(new Step(cur.knot, strand));
            if (goal != strand) path.add(new Step(to.knot, goal));
        }
        path.add(new Step(to.at(goalAlong), goal));
    }

    /** Her strand is gone: she clings and crawls to another's knot point. False with none standing. */
    boolean cling() {
        return cling(web.pick(her.getRandom(), strand));
    }

    /** She clings to strand {@code other} (her second line, straddling in Hollow) and crawls onto it by the knot. */
    boolean cling(int other) {
        if (other < 0 || other == strand) return false;
        MatriarchWeb.Strand to = web.strand(other);
        path.clear();
        path.add(new Step(to.knot, other));
        goalAlong = to.lowLength();
        strand = other;
        return true;
    }

    /** Strand {@code i} is down: she stops her crawl short of it and thinks again. */
    void cut(int i) {
        List<Step> keep = new ArrayList<>();
        for (Step s : path) {
            if (s.strand() == i) break;
            keep.add(s);
        }
        if (keep.size() == path.size()) return;
        path.clear();
        path.addAll(keep);
        if (path.isEmpty()) dwell = 10;
    }

    /** Sets out up a silk line to the strand standing nearest {@code from}. False (she stays down) with none standing. */
    boolean climbFrom(ServerLevel level, Vec3 from) {
        Spot spot = web.nearest(from);
        path.clear();
        if (spot == null) {
            off();
            return false;
        }
        strand = spot.strand();
        along = spot.s();
        climbTo = web.strand(strand).at(along);
        level.playSound(null, her.getX(), her.getY(), her.getZ(), SoundEvents.TRIPWIRE_ATTACH, SoundSource.HOSTILE, 2.0F, 1.2F);
        return true;
    }

    /** A tick of the climb: the mode she is in after it (still climbing, on the web, or down with no web left). */
    Mode climb(ServerLevel level) {
        if (climbTo == null || !web.whole(strand)) {
            return climbFrom(level, her.position()) ? Mode.CLIMB : Mode.FLOOR;
        }
        Vec3 at = her.grip();
        if (at.distanceTo(climbTo) <= CLIMB) {
            her.setGrip(climbTo);
            dwell = DWELL_MIN / 2;
            her.pose(true, false);
            return Mode.RIDE;
        }
        her.setGrip(at.add(climbTo.subtract(at).normalize().scale(CLIMB)));
        her.pose(true, true);
        return Mode.CLIMB;
    }

    void save(CompoundTag tag) {
        tag.putInt("Strand", strand);
        tag.putDouble("Along", along);
        tag.putInt("Dwell", dwell);
    }

    /** Loaded on the web, she takes hold where she was. */
    void load(CompoundTag tag, boolean riding) {
        strand = tag.getInt("Strand");
        along = tag.getDouble("Along");
        dwell = tag.getInt("Dwell");
        if (riding && web.whole(strand)) her.setGrip(web.strand(strand).at(along));
    }

    /** Whether peg {@code peg} at {@code at} is gone (killed, or never placed) while its chunk is loaded. */
    static boolean missing(ServerLevel level, @Nullable UUID peg, Vec3 at) {
        if (peg == null) return true;
        return level.areEntitiesLoaded(ChunkPos.asLong(BlockPos.containing(at))) && level.getEntity(peg) == null;
    }

    /** A line of particles along a strand, low peg round the knot to the high. */
    static void dust(ServerLevel level, MatriarchWeb.Strand s, ParticleOptions particle, int each) {
        double length = s.length();
        for (double d = 0; d <= length; d += 0.75) {
            Vec3 p = s.at(d);
            level.sendParticles(particle, p.x, p.y, p.z, each, 0.05, 0.05, 0.05, 0.02);
        }
    }
}
