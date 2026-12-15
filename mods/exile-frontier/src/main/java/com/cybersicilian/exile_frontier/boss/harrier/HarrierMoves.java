package com.cybersicilian.exile_frontier.boss.harrier;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.HeightQuarry;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.harrier.HarrierRig.Act;
import com.cybersicilian.exile_frontier.boss.harrier.IronHarrierEntity.Blow;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Iron Harrier's blows from cruise (docs/bosses/15-iron-harrier.md § Attacks, #3001), each a fair wind-up marked
 * on the floor and admitted by its {@code AttackDirector} (two tells in flight at most). Weights are shares of the
 * Stoop's damage (35% of an on-band player's health).
 * <ul>
 *   <li><b>Stoop</b>: a whistle and a ring of 2 on its target (24); a straight dive through it. 35%. While it gets its
 *   air back, a quarry above the line draws a stoop instead of a climb; so does a spent perch under Hollow.</li>
 *   <li><b>Talon Rake</b>: it banks along a lane drawn through its target (16) and skims it. 30%.</li>
 *   <li><b>Bomb Run</b>: the bay opens over a pass, six circles (four alone) of 1.5, a bomb on each 10 ticks after the
 *   last (its own {@link HarrierBomb}). 20% each. Phase two's <b>Bomb Carpet</b>: twelve in two lines.</li>
 *   <li><b>Downbeat</b>: it hovers and raises its wings over a ring of 5 (20); one beat down. 20%; a roof over a player
 *   (a gallery's edge) shelters them.</li>
 *   <li>Phase two: <b>Twin Stoop</b> (two rings 20 ticks apart), the carpet, and the <b>Grapnel Drag</b> down a lane
 *   (24): caught, 25% and dragged 6 blocks along.</li>
 *   <li>Dissonant's burn: every dive leaves a <b>Burning Wake</b> along its path for 100 ticks, 10% a second.</li>
 * </ul>
 * By rule no bomb circle lies on a stoop ring, a stoop never targets a player on a ladder, and nothing throws a player
 * off a ladder ({@link IronHarrierEntity#strike}).
 */
final class HarrierMoves {
    static final float STOOP = 1.0F, RAKE = 0.86F, BOMB = 0.57F, DOWNBEAT = 0.57F, CRASH = 0.71F, GRAPNEL = 0.71F,
            WAKE = 0.29F, DEBRIS = 0.43F;
    static final double STOOP_RING = 2.0, RAKE_LANE = 8.0, RAKE_HALF = 1.5, BOMB_CIRCLE = 1.5, BOMB_STEP = 3.0,
            CARPET_GAP = 4.0, DOWNBEAT_RING = 5.0, GRAPNEL_LONG = 16.0, GRAPNEL_HALF = 1.0, GRAPNEL_PULL = 6.0,
            PASS = 12.0;
    static final int MINOR = 50, TWIN_GAP = 20, FALL = 10, WAKE_TICKS = 100, DEBRIS_TELL = 30, MAST_TELL = 20;
    /** The Mast Rake's 25%, against the Stoop's 35%. */
    static final float MAST = 0.71F;

    private final IronHarrierEntity h;
    private int minor = 60, which;
    /** The stoop rings standing now: no bomb circle lies on one. */
    private final List<Vec3> rings = new ArrayList<>();
    private final List<Wake> wakes = new ArrayList<>();

    private record Wake(Vec3 from, Vec3 to, long until) {}

    HarrierMoves(IronHarrierEntity h) {
        this.h = h;
    }

    private long now() {
        return h.level().getGameTime();
    }

    boolean busy() {
        return h.carried();
    }

    void cancel() {
        rings.clear();
        h.bay(false);
        minor = Math.max(minor, 40);
    }

    void clear() {
        cancel();
        wakes.clear();
    }

    /** Server, from cruise: a high stoop while it gets its air, or its next blow. */
    void tick(ServerLevel level, LivingEntity target, @Nullable HeightQuarry.Pick high, double line) {
        if (busy() || h.windingUp() || --minor > 0) return;
        boolean fired = false;
        if (h.flight().recovering() && high != null && high.at().y > line && high.entity() instanceof LivingEntity body) {
            fired = stoopOn(level, body);
        }
        if (!fired) {
            int pick = which++ % (h.phase() > 1 && h.eyrie() != null ? 5 : 4);
            fired = h.phase() == 1 ? switch (pick) {
                case 1 -> rake(level, target);
                case 2 -> bombs(level, target, false);
                case 3 -> downbeat(level, target);
                default -> stoopOn(level, target);
            } : switch (pick) {
                case 1 -> bombs(level, target, true);
                case 2 -> grapnel(level, target);
                case 3 -> stoopOn(level, target);
                case 4 -> mastRake(level) || stoopOn(level, target);
                default -> twinStoop(level);
            };
        }
        minor = fired ? MINOR : 10;
    }

    /** Server, every tick: the burning wakes. */
    void tickHazards(ServerLevel level) {
        long t = now();
        wakes.removeIf(w -> w.until < t);
        if (wakes.isEmpty()) return;
        boolean hurt = t % 20 == 0;
        for (Wake w : wakes) {
            if (t % 5 == 0) {
                Vec3 run = w.to.subtract(w.from);
                for (double d = 0.0; d <= 1.0; d += 0.1) {
                    Vec3 at = w.from.add(run.scale(d));
                    level.sendParticles(HarrierRig.WAKE, at.x, at.y + 0.2, at.z, 1, 0.3, 0.1, 0.3, 0.0);
                }
            }
            if (!hurt) continue;
            for (Player p : h.players()) if (inStrip(p.position(), w.from, w.to, 1.0)) h.strike(p, Blow.WAKE, WAKE, 0.0, null);
        }
    }

    // ---- the Stoop ----

    /** A stoop on {@code target}: never one on a ladder. */
    boolean stoopOn(ServerLevel level, LivingEntity target) {
        if (target.onClimbable() || !h.director().admit(target.getUUID(), now(), HarrierRig.STOOP_TELL + HarrierRig.STOOP_DIVE)) {
            return false;
        }
        stoop(level, target);
        return true;
    }

    private void stoop(ServerLevel level, LivingEntity target) {
        Vec3 ring = h.ground(target.position());
        rings.add(ring);
        h.face(ring);
        h.act(Act.STOOP);
        HarrierRig.sound(level, h.position(), HarrierRig.S_STOOP, 5.0F, 1.0F);
        h.windUp(HarrierRig.STOOP_TELL, new GroundMark(ring, STOOP_RING, HarrierRig.TELL), () -> {
            Vec3 from = h.position();
            h.carry(new Leap(from, ring.add(0.0, 0.5, 0.0), HarrierRig.STOOP_DIVE, 0.0), () -> {
                for (Player p : h.players()) {
                    if (flat(p.position().subtract(ring)) <= STOOP_RING + 0.3 && Math.abs(p.getY() - ring.y) < 3.0) {
                        h.strike(p, Blow.STOOP, STOOP, 0.5, ring);
                    }
                }
                level.sendParticles(HarrierRig.fx(HarrierRig.P_SPARK), ring.x, ring.y + 0.3, ring.z, 20, 1.0, 0.3, 1.0, 0.2);
                level.sendParticles(HarrierRig.fx(HarrierRig.P_DUST), ring.x, ring.y + 0.3, ring.z, 24, 1.5, 0.3, 1.5, 0.05);
                BossImpact.shake(level, ring, 20.0, 0.5F, 10);
                if (h.phase() >= 3) wakes.add(new Wake(h.ground(from), ring, now() + WAKE_TICKS));
                rings.remove(ring);
                h.pullOut();
            });
        });
    }

    /** Phase two: two whistles, two rings, {@link #TWIN_GAP} ticks apart, on the two players farthest apart. */
    private boolean twinStoop(ServerLevel level) {
        List<Player> all = new ArrayList<>(h.players());
        all.removeIf(LivingEntity::onClimbable);
        if (all.isEmpty()) return false;
        Player a = all.get(0), b = a;
        for (Player p : all) if (p.distanceToSqr(a) > b.distanceToSqr(a)) b = p;
        int whole = TWIN_GAP + HarrierRig.STOOP_TELL + HarrierRig.STOOP_DIVE;
        if (!h.director().admit(null, now(), whole)) return false;
        stoop(level, a);
        if (b != a) {
            Player second = b;
            h.windUp(TWIN_GAP, null, () -> {
                if (second.isAlive() && !second.onClimbable()) stoop(level, second);
            });
        }
        return true;
    }

    // ---- the Talon Rake ----

    private boolean rake(ServerLevel level, LivingEntity target) {
        if (!HarrierRig.canRake(h.parts()::broken)) return false; // both talons clawless: nothing to rake with
        if (!h.director().admit(target.getUUID(), now(), HarrierRig.RAKE_TELL + 8)) return false;
        Vec3 dir = dir(h.position(), target.position());
        Vec3 on = h.ground(target.position());
        Vec3 from = on.subtract(dir.scale(RAKE_LANE)), to = on.add(dir.scale(RAKE_LANE));
        Vec3 lift = new Vec3(0.0, 1.5, 0.0);
        h.carry(new Leap(h.position(), from.add(lift), HarrierRig.RAKE_TELL, 1.0), () -> {});
        h.act(Act.RAKE);
        h.windUp(HarrierRig.RAKE_TELL, new GroundLane(from, to, RAKE_HALF, HarrierRig.TELL), () -> {
            for (Player p : h.players()) {
                if (!p.onClimbable() && inStrip(p.position(), from, to, RAKE_HALF)) h.strike(p, Blow.RAKE, RAKE, 0.3, null);
            }
            HarrierRig.sound(level, on, HarrierRig.S_RAKE, 4.0F, 1.0F);
            h.carry(new Leap(from.add(lift), to.add(lift), 8, 0.0), h::pullOut);
        });
        return true;
    }

    // ---- the Bomb Run and the Bomb Carpet ----

    private boolean bombs(ServerLevel level, LivingEntity target, boolean carpet) {
        int crowd = h.crowd();
        int perLine = carpet ? 6 : crowd <= 1 ? 4 : 6;
        int lines = carpet ? (crowd >= 8 ? 3 : 2) : 1;
        int whole = HarrierRig.BAY_TELL + perLine * HarrierRig.BOMB_GAP;
        if (!h.director().admit(null, now(), whole)) return false;
        Vec3 dir = dir(h.position(), target.position());
        Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
        Vec3 mid = h.ground(target.position());
        Vec3 start = mid.subtract(dir.scale(BOMB_STEP * (perLine - 1) / 2.0));
        Vec3 end = start.add(dir.scale(BOMB_STEP * (perLine - 1)));
        Vec3 up = new Vec3(0.0, PASS, 0.0);
        h.carry(new Leap(h.position(), start.add(up), HarrierRig.BAY_TELL, 0.0),
                () -> h.carry(new Leap(start.add(up), end.add(up), perLine * HarrierRig.BOMB_GAP, 0.0), h::pullOut));
        h.bay(true);
        h.act(Act.BOMB_RUN);
        HarrierRig.sound(level, h.position(), HarrierRig.S_BAY, 4.0F, 1.0F);
        level.sendParticles(HarrierRig.fx(HarrierRig.P_SMOKE), h.getX(), h.getY() + 2.0, h.getZ(), 12, 0.6, 0.3, 0.6, 0.02);
        for (int i = 0; i < perLine; i++) {
            for (int l = 0; l < lines; l++) {
                Vec3 c = h.ground(start.add(dir.scale(BOMB_STEP * i)).add(side.scale(CARPET_GAP * (l - (lines - 1) / 2.0))));
                if (onRing(c)) continue; // no bomb circle lies on a stoop ring
                int lands = HarrierRig.BAY_TELL + i * HarrierRig.BOMB_GAP;
                h.windUp(lands - FALL, null, () -> HarrierBomb.drop(level, h, h.position().add(0.0, 1.0, 0.0), c, FALL, BOMB));
                h.windUp(lands, new GroundMark(c, BOMB_CIRCLE, HarrierRig.TELL), () -> {});
            }
        }
        h.windUp(whole + 10, null, () -> h.bay(false));
        return true;
    }

    private boolean onRing(Vec3 at) {
        for (Vec3 r : rings) if (flat(r.subtract(at)) <= STOOP_RING + BOMB_CIRCLE) return true;
        return false;
    }

    // ---- the Downbeat ----

    private boolean downbeat(ServerLevel level, LivingEntity target) {
        if (!h.director().admit(target.getUUID(), now(), HarrierRig.DOWNBEAT_TELL)) return false;
        Vec3 at = h.ground(target.position());
        h.carry(new Leap(h.position(), at.add(0.0, 8.0, 0.0), HarrierRig.DOWNBEAT_TELL / 2, 0.0), () -> {});
        h.act(Act.DOWNBEAT);
        h.windUp(HarrierRig.DOWNBEAT_TELL, new GroundMark(at, DOWNBEAT_RING, HarrierRig.TELL), () -> downbeatAt(level, at));
        return true;
    }

    /** One beat down on the ring of {@link #DOWNBEAT_RING} at {@code at}; a roof between it and a player shelters them. */
    void downbeatAt(ServerLevel level, Vec3 at) {
        Vec3 wings = h.position().add(0.0, 3.4, 0.0);
        for (Player p : h.players()) {
            if (flat(p.position().subtract(at)) > DOWNBEAT_RING + 0.3 || Math.abs(p.getY() - at.y) > 10.0) continue;
            HitResult roof = level.clip(new ClipContext(wings, p.getEyePosition(), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, h));
            if (roof.getType() == HitResult.Type.BLOCK) continue;
            h.strike(p, Blow.DOWNBEAT, DOWNBEAT, 0.0, at);
        }
        HarrierRig.sound(level, at, HarrierRig.S_DOWNBEAT, 5.0F, 0.8F);
        level.sendParticles(HarrierRig.fx(HarrierRig.P_DUST), at.x, at.y + 0.3, at.z, 50, DOWNBEAT_RING, 0.3, DOWNBEAT_RING, 0.12);
    }

    // ---- the Grapnel Drag ----

    private boolean grapnel(ServerLevel level, LivingEntity target) {
        if (!h.director().admit(target.getUUID(), now(), HarrierRig.GRAPNEL_TELL)) return false;
        Vec3 dir = dir(h.position(), target.position());
        Vec3 on = h.ground(target.position());
        Vec3 from = on.subtract(dir.scale(GRAPNEL_LONG / 2.0)), to = on.add(dir.scale(GRAPNEL_LONG / 2.0));
        Vec3 up = new Vec3(0.0, 5.0, 0.0);
        h.carry(new Leap(h.position(), from.add(up), HarrierRig.GRAPNEL_TELL, 0.0), () -> {});
        h.act(Act.GRAPNEL);
        HarrierRig.sound(level, h.position(), HarrierRig.S_GRAPNEL, 4.0F, 1.0F);
        h.windUp(HarrierRig.GRAPNEL_TELL, new GroundLane(from, to, GRAPNEL_HALF, HarrierRig.TELL), () -> {
            h.act(Act.GRAPNEL_DRAG);
            for (Player p : h.players()) {
                if (p.onClimbable() || !inStrip(p.position(), from, to, GRAPNEL_HALF)) continue;
                if (h.strike(p, Blow.GRAPNEL, GRAPNEL, 0.0, null)) {
                    p.setDeltaMovement(dir.scale(GRAPNEL_PULL * 0.18).add(0.0, 0.2, 0.0)); // about six blocks along
                    p.hurtMarked = true;
                }
            }
            h.carry(new Leap(from.add(up), to.add(up), 12, 0.0), () -> {
                h.act(Act.GRAPNEL_REEL);
                h.pullOut();
            });
        });
        return true;
    }

    // ---- the Mast Rake ----

    /**
     * Mast Rake (phase two, the Eyrie's launch mast): it circles the mast once with its talons out, the horn sounding
     * a short note, and the cage lights at one height band, round whoever stands highest on the mast
     * ({@link HarrierRig#RAKE_TELL} and a beat more: 20 ticks). Then it rakes the cage at that band. Climb above or
     * below it; the cage holds everyone on the ladder. 25%. False when nobody is on the mast.
     */
    boolean mastRake(ServerLevel level) {
        HarrierEyrie eyrie = h.eyrie();
        if (eyrie == null || !HarrierRig.canRake(h.parts()::broken)) return false;
        Player top = null;
        for (Player p : h.players()) {
            if (eyrie.onMast(p.position()) && (top == null || p.getY() > top.getY())) top = p;
        }
        if (top == null || !h.director().admit(top.getUUID(), now(), MAST_TELL)) return false;
        Vec3 foot = eyrie.mastFoot();
        double mid = top.getY() + 1.0;
        Vec3 axis = new Vec3(foot.x, mid, foot.z);
        h.act(Act.RAKE);
        HarrierRig.sound(level, axis, HarrierRig.S_HORN, 4.0F, 1.6F);
        h.carry(new Leap(h.position(), axis.add(HarrierMoves.dir(axis, h.position()).scale(6.0)), MAST_TELL, 1.0), () -> {});
        for (int t = 0; t < MAST_TELL; t += 5) { // the cage lights at the band
            h.windUp(t + 1, null, () -> {
                for (double y = mid - HarrierEyrie.BAND; y <= mid + HarrierEyrie.BAND; y += 1.0) {
                    level.sendParticles(HarrierRig.LINE_AMBER, axis.x, y, axis.z, 6, 1.2, 0.1, 1.2, 0.0);
                }
            });
        }
        h.windUp(MAST_TELL, null, () -> {
            for (Player p : h.players()) {
                if (eyrie.onMast(p.position()) && HarrierEyrie.inBand(p.getY() + 1.0, mid)) h.strike(p, Blow.RAKE, MAST, 0.0, null);
            }
            HarrierRig.sound(level, axis, HarrierRig.S_RAKE, 4.0F, 0.9F);
            level.sendParticles(HarrierRig.fx(HarrierRig.P_SPARK), axis.x, mid, axis.z, 30, 1.2, HarrierEyrie.BAND, 1.2, 0.1);
            h.pullOut();
        });
        return true;
    }

    // ---- the iris's debris ----

    /** {@code count} chunks of the roof come down on marked circles round the deck: 15% each, only on its marks. */
    void debris(ServerLevel level, int count) {
        Vec3 deck = h.flight().deck();
        for (int i = 0; i < count; i++) {
            double a = h.getRandom().nextDouble() * Math.PI * 2.0, r = 4.0 + h.getRandom().nextDouble() * 14.0;
            Vec3 at = h.ground(deck.add(Math.cos(a) * r, 2.0, Math.sin(a) * r));
            h.windUp(DEBRIS_TELL, new GroundMark(at, 2.0, HarrierRig.TELL), () -> {
                for (Player p : h.players()) {
                    if (flat(p.position().subtract(at)) <= 2.3 && Math.abs(p.getY() - at.y) < 3.0) h.strike(p, Blow.DEBRIS, DEBRIS, 0.2, at);
                }
                level.sendParticles(HarrierRig.fx(HarrierRig.P_DUST), at.x, at.y + 0.3, at.z, 20, 1.0, 0.3, 1.0, 0.08);
            });
        }
    }

    // ---- geometry ----

    static double flat(Vec3 d) {
        return Math.sqrt(d.x * d.x + d.z * d.z);
    }

    /** The flat way from {@code from} to {@code to}; ahead (+z) when they share a column. */
    static Vec3 dir(Vec3 from, Vec3 to) {
        Vec3 d = new Vec3(to.x - from.x, 0.0, to.z - from.z);
        return d.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : d.normalize();
    }

    /** Whether {@code at} stands on the strip from {@code from} to {@code to}, {@code half} either side. */
    static boolean inStrip(Vec3 at, Vec3 from, Vec3 to, double half) {
        Vec3 run = new Vec3(to.x - from.x, 0.0, to.z - from.z);
        double length = run.length();
        if (length < 1.0E-4) return flat(at.subtract(from)) <= half;
        Vec3 fwd = run.scale(1.0 / length);
        Vec3 d = at.subtract(from);
        double along = d.x * fwd.x + d.z * fwd.z;
        double side = Math.abs(d.x * -fwd.z + d.z * fwd.x);
        return along >= 0.0 && along <= length && side <= half && Math.abs(d.y) < 4.0;
    }
}
