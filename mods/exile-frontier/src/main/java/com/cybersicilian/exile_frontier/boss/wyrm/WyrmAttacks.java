package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.wyrm.CrucibleWyrmEntity.Blow;
import com.cybersicilian.exile_frontier.boss.wyrm.WyrmRig.Act;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Crucible Wyrm's phase-one blows (docs/bosses/17-crucible-wyrm.md § Phase 1, #3104), each a tell first:
 * <ul>
 *   <li><b>Breach</b>: a 3.5-block ring of glass bulges white beside the target and a 3-wide lane glows across to them
 *   (40); it bursts out of the ring and arcs over the lane, 4 blocks up, landing on its far end. 30%, thrown up.</li>
 *   <li><b>Glass Spit</b>: the head rears, jaw open, throat brightening (20); three {@link KilnGlob}s at one player,
 *   2.5 blocks apart, each leaving a hot puddle. Hitting it for 2% of its health in the tell flinches it and cancels
 *   the spit. 12% a glob.</li>
 *   <li><b>Tail Lash</b>: its tail rises beside the target (30), with a 3-wide strip glowing on the floor; it slams the
 *   strip. 25%.</li>
 * </ul>
 * At most two tells are live at once (the director's admit), so the three never stack past what the plan allows.
 */
final class WyrmAttacks {
    /** Weights against the Breach's damage (30%): a glob's 12%, the lash's 25%, a puddle's 5% a second. */
    static final float BREACH = 1.0F, GLOB = 0.4F, LASH = 0.83F, PUDDLE = 0.17F;
    /** The Breach's ring, its lane (half width), how far the lane runs and how high it arcs. */
    static final double RING = 3.5, LANE_HALF = 1.5, LANE_LONG = 12.0, ARC = 4.0;
    static final double LASH_HALF = 1.5, LASH_LONG = 10.0, SPREAD = 2.5;
    /** Ticks between blows, and the share of its health a hit must take in the spit's tell to flinch it. */
    static final int MINOR = 70, PUDDLE_TICKS = 100;
    /** The Twin Breach: ticks between its landings, how far apart its lanes' targets stand, and how near a ringing
     *  deck is too near to breach at. */
    static final int TWIN_GAP = 20;
    static final double TWIN_APART = 8.0, NEAR_BELL = 8.0;
    static final float FLINCH_AT = 0.02F;

    private final CrucibleWyrmEntity wyrm;
    private int minor = 60;
    private int which;
    private @Nullable Leap leap;
    private int leapTick;
    /** Who this breach has struck: once each. */
    private final java.util.Set<UUID> leapHit = new java.util.HashSet<>();
    private Vec3 laneFrom = Vec3.ZERO, laneTo = Vec3.ZERO;
    /** Damage taken in the spit's tell; at {@link #FLINCH_AT} of its health the spit is cancelled. */
    private float spitTaken = -1.0F;
    private final List<Puddle> puddles = new ArrayList<>();
    /** Phases 2 and 3: the bubble, the breath and the lunge (#3145). */
    private final WyrmLateBlows late;

    private record Puddle(Vec3 at, long until) {}

    WyrmAttacks(CrucibleWyrmEntity wyrm) {
        this.wyrm = wyrm;
        this.late = new WyrmLateBlows(wyrm);
    }

    private long now() {
        return wyrm.level().getGameTime();
    }

    /** Server: picks its next blow when nothing else is under way. */
    void tick(ServerLevel level) {
        if (wyrm.windingUp() || leap != null || late.busy() || wyrm.under() || wyrm.coil().active()) return;
        if (wyrm.lastRide().active() || wyrm.modes().rising()) return; // nothing else attacks on the last ride
        LivingEntity target = wyrm.getTarget();
        if (target == null || !target.isAlive()) return;
        if (--minor > 0) return;
        WyrmRide ride = wyrm.ride();
        if (ride.diving()) return;
        if (ride.ridden() || ride.boardable()) {
            // Mid-ride it only spits, at a rider, and never at one riding alone (the plan's fairness rule).
            List<Player> riders = ride.riders(level);
            boolean spat = riders.size() >= 2 && spit(level, riders.get(wyrm.getRandom().nextInt(riders.size())));
            minor = spat ? MINOR : 20;
            return;
        }
        int phase = wyrm.phase();
        if (phase >= 3 && !wyrm.draining() && wyrm.modes().culletDue()) { // Dissonant: the cullet rain takes its turn
            minor = wyrm.modes().cullet(level, target) ? MINOR : 10;
            return;
        }
        boolean fired = phase >= 3 ? wyrm.draining() ? late.bubble(level, target) : switch (which++ % 4) { // the Strand
            case 0 -> late.lunge(level, target);
            case 1 -> late.breath(level, target);
            case 2 -> late.bubble(level, target);
            default -> lash(level, target);
        } : phase == 2 ? switch (which++ % 5) { // the sea boils: the bubble and the coil join phase one's three
            case 0 -> breach(level, target);
            case 1 -> late.bubble(level, target);
            case 2 -> wyrm.coil().start(level, target) || spit(level, target);
            case 3 -> spit(level, target);
            default -> lash(level, target);
        } : switch (which++ % 3) {
            case 0 -> breach(level, target);
            case 1 -> spit(level, target);
            default -> lash(level, target);
        };
        minor = fired ? MINOR : 10;
    }

    /** Server, every tick: the breach's arc and the hot puddles. */
    void tickHazards(ServerLevel level) {
        if (leap != null) tickLeap(level);
        late.tickHazards(level);
        long t = now();
        puddles.removeIf(p -> p.until < t);
        if (t % 10 == 0) {
            for (Puddle p : puddles) {
                level.sendParticles(WyrmRig.fx(WyrmRig.P_EMBER), p.at.x, p.at.y + 0.1, p.at.z, 3, 0.6, 0.05, 0.6, 0.01);
                if (t % 20 != 0) continue;
                for (Player pl : wyrm.players(48.0)) {
                    if (Math.abs(pl.getX() - p.at.x) <= 1.0 && Math.abs(pl.getZ() - p.at.z) <= 1.0
                            && Math.abs(pl.getY() - p.at.y) < 1.5) {
                        wyrm.strike(pl, Blow.GLOB, PUDDLE, 0.0);
                    }
                }
            }
        }
    }

    boolean leaping() {
        return leap != null || late.busy();
    }

    /** Arcing through the air (a breach, a lunge's slide): a blow on it takes a fifth. */
    boolean airborne() {
        return leap != null || late.lunging();
    }

    /** Lying beached on the Strand after a lunge, its lugs lit. */
    boolean beached() {
        return late.beached();
    }

    /** A hit landed on it: in the spit's tell, enough of them flinch the head and cancel the spit. */
    void struck(float amount) {
        if (spitTaken < 0.0F) return;
        spitTaken += amount;
        if (spitTaken >= wyrm.getMaxHealth() * FLINCH_AT) {
            spitTaken = -1.0F;
            wyrm.dropBlows();
            wyrm.act(Act.FLINCH);
            minor = Math.max(minor, 30);
        }
    }

    void cancel() {
        if (leap != null) Leap.release(wyrm);
        leap = null;
        twinLanes.clear();
        late.cancel();
        spitTaken = -1.0F;
        minor = Math.max(minor, 40);
    }

    void clear(ServerLevel level) {
        cancel();
        puddles.clear();
    }

    // ---- the Breach ----

    private boolean breach(ServerLevel level, LivingEntity target) {
        // Hollow: a group that has fought from the Strand is met there, with a beach lunge and its blister tell.
        if (wyrm.modes().beaches()) return beachAt(level, strandMark(target));
        int whole = WyrmRig.BREACH_TELL + WyrmRig.BREACH_RUN;
        // Never at a deck whose bell is ringing: nobody is breached off footing that is about to go.
        if (wyrm.basin().nearRinging(wyrm.home(), target.position(), NEAR_BELL)) return false;
        if (!wyrm.director().admit(target.getUUID(), now(), whole)) return false;
        Vec3 out = target.position().subtract(wyrm.home()).multiply(1.0, 0.0, 1.0);
        Vec3 dir = out.lengthSqr() < 1.0E-4 ? wyrm.forward() : out.normalize();
        Vec3 ring = target.position().subtract(dir.scale(LANE_LONG / 2.0));
        laneFrom = ring;
        laneTo = ring.add(dir.scale(LANE_LONG));
        wyrm.act(Act.BREACH);
        WyrmRig.sound(level, ring, WyrmRig.S_BREACH_TELL, 3.0F, 1.0F);
        wyrm.windUp(WyrmRig.BREACH_TELL, new GroundMark(ring, RING, WyrmRig.KILN), () -> {
            new GroundLane(laneFrom, laneTo, LANE_HALF, WyrmRig.KILN).draw(level, 1.0);
            wyrm.face(laneTo);
            leap = new Leap(laneFrom, laneTo, WyrmRig.BREACH_RUN, ARC);
            leapTick = 0;
            leapHit.clear();
        });
        // the lane glows through the tell, alongside the ring
        wyrm.windUp(WyrmRig.BREACH_TELL - 1, new GroundLane(laneFrom, laneTo, LANE_HALF, WyrmRig.KILN), () -> {});
        if (wyrm.phase() == 2) twins(level, target);
        return true;
    }

    /** Hollow's lunge goes to someone on the Strand: {@code target} if they stand there, else the nearest who does. */
    private LivingEntity strandMark(LivingEntity target) {
        Vec3 centre = wyrm.home();
        if (WyrmBasin.onStrand(centre, target.position())) return target;
        Player best = null;
        for (Player p : wyrm.players(48.0)) {
            if (!WyrmBasin.onStrand(centre, p.position())) continue;
            if (best == null || p.distanceToSqr(wyrm) < best.distanceToSqr(wyrm)) best = p;
        }
        return best != null ? best : target;
    }

    /**
     * Hollow's answer to a group on the Strand: it comes up out of the glass before {@code mark}, a lunge's length
     * short of them less three, and lunges up the Strand at them (the lunge's own blister tell, then beached).
     */
    private boolean beachAt(ServerLevel level, LivingEntity mark) {
        Vec3 centre = wyrm.home();
        Vec3 out = mark.position().subtract(centre).multiply(1.0, 0.0, 1.0);
        if (out.lengthSqr() < 1.0E-4) return false;
        double r = Math.max(4.0, out.length() - WyrmLateBlows.LANE_LONG + 3.0);
        Vec3 from = centre.add(out.normalize().scale(r));
        wyrm.setPos(from.x, centre.y, from.z);
        wyrm.face(mark.position());
        level.sendParticles(WyrmRig.fx(WyrmRig.P_SPLASH), from.x, centre.y + 0.5, from.z, 30, 2.0, 0.4, 2.0, 0.2);
        return late.lunge(level, mark);
    }

    /** How many lanes a breach lays in phase two: two, three from six players. */
    static int lanes(int players) {
        return players >= 6 ? 3 : players >= 2 ? 2 : 1;
    }

    /** The Twin Breach's lanes still to come after the one its head is in, in the order it takes them. */
    private final java.util.ArrayDeque<Vec3[]> twinLanes = new java.util.ArrayDeque<>();

    /**
     * The Twin Breach (phase two): a second ring and lane on another player, on other footing, landing
     * {@link #TWIN_GAP} ticks after the first (a third from six players, as long again after). Each is the Wyrm's own
     * body (#3453): its head comes down out of one arc, goes under, and bursts from the next ring, its length trailing
     * it, so every lane is run by the body the group can see and hit, and it lies along the last with its lugs lit.
     * A breach's run is as long as the gap between lanes, so each ring's tell ends as the head reaches it.
     */
    private void twins(ServerLevel level, LivingEntity first) {
        twinLanes.clear();
        List<Player> others = new ArrayList<>(wyrm.players(48.0));
        int more = lanes(others.size()) - 1;
        others.removeIf(p -> p == first || p.distanceToSqr(first) < TWIN_APART * TWIN_APART
                || wyrm.basin().nearRinging(wyrm.home(), p.position(), NEAR_BELL));
        List<Vec3> taken = new ArrayList<>();
        for (int n = 1; n <= more && !others.isEmpty(); n++) {
            Player p = others.remove(wyrm.getRandom().nextInt(others.size()));
            Vec3 pos = p.position();
            if (taken.stream().anyMatch(t -> t.distanceToSqr(pos) < TWIN_APART * TWIN_APART)) continue;
            int tell = twinTell(taken.size() + 1);
            if (!wyrm.director().admit(p.getUUID(), now(), tell + WyrmRig.BREACH_RUN)) continue;
            taken.add(pos);
            Vec3 out = pos.subtract(wyrm.home()).multiply(1.0, 0.0, 1.0);
            Vec3 dir = out.lengthSqr() < 1.0E-4 ? wyrm.forward() : out.normalize();
            Vec3 from = pos.subtract(dir.scale(LANE_LONG / 2.0)), to = from.add(dir.scale(LANE_LONG));
            WyrmRig.sound(level, from, WyrmRig.S_BREACH_TELL, 3.0F, 1.15F);
            wyrm.windUp(tell, new GroundMark(from, RING, WyrmRig.KILN), () -> {});
            wyrm.windUp(tell, new GroundLane(from, to, LANE_HALF, WyrmRig.KILN), () -> {});
            twinLanes.add(new Vec3[] {from, to});
        }
    }

    /** Ticks from a breach's start to the {@code n}th twin lane's burst (1 the second lane): its tell. */
    static int twinTell(int n) {
        return WyrmRig.BREACH_TELL + TWIN_GAP * n;
    }

    private void tickLeap(ServerLevel level) {
        Leap l = leap;
        if (l == null) return;
        l.carry(wyrm, ++leapTick);
        Vec3 fwd = l.to().subtract(l.from()).multiply(1.0, 0.0, 1.0).normalize();
        for (Player p : wyrm.players(16.0)) {
            if (inStrip(p.position(), l.from(), fwd, LANE_LONG, LANE_HALF) && leapHit.add(p.getUUID())) {
                wyrm.strike(p, Blow.BREACH, BREACH, 1.0);
            }
        }
        if (leapTick < l.ticks()) return;
        level.sendParticles(WyrmRig.fx(WyrmRig.P_SPLASH), wyrm.getX(), wyrm.getY() + 0.5, wyrm.getZ(), 40, 2.5, 0.4, 2.5, 0.25);
        BossImpact.shake(level, wyrm.position(), 20.0, 0.4F, 10);
        Vec3[] next = twinLanes.poll();
        if (next != null) { // a Twin Breach: under, and out of the next ring, its body after it
            level.sendParticles(WyrmRig.fx(WyrmRig.P_SPLASH), next[0].x, next[0].y + 0.5, next[0].z, 40, 2.0, 0.4, 2.0, 0.25);
            WyrmRig.sound(level, next[0], WyrmRig.S_SLOP, 3.0F, 0.9F);
            wyrm.act(Act.BREACH);
            wyrm.face(next[1]);
            leap = new Leap(next[0], next[1], WyrmRig.BREACH_RUN, ARC);
            leapTick = 0;
            leapHit.clear();
            return;
        }
        Leap.release(wyrm);
        leap = null;
        wyrm.ride().open(level, WyrmRide.WINDOW, false); // it lies where it landed, its lugs lit: board it
    }

    // ---- the Glass Spit ----

    private boolean spit(ServerLevel level, LivingEntity target) {
        if (!wyrm.director().admit(target.getUUID(), now(), WyrmRig.SPIT_TELL)) return false;
        wyrm.face(target.position());
        wyrm.act(Act.SPIT);
        WyrmRig.sound(level, wyrm.position(), WyrmRig.S_SPIT_TELL, 3.0F, 1.0F);
        spitTaken = 0.0F;
        wyrm.windUp(WyrmRig.SPIT_TELL, null, () -> {
            spitTaken = -1.0F;
            Vec3 mouth = wyrm.position().add(wyrm.forward().scale(2.5)).add(0.0, 3.0, 0.0);
            Vec3 aim = target.position();
            Vec3 side = new Vec3(-wyrm.forward().z, 0.0, wyrm.forward().x);
            UUID volley = UUID.randomUUID();
            for (int i = -1; i <= 1; i++) KilnGlob.lob(level, wyrm, mouth, aim.add(side.scale(SPREAD * i)), volley, GLOB);
        });
        return true;
    }

    /** A glob has landed at {@code at}: a 2×2 puddle of hot glass for {@link #PUDDLE_TICKS}. */
    void puddle(Vec3 at) {
        puddles.add(new Puddle(at, now() + PUDDLE_TICKS));
    }

    // ---- the Tail Lash ----

    private boolean lash(ServerLevel level, LivingEntity target) {
        if (!wyrm.limbs().can(wyrm.parts(), WyrmRig.TAIL_LASH)) return false; // its tail is snapped off
        if (!wyrm.director().admit(target.getUUID(), now(), WyrmRig.LASH_TELL)) return false;
        Vec3 tail = wyrm.tail();
        Vec3 across = target.position().subtract(tail).multiply(1.0, 0.0, 1.0);
        Vec3 fwd = across.lengthSqr() < 1.0E-4 ? wyrm.forward() : across.normalize();
        Vec3 from = target.position().subtract(fwd.scale(LASH_LONG / 2.0));
        Vec3 to = from.add(fwd.scale(LASH_LONG));
        wyrm.act(Act.TAIL_LASH);
        WyrmRig.sound(level, tail, WyrmRig.S_TAIL_TELL, 3.0F, 0.8F);
        wyrm.windUp(WyrmRig.LASH_TELL, new GroundLane(from, to, LASH_HALF, WyrmRig.KILN), () -> {
            for (Player p : wyrm.players(32.0)) {
                if (inStrip(p.position(), from, fwd, LASH_LONG, LASH_HALF)) wyrm.strike(p, Blow.LASH, LASH, 0.5);
            }
            Vec3 mid = from.add(to).scale(0.5);
            level.sendParticles(WyrmRig.fx(WyrmRig.P_SPLASH), mid.x, mid.y + 0.3, mid.z, 40, LASH_LONG / 3.0, 0.2, 1.0, 0.2);
            BossImpact.shake(level, mid, 16.0, 0.35F, 8);
        });
        return true;
    }

    static boolean inStrip(Vec3 at, Vec3 from, Vec3 fwd, double length, double half) {
        Vec3 d = at.subtract(from);
        double along = d.x * fwd.x + d.z * fwd.z;
        double side = Math.abs(d.x * -fwd.z + d.z * fwd.x);
        return along >= 0.0 && along <= length && side <= half && Math.abs(d.y) < 3.0;
    }
}
