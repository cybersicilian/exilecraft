package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.thrummother.ThrumRig.Act;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Her Charge (docs/bosses/04-thrummother.md § Attacks): she lifts and faces one player ({@link #WINDUP}, a rising
 * whine) while a 3-wide lane of wax dust scrapes along the floor to the wall, or to the first solid block in its way,
 * and stays fixed. Then she charges down it at {@link #SPEED} and pulls up at its end without touching what stopped
 * it; anyone in the lane takes 30% and is thrown sideways out of it. She wheels round ({@link #TURN}, no extra damage
 * taken) and flies back to the dance floor. The double charge (phase two) scrapes a second lane while she wheels and
 * runs it too. The charge is a dodge, not an opening: her windows are the dances.
 *
 * <p>In the Royal Chamber a lane that ends at the wall bleeds a 3 x 3 honey patch from the comb there, which stays all
 * fight ({@link ThrumChamber#patch}, #2580); one that ends at a pillar adds nothing.
 */
final class ThrumCharge {
    static final int WINDUP = 30, TURN = 20;
    static final double SPEED = 1.2, HALF = 1.5, LIFT = 1.0, SHORT = 1.5, THROW = 1.0;
    static final float HIT = 1.0F;

    enum Step { WINDUP, RUN, TURN, HOME }

    private final ThrummotherEntity queen;
    private @Nullable Step step;
    private int t, runs;
    private Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
    private @Nullable Leap home;
    private final Set<UUID> hit = new HashSet<>();

    ThrumCharge(ThrummotherEntity queen) {
        this.queen = queen;
    }

    boolean running() {
        return step != null;
    }

    /** True while she is off the floor (the wing blur). */
    boolean flying() {
        return step != null;
    }

    /** True while she wheels round: the turn takes no extra damage. */
    boolean turning() {
        return step == Step.TURN;
    }

    /** A charge at {@code target}; {@code runs} 2 for the double. */
    void start(ServerLevel level, Player target, int runs) {
        this.runs = runs;
        lane(level, target.position());
        step = Step.WINDUP;
        t = 0;
        queen.act(Act.CHARGE_WINDUP);
        ThrumRig.sound(level, queen.position(), "charge_windup", 2.0F, 0.6F);
    }

    void stop() {
        if (step != null) Leap.release(queen);
        step = null;
        home = null;
    }

    /** The lane from where she hovers toward {@code at}, out to the wall or short of the first solid block. */
    private void lane(ServerLevel level, Vec3 at) {
        from = new Vec3(queen.getX(), queen.centre().y, queen.getZ()); // on the floor: the lift is added as she hovers
        Vec3 dir = new Vec3(at.x - from.x, 0.0, at.z - from.z);
        if (dir.lengthSqr() < 1.0E-4) dir = ThrumDance.along(queen.getRandom().nextInt(ThrumDance.SPOKES));
        dir = dir.normalize();
        Vec3 c = queen.centre();
        double reach = 0.0;
        for (double d = 0.5; d < ThrummotherEntity.WALL * 2.0; d += 0.5) {
            Vec3 p = from.add(dir.scale(d));
            if (Math.hypot(p.x - c.x, p.z - c.z) > ThrummotherEntity.WALL - SHORT) break;
            BlockPos b = BlockPos.containing(p.x, from.y + LIFT + 0.5, p.z);
            if (!level.getBlockState(b).getCollisionShape(level, b).isEmpty()) {
                reach = Math.max(0.0, d - SHORT);
                break;
            }
            reach = d;
        }
        to = from.add(dir.scale(reach));
        queen.face(to);
    }

    void tick(ServerLevel level) {
        if (step == null) return;
        t++;
        switch (step) {
            case WINDUP -> {
                new GroundLane(from, to, HALF, ThrumRig.WAX_DUST).draw(level, t / (double) WINDUP);
                Vec3 up = from.add(0.0, LIFT * Math.min(1.0, t / 10.0), 0.0);
                hover(up);
                if (t >= WINDUP) {
                    step = Step.RUN;
                    t = 0;
                    hit.clear();
                    ThrumRig.sound(level, queen.position(), "charge", 2.0F, 1.0F);
                }
            }
            case RUN -> {
                double length = from.distanceTo(to);
                double d = Math.min(length, t * SPEED);
                Vec3 at = length < 1.0E-3 ? from : from.lerp(to, d / length);
                hover(at.add(0.0, LIFT, 0.0));
                strike(level, at);
                if (d >= length) {
                    step = Step.TURN;
                    t = 0;
                    queen.act(Act.CHARGE_TURN);
                    ThrumRig.sound(level, queen.position(), "charge_turn", 1.6F, 0.8F);
                    BossImpact.shake(level, at, 12.0, 0.25F, 6);
                    queen.chamber().patch(level, to);
                    if (--runs > 0) {
                        Player next = queen.target();
                        if (next != null) lane(level, next.position());
                        else runs = 0;
                    }
                }
            }
            case TURN -> {
                if (runs > 0) new GroundLane(from, to, HALF, ThrumRig.WAX_DUST).draw(level, t / (double) TURN);
                hover(queen.position());
                if (t >= TURN) {
                    t = 0;
                    if (runs > 0) {
                        step = Step.RUN;
                        hit.clear();
                        queen.act(Act.CHARGE_WINDUP);
                        ThrumRig.sound(level, queen.position(), "charge", 2.0F, 1.0F);
                    } else {
                        step = Step.HOME;
                        home = Leap.hop(queen.position(), queen.centre());
                    }
                }
            }
            case HOME -> {
                if (home == null || t >= home.ticks()) {
                    stop();
                    return;
                }
                home.carry(queen, t);
            }
        }
    }

    private void hover(Vec3 at) {
        queen.noPhysics = true;
        queen.setNoGravity(true);
        queen.setDeltaMovement(Vec3.ZERO);
        queen.setPos(at.x, at.y, at.z);
        queen.hasImpulse = true;
    }

    /** Anyone in the lane where she passes: 30%, thrown sideways out of it, never on along it into the wall. */
    private void strike(ServerLevel level, Vec3 at) {
        Vec3 dir = to.subtract(from);
        if (dir.lengthSqr() < 1.0E-4) return;
        dir = new Vec3(dir.x, 0.0, dir.z).normalize();
        for (Player p : queen.players(ThrummotherEntity.PRESENT)) {
            Vec3 off = p.position().subtract(at);
            double along = off.x * dir.x + off.z * dir.z, side = off.x * dir.z - off.z * dir.x;
            if (Math.abs(along) > 1.6 || Math.abs(side) > HALF + 0.3 || Math.abs(off.y) > 2.5 || !hit.add(p.getUUID())) continue;
            if (queen.director().inGrace(p.getUUID(), level.getGameTime())) continue;
            Vec3 out = new Vec3(dir.z, 0.0, -dir.x).scale(side >= 0.0 ? 1.0 : -1.0);
            queen.strike(p, "thrummother_charge", HIT, out, THROW);
        }
    }
}
