package com.cybersicilian.exile_frontier.boss.foreman;

import com.cybersicilian.exile_frontier.boss.foreman.ForemanRig.Head;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Crane Foreman's four heads (docs/bosses/14-crane-foreman.md § Model, the chalk and the lever, #3000): where each
 * shoulder stands, whom each has chalked, its strike path as a segment, the knot test and which heads have gone limp.
 * One place answers "did these two cross?" ({@link #crosses}).
 *
 * <p><b>The chalk.</b> Whatever a head strikes carries that head's chalk, and the head goes on hunting it; a target
 * keeps one head's chalk at a time, a newer strike overwriting it. A miss chalks nothing, but leaves the chalk on the
 * spot it was aimed at for {@link #SPOT_TICKS} (the plan's one-player rule: a lone player knots a pair by stepping off
 * the spot the second head still aims at).
 *
 * <p><b>The lever</b> is a condition, never a recipe: two heads striking in one window knot when their strike paths,
 * shoulder to aim, pass within {@link #KNOT_GAP} blocks on the sand. Left shoulders sit at the slew's left, right at its
 * right, so two chalked targets who swap sides make the paths cross whatever they are (players, a servant, an armour
 * stand riding a contraption).
 */
final class ForemanBooms {
    /** Strike paths this near each other, flat on the sand, foul and lock. */
    static final double KNOT_GAP = 1.5;
    /** How far a shoulder stands off the slew's middle, sideways and fore or aft. */
    static final double SHOULDER_SIDE = 2.0, SHOULDER_FORE = 1.5;
    /** Ticks a missed strike's chalk stays on the spot it aimed at. */
    static final int SPOT_TICKS = 60;

    private final Map<Head, UUID> chalk = new EnumMap<>(Head.class);
    private final Map<Head, Vec3> spot = new EnumMap<>(Head.class);
    private final Map<Head, Long> spotUntil = new EnumMap<>(Head.class);
    private final Set<Head> limp = java.util.EnumSet.noneOf(Head.class);
    /** Pairs that have knotted, in order (Hollow's counter: the same pair twice running is never sent again). */
    private final List<Set<Head>> knots = new ArrayList<>();
    private final Set<Set<Head>> barred = new HashSet<>();

    // ---- geometry: pure, for the GameTests ----

    /** Where {@code head}'s shoulder stands, for a crane at {@code at} facing {@code yaw} (degrees, Minecraft's). */
    static Vec3 shoulder(Vec3 at, float yaw, Head head) {
        Vec3 fwd = Vec3.directionFromRotation(0.0F, yaw);
        Vec3 left = new Vec3(fwd.z, 0.0, -fwd.x);
        return at.add(fwd.scale(head.front() ? SHOULDER_FORE : -SHOULDER_FORE)).add(left.scale(-head.side * SHOULDER_SIDE));
    }

    /** The least distance between segments a0–a1 and b0–b1, flat on the sand (y ignored). */
    static double gap(Vec3 a0, Vec3 a1, Vec3 b0, Vec3 b1) {
        double ax = a0.x, az = a0.z, ux = a1.x - ax, uz = a1.z - az;
        double bx = b0.x, bz = b0.z, vx = b1.x - bx, vz = b1.z - bz;
        double den = ux * vz - uz * vx;
        if (Math.abs(den) > 1.0E-9) {
            double t = ((bx - ax) * vz - (bz - az) * vx) / den, s = ((bx - ax) * uz - (bz - az) * ux) / den;
            if (t >= 0 && t <= 1 && s >= 0 && s <= 1) return 0.0;
        }
        return Math.min(Math.min(toSegment(a0, b0, b1), toSegment(a1, b0, b1)),
                Math.min(toSegment(b0, a0, a1), toSegment(b1, a0, a1)));
    }

    private static double toSegment(Vec3 p, Vec3 s0, Vec3 s1) {
        double vx = s1.x - s0.x, vz = s1.z - s0.z, len = vx * vx + vz * vz;
        double t = len < 1.0E-9 ? 0.0 : Mth.clamp(((p.x - s0.x) * vx + (p.z - s0.z) * vz) / len, 0.0, 1.0);
        double dx = p.x - (s0.x + vx * t), dz = p.z - (s0.z + vz * t);
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** The lever: two strike paths struck in one window knot when they pass within {@link #KNOT_GAP}. */
    static boolean crosses(Vec3 a0, Vec3 a1, Vec3 b0, Vec3 b1) {
        return gap(a0, a1, b0, b1) <= KNOT_GAP;
    }

    // ---- the chalk ----

    /** {@code head} struck {@code target}: it carries that head's chalk now, and no other head's. */
    void chalk(Head head, Entity target) {
        chalk.values().removeIf(id -> id.equals(target.getUUID()));
        chalk.put(head, target.getUUID());
        spot.remove(head);
    }

    /** {@code head} missed: its chalk lies on the spot it aimed at for {@link #SPOT_TICKS}. */
    void miss(Head head, Vec3 aimed, long now) {
        spot.put(head, aimed);
        spotUntil.put(head, now + SPOT_TICKS);
    }

    @Nullable UUID chalked(Head head) {
        return chalk.get(head);
    }

    /** Which head's chalk {@code target} carries, or null. */
    @Nullable Head chalkOf(Entity target) {
        for (Map.Entry<Head, UUID> e : chalk.entrySet()) if (e.getValue().equals(target.getUUID())) return e.getKey();
        return null;
    }

    /** What {@code head} hunts: its chalked target if it stands in the yard, else the spot its chalk lies on, else null. */
    @Nullable Vec3 aim(ServerLevel level, Head head) {
        UUID id = chalk.get(head);
        if (id != null) {
            Entity e = level.getEntity(id);
            if (e != null && e.isAlive()) return e.position();
            chalk.remove(head);
        }
        Long until = spotUntil.get(head);
        if (until != null && until >= level.getGameTime()) return spot.get(head);
        return null;
    }

    @Nullable Entity chalkedEntity(ServerLevel level, Head head) {
        UUID id = chalk.get(head);
        return id == null ? null : level.getEntity(id);
    }

    Map<Head, UUID> chalks() {
        return chalk;
    }

    // ---- limp ----

    boolean limp(Head head) {
        return limp.contains(head);
    }

    /** Its heads still working, in order. */
    List<Head> working() {
        List<Head> out = new ArrayList<>();
        for (Head h : Head.values()) if (!limp.contains(h)) out.add(h);
        return out;
    }

    /** Whether cutting {@code head}'s hoses may lame it: never the last two working heads (they spit and reseal). */
    boolean mayLame(Head head) {
        return !limp.contains(head) && working().size() > 2;
    }

    void lame(Head head) {
        limp.add(head);
        chalk.remove(head);
    }

    int limpMask() {
        int m = 0;
        for (Head h : limp) m |= h.bit();
        return m;
    }

    // ---- knots (Hollow's counter) ----

    /** Notes a knot of {@code a} and {@code b}; with {@code hollow}, the same pair twice running is barred for good. */
    void knotted(Head a, Head b, boolean hollow) {
        Set<Head> pair = Set.of(a, b);
        if (hollow && !knots.isEmpty() && knots.getLast().equals(pair)) barred.add(pair);
        knots.add(pair);
        if (knots.size() > 8) knots.removeFirst();
    }

    /** Whether Hollow has barred sending {@code a} and {@code b} together. */
    boolean barred(Head a, Head b) {
        return barred.contains(Set.of(a, b));
    }

    // ---- saving ----

    void save(CompoundTag tag) {
        tag.putInt("ForemanLimp", limpMask());
        CompoundTag c = new CompoundTag();
        for (Map.Entry<Head, UUID> e : chalk.entrySet()) c.putUUID(e.getKey().name, e.getValue());
        tag.put("ForemanChalk", c);
    }

    void load(CompoundTag tag) {
        limp.clear();
        int m = tag.getInt("ForemanLimp");
        for (Head h : Head.values()) if ((m & h.bit()) != 0) limp.add(h);
        chalk.clear();
        CompoundTag c = tag.getCompound("ForemanChalk");
        for (Head h : Head.values()) if (c.hasUUID(h.name)) chalk.put(h, c.getUUID(h.name));
    }
}
