package com.cybersicilian.exile_frontier.boss.hundredcar;

import com.cybersicilian.exile.rules.boss.TrainPath;
import com.cybersicilian.exile.rules.boss.TrainRules;
import com.cybersicilian.exile.rules.boss.TrainSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One running train's head (docs/bosses/30-hundredcar.md § The path buffer, #3078): where it is, which way it runs
 * and what it is doing. The head steers; every car only follows. Each tick the head goes one step toward its goal,
 * turning no faster than its turn rate, and that step is laid into its piece's {@link TrainPath}.
 */
final class HundredcarDrive {
    /** What a head is doing. */
    enum Mode {
        /** The summon: thumps, then one long arc over the charge. */
        THUMP, RISE,
        /** Swimming under the ground round its quarry. */
        CRUISE,
        /** Breach: the crest holds under the ring; then the arc out of it and the dive. */
        BREACH_TELL, BREACH,
        /** Run the Line: the furrow drawn ahead; then the run along it. */
        RUN_TELL, RUN,
        /** Hairpin: the head lifts and swings wide; then the turn back on itself. */
        HAIRPIN_TELL, HAIRPIN,
        /** Undercut: the crest circles one player and the circle heaves. */
        UNDERCUT,
        /** The Coil: a ring round the group, drawn into a spiral. */
        COIL,
        /** A new head rears over the cut and slams it. */
        SLAM_TELL,
        /** Nobody left in the leash: it dives away. */
        LEAVE
    }

    final TrainSet.Piece piece;
    Vec3 pos, dir;
    Mode mode = Mode.CRUISE;
    /** Ticks in this mode. */
    int ticks;
    /** Whom it hunts, the spot its attack is aimed at (a ring's middle, a line's start), and the line's way. */
    @Nullable UUID quarry;
    Vec3 mark = Vec3.ZERO, way = new Vec3(0.0, 0.0, 1.0);
    /** Its rise and fall through a breach, blocks a tick; the angle of its swim round its quarry. */
    double lift, orbit;
    /** Breaches left in this attack (the Bore's Double Breach), and who this attack has already struck. */
    int again;
    final Set<UUID> struck = new HashSet<>();
    @Nullable TrainRules.Coil coil;

    HundredcarDrive(TrainSet.Piece piece, Vec3 pos, Vec3 dir) {
        this.piece = piece;
        this.pos = pos;
        this.dir = dir.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : dir.normalize();
    }

    void go(Mode to) {
        mode = to;
        ticks = 0;
        struck.clear();
    }

    /** Whether the whole train is brought up to the surface by what its head does: a hairpin, the Coil. */
    boolean surfaced() {
        return mode == Mode.HAIRPIN_TELL || mode == Mode.HAIRPIN || mode == Mode.COIL;
    }

    /** Whether it may start an attack: swimming, nothing else in hand. */
    boolean free() {
        return mode == Mode.CRUISE;
    }

    /** One step of {@code speed} blocks toward {@code goal}, turning at most {@code turn} degrees. */
    void toward(Vec3 goal, double speed, double turn) {
        Vec3 want = goal.subtract(pos);
        if (want.lengthSqr() > 1.0E-6) dir = turned(dir, want.normalize(), turn);
        move(dir.scale(speed));
    }

    /** One step straight to {@code to}, facing along it: a scripted path (an arc, the Coil). */
    void to(Vec3 to) {
        Vec3 step = to.subtract(pos);
        if (step.lengthSqr() > 1.0E-6) dir = step.normalize();
        move(step);
    }

    private void move(Vec3 step) {
        pos = pos.add(step);
        piece.path().advance(new TrainPath.Point(pos.x, pos.y, pos.z));
    }

    /** {@code from} turned toward {@code to} by at most {@code degrees}; both unit vectors. */
    static Vec3 turned(Vec3 from, Vec3 to, double degrees) {
        double dot = Math.max(-1.0, Math.min(1.0, from.dot(to)));
        double angle = Math.toDegrees(Math.acos(dot));
        if (angle <= degrees) return to;
        if (angle > 179.0) to = new Vec3(-from.z, 0.0, from.x).add(0.0, 1.0E-3, 0.0).normalize(); // straight back: turn aside first
        double t = degrees / angle;
        Vec3 mix = from.scale(1.0 - t).add(to.scale(t));
        return mix.lengthSqr() < 1.0E-9 ? from : mix.normalize();
    }
}
