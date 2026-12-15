package com.cybersicilian.exile_frontier.boss.leviathan;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.leviathan.LeviathanRig.Act;
import com.cybersicilian.exile_frontier.boss.leviathan.SapperLeviathanEntity.Blow;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Phases two and three, loose (docs/bosses/13-sapper-leviathan.md § Phase two, § Phase three, #2999). Between blows it
 * swims under the yard, unhurt, its trailing chain throwing a furrow of sparks so its path always shows; it comes up for
 * each blow and stays up {@link #UP} ticks after, then pours back in.
 * <ul>
 *   <li><b>Breach</b> (the verb): two dust rings, where the head comes up (on its target) and where it goes back in,
 *   {@link #BREACH_SPAN} apart (30); it arcs out between them, belly 3 up, and at the apex hangs stretched 30 ticks,
 *   every seam open. 35% on either ring.</li>
 *   <li><b>Surface Strike</b>: a ring of cracks round a player (24); the head erupts and snaps along a 6-block lane.
 *   30%, then 30% on the lane.</li>
 *   <li><b>Chain Whip</b>: the chain lifts in a straight 24-block lane (25), never across a breach ring. 25%. At
 *   eight players a second whip follows at whoever stands farthest from the first.</li>
 *   <li><b>Coil</b>: it rings a cluster of players (radius 7; 6 alone, 9 at eight) and closes (40): its body is the
 *   ring, and the gap at its tail end, the only way out on foot, closes as it goes. 40%, knocked down. Shut tight:
 *   nothing opens.</li>
 *   <li><b>Retch</b>: three volleys of four from wherever its head is up. 15% each.</li>
 *   <li>Dissonant's <b>Twin Lunge</b>: both maws rear at two different players, each down its own lane; lanes that point
 *   apart and both run to their ends stretch it between them, the middle six seams open for 40 ticks. 30% each.</li>
 * </ul>
 */
final class LeviathanLoose {
    static final float BREACH = 1.0F, SURFACE = 0.86F, WHIP = 0.71F, COIL = 1.14F, RETCH = 0.43F, TWIN = 0.86F;
    /** Blocks between a breach's rings, its rings' radius and its arc's height; the strike's ring, lane and the whip. */
    static final double BREACH_SPAN = 14.0, RING = 2.5, ARC = 3.0, STRIKE_RING = 2.0, STRIKE_LANE = 6.0,
            WHIP_LONG = 24.0, WHIP_HALF = 1.0, TWIN_LANE = 12.0, SWIM = 0.35;
    static final int BREACH_TELL = 30, STRIKE_TELL = 24, WHIP_TELL = 25, TWIN_TELL = 24, MINOR = 40, UP = 40,
            OPEN_AT = 10, TWIN_OPEN = 40, VOLLEY_GAP = 15, WHIP_TWICE = 8, WHIP_GAP = 10;
    /** Half the coil's gap at its tail end when the ring first closes round, in degrees. */
    static final double GAP = 50.0;

    private final SapperLeviathanEntity worm;
    private boolean under;
    private int minor = 40, which, upFor;
    private @Nullable Leap leap;
    private int leapTick;
    private final Set<UUID> struck = new HashSet<>();
    /** The breach rings standing now: no whip lane lies across one. */
    private final List<Vec3> rings = new ArrayList<>();
    /** The coil closing now: its centre (null for none), radius and ticks into its tell. */
    private @Nullable Vec3 coilAt;
    private double coilRadius;
    private int coilTick;

    LeviathanLoose(SapperLeviathanEntity worm) {
        this.worm = worm;
    }

    private long now() {
        return worm.level().getGameTime();
    }

    /** Under the yard: unhurt, and it hits nothing. */
    boolean under() {
        return under;
    }

    /** It pours into the spoil, plates last. */
    void dive(ServerLevel level) {
        if (under) return;
        under = true;
        worm.act(Act.DIVE);
        LeviathanRig.sound(level, worm.position(), LeviathanRig.S_BURROW, 4.0F, 0.8F);
        level.sendParticles(LeviathanRig.fx(LeviathanRig.P_SPOIL), worm.getX(), worm.getY() + 0.5, worm.getZ(), 40, 2.0, 0.5, 2.0, 0.2);
    }

    /** It heaves up through the spoil where it is. */
    void surfaceHere(ServerLevel level) {
        if (!under) return;
        under = false;
        upFor = UP;
        worm.act(Act.SURFACE);
        LeviathanRig.sound(level, worm.position(), LeviathanRig.S_BURST, 4.0F, 0.8F);
        level.sendParticles(LeviathanRig.fx(LeviathanRig.P_SPOIL), worm.getX(), worm.getY() + 0.5, worm.getZ(), 40, 2.0, 0.5, 2.0, 0.3);
    }

    void cancel() {
        if (leap != null) Leap.release(worm);
        worm.setNoGravity(true);
        leap = null;
        coilAt = null;
        rings.clear();
        minor = Math.max(minor, 40);
    }

    void clear() {
        cancel();
        under = false;
    }

    /** Server: swims under toward its target, or picks its next blow. */
    void tick(ServerLevel level) {
        if (worm.windingUp() || leap != null || worm.openSeams() != 0) return;
        if (!under && upFor > 0 && --upFor == 0) dive(level);
        LivingEntity target = worm.getTarget();
        Player high = worm.pillared();
        if (high != null) target = high; // a pillar is just a taller target
        if (target == null || !target.isAlive()) return;
        if (under) swim(level, target.position());
        if (--minor > 0) return;
        boolean twin = worm.phase() >= 3;
        int pick = which++ % (twin ? 7 : 6);
        boolean fired = switch (pick) {
            case 1 -> surfaceStrike(level, target);
            case 2 -> whip(level, target);
            case 3 -> retch(level);
            case 5 -> coil(level, target);
            case 6 -> twinLunge(level);
            default -> breach(level, target);
        };
        if (!fired && pick != 0 && pick != 4) fired = breach(level, target);
        minor = fired ? MINOR : 10;
    }

    /** Under the floor toward {@code to}, its chain's furrow of sparks behind it. */
    private void swim(ServerLevel level, Vec3 to) {
        Vec3 d = LeviathanChain.flat(to.subtract(worm.position()));
        if (d.lengthSqr() > 4.0) {
            Vec3 step = d.normalize().scale(SWIM);
            worm.face(to);
            worm.place(worm.position().add(step));
        }
        if (worm.tickCount % 2 == 0) {
            Vec3 back = worm.position().subtract(worm.forward().scale(4.0));
            level.sendParticles(LeviathanRig.fx(LeviathanRig.P_CHAIN), back.x, back.y + 0.1, back.z, 3, 0.4, 0.05, 0.4, 0.05);
        }
        if (worm.tickCount % 40 == 0) LeviathanRig.sound(level, worm.position(), LeviathanRig.S_CHAIN_DRAG, 2.5F, 0.8F);
    }

    /** Server, every tick: the breach's arc, its seams open at the apex, and who its rings catch. */
    void tickHazards(ServerLevel level) {
        tickCoil(level);
        Leap l = leap;
        if (l == null) return;
        l.carry(worm, ++leapTick);
        if (leapTick == OPEN_AT) worm.open(LeviathanRig.ALL_SEAMS, LeviathanRig.STRETCH_LOOSE);
        if (leapTick < l.ticks()) return;
        Leap.release(worm);
        worm.setNoGravity(true);
        leap = null;
        ringBlow(level, l.to(), Blow.BREACH, BREACH);
        rings.clear();
        upFor = UP / 2;
    }

    private void ringBlow(ServerLevel level, Vec3 at, Blow blow, float weight) {
        for (Player p : worm.players()) {
            if (LeviathanChain.distance(p.position(), at) <= RING + 0.3 && struck.add(p.getUUID())) worm.strike(p, blow, weight, 1.0, at);
        }
        level.sendParticles(LeviathanRig.fx(LeviathanRig.P_SPOIL), at.x, at.y + 0.5, at.z, 40, 1.5, 0.5, 1.5, 0.3);
        BossImpact.shake(level, at, 24.0, 0.5F, 12);
        worm.churn(at, RING); // a breach craters the spoil where it comes up and where it goes in
    }

    // ---- the Breach ----

    private boolean breach(ServerLevel level, LivingEntity target) {
        int whole = BREACH_TELL + LeviathanRig.BREACH_TICKS;
        if (!worm.director().admit(target.getUUID(), now(), whole)) return false;
        Vec3 up = target.position();
        Vec3 way = LeviathanChain.flat(up.subtract(worm.position()));
        Vec3 dir = way.lengthSqr() < 1.0E-4 ? worm.forward() : way.normalize();
        Vec3 down = up.add(dir.scale(BREACH_SPAN));
        if (!under) dive(level);
        worm.place(new Vec3(up.x, worm.getY(), up.z));
        worm.face(down);
        rings.clear();
        rings.add(up);
        rings.add(down);
        LeviathanRig.sound(level, up, LeviathanRig.S_BURROW, 4.0F, 0.6F);
        worm.windUp(BREACH_TELL - 1, new GroundMark(down, RING, LeviathanRig.TELL), () -> {});
        worm.windUp(BREACH_TELL, new GroundMark(up, RING, LeviathanRig.TELL), () -> {
            under = false;
            worm.act(Act.BREACH);
            struck.clear();
            ringBlow(level, up, Blow.BREACH, BREACH);
            struck.clear();
            Vec3 from = worm.position();
            leap = new Leap(from, new Vec3(down.x, from.y, down.z), LeviathanRig.BREACH_TICKS, ARC);
            leapTick = 0;
        });
        return true;
    }

    // ---- the Surface Strike ----

    private boolean surfaceStrike(ServerLevel level, LivingEntity target) {
        if (!worm.director().admit(target.getUUID(), now(), STRIKE_TELL + 8)) return false;
        Vec3 at = target.position();
        if (!under) dive(level);
        worm.place(new Vec3(at.x, worm.getY(), at.z));
        worm.windUp(STRIKE_TELL, new GroundMark(at, STRIKE_RING, LeviathanRig.TELL), () -> {
            surfaceHere(level);
            worm.churn(at, STRIKE_RING);
            for (Player p : worm.players()) {
                if (LeviathanChain.distance(p.position(), at) <= STRIKE_RING + 0.3) worm.strike(p, Blow.SURFACE, SURFACE, 1.0, at);
            }
            Vec3 aim = target.isAlive() ? target.position() : at.add(worm.forward());
            worm.face(aim);
            Vec3 fwd = worm.forward();
            Vec3 end = at.add(fwd.scale(STRIKE_LANE));
            worm.act(Act.LUNGE);
            worm.windUp(8, SapperLeviathanEntity.lane(at, end, 1.0), () -> {
                for (Player p : worm.players()) {
                    if (SapperLeviathanEntity.inStrip(p.position(), at, fwd, STRIKE_LANE, 1.0)) worm.strike(p, Blow.SURFACE, SURFACE, 0.4, null);
                }
            });
        });
        return true;
    }

    // ---- the Chain Whip ----

    private boolean whip(ServerLevel level, LivingEntity target) {
        if (!worm.director().admit(target.getUUID(), now(), WHIP_TELL)) return false;
        if (under) surfaceHere(level);
        if (!whipAt(level, target, 0)) return false;
        if (worm.crowd() >= WHIP_TWICE) { // eight players: a second whip, at whoever stands farthest from the first
            Player other = null;
            for (Player p : worm.players()) {
                if (p != target && (other == null || p.distanceToSqr(target) > other.distanceToSqr(target))) other = p;
            }
            if (other != null) whipAt(level, other, WHIP_GAP);
        }
        return true;
    }

    /** One whip lane at {@code target}, its tell starting {@code delay} ticks on. False where it would cross a ring. */
    private boolean whipAt(ServerLevel level, LivingEntity target, int delay) {
        Vec3 from = worm.position().subtract(worm.forward().scale(4.0));
        Vec3 way = LeviathanChain.flat(target.position().subtract(from));
        Vec3 fwd = way.lengthSqr() < 1.0E-4 ? worm.forward() : way.normalize();
        if (crossesRing(from, fwd)) return false; // never across a ring
        Vec3 to = from.add(fwd.scale(WHIP_LONG));
        level.sendParticles(LeviathanRig.fx(LeviathanRig.P_CHAIN), from.x, from.y + 0.5, from.z, 20, 0.5, 0.3, 0.5, 0.2);
        LeviathanRig.sound(level, from, LeviathanRig.S_CHAIN_DRAG, 4.0F, 1.2F);
        Runnable lash = () -> worm.windUp(WHIP_TELL, SapperLeviathanEntity.lane(from, to, WHIP_HALF), () -> {
            for (Player p : worm.players()) {
                if (SapperLeviathanEntity.inStrip(p.position(), from, fwd, WHIP_LONG, WHIP_HALF)) worm.strike(p, Blow.WHIP, WHIP, 0.5, from);
            }
            Vec3 mid = from.add(to).scale(0.5);
            level.sendParticles(LeviathanRig.fx(LeviathanRig.P_CHAIN), mid.x, mid.y + 0.3, mid.z, 50, WHIP_LONG / 3.0, 0.2, 0.6, 0.3);
        });
        if (delay <= 0) lash.run();
        else worm.windUp(delay, null, lash);
        return true;
    }

    /** Whether a whip lane from {@code from} along {@code fwd} would lie across a breach ring standing now. */
    boolean crossesRing(Vec3 from, Vec3 fwd) {
        for (Vec3 ring : rings) {
            if (SapperLeviathanEntity.inStrip(ring, from, fwd, WHIP_LONG, WHIP_HALF + RING)) return true;
        }
        return false;
    }

    // ---- the Coil ----

    private boolean coil(ServerLevel level, LivingEntity target) {
        if (!worm.director().admit(null, now(), LeviathanRig.COIL_TELL)) return false;
        Vec3 centre = Vec3.ZERO;
        int n = 0;
        for (Player p : worm.players()) {
            if (p.distanceToSqr(target) <= 144.0) {
                centre = centre.add(p.position());
                n++;
            }
        }
        Vec3 c = n == 0 ? target.position() : centre.scale(1.0 / n);
        double radius = LeviathanChained.volley(worm.crowd(), 6, 7, 9);
        if (!under) dive(level);
        worm.place(new Vec3(c.x + radius, worm.getY(), c.z));
        surfaceHere(level);
        worm.face(c);
        worm.act(Act.COIL);
        LeviathanRig.sound(level, c, LeviathanRig.S_SWEEP, 4.0F, 0.6F);
        coilAt = c;
        coilRadius = radius;
        coilTick = 0;
        worm.windUp(LeviathanRig.COIL_TELL, new GroundMark(c, radius, LeviathanRig.TELL), () -> {
            coilAt = null;
            for (Player p : worm.players()) {
                if (LeviathanChain.distance(p.position(), c) < radius - 0.5) worm.strike(p, Blow.COIL, COIL, 0.6, null);
            }
            BossImpact.shake(level, c, 20.0, 0.5F, 12);
        });
        return true;
    }

    /**
     * Half the coil's open gap, in degrees, {@code tick} ticks into its tell: {@link #GAP} at the start, closing evenly
     * to nothing as the ring runs round. The gap lies at its tail end, opposite where its head came up.
     */
    static double gapHalf(int tick) {
        return GAP * Math.max(0.0, 1.0 - tick / (double) LeviathanRig.COIL_TELL);
    }

    /** Whether the bearing {@code degrees} from the coil's centre (0 where its head came up) lies in the gap now. */
    static boolean inGap(double degrees, int tick) {
        return Math.abs(Mth.wrapDegrees(degrees - 180.0)) < gapHalf(tick); // strictly: closed (half 0), nothing is in it
    }

    /**
     * Server, every tick of a coil's tell: its body is the ring, so nobody walks through it. Whoever presses on the
     * ring anywhere but the closing gap at its tail end is turned back inward, unhurt; grit off its plates draws the
     * ring so the gap reads as the stretch where nothing grinds.
     */
    private void tickCoil(ServerLevel level) {
        Vec3 c = coilAt;
        if (c == null) return;
        if (!worm.windingUp()) { // cut short (a phase beat, a reset)
            coilAt = null;
            return;
        }
        int t = coilTick++;
        if (t % 4 == 0) {
            for (int a = 0; a < 360; a += 12) {
                if (inGap(a, t)) continue;
                double r = a * Mth.DEG_TO_RAD;
                level.sendParticles(LeviathanRig.fx(LeviathanRig.P_GRIT), c.x + Math.cos(r) * coilRadius, c.y + 0.6,
                        c.z + Math.sin(r) * coilRadius, 1, 0.2, 0.3, 0.2, 0.0);
            }
        }
        for (Player p : worm.players()) {
            Vec3 d = LeviathanChain.flat(p.position().subtract(c));
            double far = d.length();
            if (far < coilRadius - 1.5 || far > coilRadius + 0.5 || Math.abs(p.getY() - c.y) > 3.0) continue;
            if (inGap(Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG, t)) continue;
            Vec3 in = d.normalize().scale(-0.35);
            p.setDeltaMovement(in.x, p.getDeltaMovement().y, in.z);
            p.hurtMarked = true;
        }
    }

    // ---- the Retch ----

    private boolean retch(ServerLevel level) {
        List<Player> all = worm.players();
        if (all.isEmpty() || !worm.director().admit(null, now(), LeviathanRig.RETCH_TELL + 2 * VOLLEY_GAP)) return false;
        if (under) surfaceHere(level);
        worm.act(Act.RETCH);
        LeviathanRig.sound(level, worm.position(), LeviathanRig.S_RETCH, 4.0F, 0.8F);
        int each = LeviathanChained.volley(worm.crowd(), 3, 4, 8);
        for (int v = 0; v < 3; v++) {
            worm.windUp(LeviathanRig.RETCH_TELL + v * VOLLEY_GAP, null, () -> {
                UUID volley = UUID.randomUUID();
                Vec3 mouth = worm.maw().add(0.0, 3.0, 0.0);
                for (int i = 0; i < each; i++) {
                    Player p = all.get(i % all.size());
                    if (!p.isAlive()) continue;
                    Vec3 at = p.position().add(i >= all.size() ? new Vec3(Math.cos(i * 2.4) * 2.0, 0.0, Math.sin(i * 2.4) * 2.0) : Vec3.ZERO);
                    if (onRing(at)) continue; // no clod lands on a breach ring
                    GorgeClod.lob(level, worm, mouth, at, volley, RETCH, LeviathanChained.FLIGHT);
                    worm.windUp(LeviathanChained.FLIGHT, new GroundMark(at, GorgeClod.CIRCLE, LeviathanRig.TELL), () -> {});
                }
            });
        }
        return true;
    }

    private boolean onRing(Vec3 at) {
        for (Vec3 r : rings) if (LeviathanChain.distance(r, at) <= RING + GorgeClod.CIRCLE) return true;
        return false;
    }

    // ---- Dissonant's Twin Lunge ----

    private boolean twinLunge(ServerLevel level) {
        List<Player> all = worm.players();
        if (all.size() < 2 || !worm.director().admit(null, now(), TWIN_TELL)) return false;
        Player a = all.get(0), b = all.get(1);
        for (Player p : all) if (p != a && p.distanceToSqr(a) > b.distanceToSqr(a)) b = p;
        Vec3 mid = a.position().add(b.position()).scale(0.5);
        Vec3 toA = LeviathanChain.flat(a.position().subtract(mid)), toB = LeviathanChain.flat(b.position().subtract(mid));
        if (toA.lengthSqr() < 1.0E-4 || toB.lengthSqr() < 1.0E-4) return false;
        Vec3 dirA = toA.normalize(), dirB = toB.normalize();
        double longA = Math.min(TWIN_LANE, toA.length()), longB = Math.min(TWIN_LANE, toB.length());
        Vec3 endA = mid.add(dirA.scale(longA)), endB = mid.add(dirB.scale(longB));
        boolean apart = dirA.dot(dirB) < -0.5;
        boolean bothEnds = LeviathanChain.spans(mid, a.position(), TWIN_LANE) && LeviathanChain.spans(mid, b.position(), TWIN_LANE);
        if (!under) dive(level);
        worm.place(new Vec3(mid.x, worm.getY(), mid.z));
        surfaceHere(level);
        worm.face(endA);
        worm.act(Act.REAR);
        LeviathanRig.sound(level, mid, LeviathanRig.S_REAR, 5.0F, 0.7F);
        worm.windUp(TWIN_TELL - 1, SapperLeviathanEntity.lane(mid, endB, 1.0), () -> {});
        worm.windUp(TWIN_TELL, SapperLeviathanEntity.lane(mid, endA, 1.0), () -> {
            worm.act(Act.LUNGE);
            for (Player p : worm.players()) {
                if (SapperLeviathanEntity.inStrip(p.position(), mid, dirA, longA, 1.0)
                        || SapperLeviathanEntity.inStrip(p.position(), mid, dirB, longB, 1.0)) {
                    worm.strike(p, Blow.LUNGE, TWIN, 0.4, null);
                }
            }
            if (apart && bothEnds) worm.open(LeviathanRig.MIDDLE_SEAMS, TWIN_OPEN); // stretched maw to maw
        });
        return true;
    }
}
