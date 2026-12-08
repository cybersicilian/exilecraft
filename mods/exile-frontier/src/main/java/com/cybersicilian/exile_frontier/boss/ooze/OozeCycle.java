package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.ooze.OozeInside.Face;
import com.cybersicilian.exile_frontier.boss.ooze.OozeRig.Act;
import com.cybersicilian.exile_frontier.boss.ooze.OozeRig.Gape;
import java.util.Comparator;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Regent's fixed cycles (docs/bosses/02-ooze-regent.md § Attacks), so a group can learn the rhythm. Every blow is a
 * fair one through {@code FrontierBoss.windup} with its tell drawn, and the gel's own shape: nothing throws you outward
 * more than a block (the rim rule).
 * <ul>
 *   <li><b>Phase one</b>, {@link #CYCLE_ONE} ticks: the front gapes (tell {@code t0}, open {@code t30}); two corks pop
 *   at {@code t40}; Spit at {@code t50} and {@code t110}; the Clench's tell at {@code t130} lands at {@code t170}; then
 *   Settle lands at {@code t220}, or on every second cycle the Surge; Spit again at {@code t240}. A player hugging a
 *   closed face gets the Buffet.</li>
 *   <li><b>Phase two</b>, {@link #CYCLE_TWO} ticks: front and back gape together ({@code t30} to {@code t150}), Spray at
 *   {@code t50}, three corks at {@code t60}, the Half-Clench lands at {@code t100}, the Undertow pulls {@code t110} to
 *   {@code t140}, the Clench at {@code t190}; then the Double Settle lands at {@code t240} and {@code t270} (each leaves a
 *   6 x 6 puddle), or on every second cycle the Sky Slam at {@code t240} (a 3 x 3 puddle); Spray again at
 *   {@code t280}.</li>
 *   <li><b>Dissonant phase three</b> (#2650), {@link #CYCLE_THREE} ticks: front and back gape ({@code t30} to
 *   {@code t150}), Spray at {@code t50} and {@code t270}, three corks at {@code t60}, the Undertow from {@code t90};
 *   the first Pulse's hum from {@code t100} lands at {@code t130} ({@link OozePulse}: be inside or on clear floor), and
 *   the Clench's tell starts on it, landing at {@code t170}; the Double Settle lands at {@code t224} and {@code t254}
 *   (the Sky Slam at {@code t224} on every second cycle), and the second Pulse lands at {@code t260}, while it is
 *   closed. No Half-Clench.</li>
 * </ul>
 * In Hollow it answers a group that camps the gape ({@link #pickFace}): {@link #HOLLOW_EARLY} ticks before each gape's
 * tell it settles on the face (or pair) with the fewest players within {@link #CAMP} blocks, ties going to the face
 * toward its target, and turns that face out; the 30-tick tell is unchanged, so a group that watches the rinds still
 * makes it in.
 */
final class OozeCycle {
    static final int CYCLE_ONE = 260, CYCLE_TWO = 300, CYCLE_THREE = 280, HOLLOW_EARLY = 20;
    static final double CAMP = 5.0;
    /** Weights of its attack damage, the Settle's landing (25%). */
    static final float SETTLE = 1.0F, CLENCH = 0.8F, SURGE = 0.8F, BUFFET = 0.48F, HALF = 0.6F, SLAM = 1.0F;
    static final double SETTLE_FOOT = 2.0, SETTLE_SHADOW = 3.0, SURGE_LENGTH = 6.0, SURGE_HALF = 2.0, SLAM_HALF = 1.5,
            UNDERTOW_REACH = 12.0, UNDERTOW_PULL = 0.09, RIM_MARGIN = 4.0;
    static final int BUFFET_COOLDOWN = 40;
    /** Corks a gape pops, by phase; the puddle a Double Settle leaves (blocks across). */
    static final int CORKS_ONE = 2, CORKS_TWO = 3, SETTLE_PUDDLE = 6, SLAM_PUDDLE = 3;

    private final OozeRegentEntity regent;
    private final OozeSpit spit;
    private final OozePulse pulse;
    private int t, cycles, buffetIn;
    /** In Hollow: the point it turns its gaping face to, picked {@link #HOLLOW_EARLY} ticks ahead (null: its target). */
    private @Nullable Vec3 picked;
    private boolean pulling;
    private @Nullable Player slamTarget;
    private Vec3 slamAt = Vec3.ZERO;

    OozeCycle(OozeRegentEntity regent) {
        this.regent = regent;
        this.spit = new OozeSpit(regent);
        this.pulse = new OozePulse(regent);
    }

    /** Starts the phase's cycle over from {@code t0} (a phase begins, a reset). */
    void restart() {
        t = 0;
        cycles = 0;
        pulling = false;
        picked = null;
    }

    private int length() {
        return regent.phase() >= 3 ? CYCLE_THREE : regent.phase() >= 2 ? CYCLE_TWO : CYCLE_ONE;
    }

    void tick(ServerLevel level) {
        tickUndertow(level);
        pulse.tick(level);
        if (regent.flying()) return;
        if (t == length() - HOLLOW_EARLY || t == 0 && picked == null) {
            picked = Resonance.hollow(level.getServer()) ? pickFace(regent.phase() >= 2) : null;
        }
        if (regent.phase() >= 3) three(level);
        else if (regent.phase() >= 2) two(level);
        else one(level);
        buffet(level);
        if (++t >= length()) {
            t = 0;
            cycles++;
        }
    }

    // ---- phase one ----

    private void one(ServerLevel level) {
        switch (t) {
            case 0 -> gape(level, false);
            case 40 -> corks(level, CORKS_ONE);
            case 50, 110, 240 -> spit.spit(level);
            case 130 -> clenchTell(level, false);
            case 180 -> {
                if (cycles % 2 == 0) settle(level, 0);
            }
            case 190 -> {
                if (cycles % 2 == 1) surge(level);
            }
            default -> { }
        }
    }

    // ---- phase two ----

    private void two(ServerLevel level) {
        switch (t) {
            case 0 -> gape(level, true);
            case 50, 280 -> spit.spray(level);
            case 60 -> corks(level, CORKS_TWO);
            case 70 -> halfClench(level);
            case 90 -> undertow(level);
            case 150 -> clenchTell(level, true);
            case 200 -> {
                if (cycles % 2 == 0) settle(level, 0);
                else skySlam(level);
            }
            case 230 -> {
                if (cycles % 2 == 0) settle(level, 1);
            }
            default -> { }
        }
    }

    // ---- Dissonant phase three ----

    /**
     * Dissonant, at 25%: it clenches everyone out unhurt, and the nucleus shudders and flares while veins light the gel
     * and every puddle brightens ({@link OozeRig#WAKE_TICKS}; the Regent is untouchable meanwhile); then the third
     * phase's cycle begins.
     */
    void wake(ServerLevel level) {
        regent.director().clear();
        regent.inside().release(level);
        regent.inside().closeAll();
        regent.gape(Gape.CLENCH_TWO);
        regent.act(Act.WAKE);
        OozeRig.sound(level, regent.position(), "wake", 3.0F, 0.6F);
        for (var p : regent.film().positions()) {
            level.sendParticles(OozeRig.fx(OozeRig.P_MOTE), p.getX() + 0.5, p.getY() + 0.1, p.getZ() + 0.5, 3, 0.35, 0.02, 0.35, 0.0);
        }
        restart();
        regent.windUp(OozeRig.WAKE_TICKS, null, this::restart);
    }

    private void three(ServerLevel level) {
        switch (t) {
            case 0 -> gape(level, true);
            case 50, 270 -> spit.spray(level);
            case 60 -> corks(level, CORKS_TWO);
            case 90 -> undertow(level);
            case 100, 230 -> pulse.cue(level);
            case 130 -> clenchTell(level, true);
            case 184 -> {
                if (cycles % 2 == 0) settle(level, 0);
                else skySlam(level);
            }
            case 214 -> {
                if (cycles % 2 == 0) settle(level, 1);
            }
            default -> { }
        }
    }

    // ---- the gape and the clench: the verb's windows ----

    /**
     * Hollow's counter: the point to turn toward so the face (or the front and back pair) with the fewest players
     * within {@link #CAMP} blocks gapes; ties go to the face toward its target.
     */
    private @Nullable Vec3 pickFace(boolean two) {
        List<Player> all = regent.players(OozeRegentEntity.PRESENT);
        if (all.isEmpty()) return null;
        Player target = nearest();
        Vec3 at = regent.position(), best = null;
        int fewest = Integer.MAX_VALUE;
        double bestToward = Double.MAX_VALUE;
        for (int q = 0; q < 4; q++) {
            double yaw = Math.toRadians(q * 90.0);
            Vec3 dir = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
            Vec3 face = at.add(dir.scale(OozeInside.HALF)), back = at.subtract(dir.scale(OozeInside.HALF));
            int near = 0;
            for (Player p : all) {
                if (p.position().distanceTo(face) <= CAMP || two && p.position().distanceTo(back) <= CAMP) near++;
            }
            double toward = target == null ? 0.0 : target.position().distanceTo(face);
            if (near < fewest || near == fewest && toward < bestToward) {
                fewest = near;
                bestToward = toward;
                best = at.add(dir.scale(CAMP));
            }
        }
        return best;
    }

    /**
     * It turns a quarter at a time to bring its front to its target (in Hollow, to the face it picked), then the front
     * (and back) rind sags open.
     */
    private void gape(ServerLevel level, boolean two) {
        Player p = nearest();
        if (picked != null) regent.faceQuarter(picked);
        else if (p != null) regent.faceQuarter(p.position());
        picked = null;
        regent.gape(two ? Gape.TWO : Gape.OPEN);
        OozeRig.sound(level, regent.position(), "gape", 1.5F, 0.8F);
        regent.windUp(OozeRig.GAPE_TELL, () -> {
            if (two) regent.inside().open(Face.FRONT, Face.BACK);
            else regent.inside().open(Face.FRONT);
        });
    }

    /** The nucleus races, the rinds bulge, the creak rises; then the face snaps shut and anyone still inside is expelled. */
    private void clenchTell(ServerLevel level, boolean two) {
        regent.gape(two ? Gape.CLENCH_TWO : Gape.CLENCH);
        OozeRig.sound(level, regent.position(), "creak", 1.5F, 0.6F);
        regent.windUp(OozeRig.CLENCH_TELL, () -> {
            regent.inside().clench(level, CLENCH, null);
            regent.inside().closeAll();
            OozeRig.sound(level, regent.position(), "clench", 2.0F, 0.7F);
            level.sendParticles(OozeRig.fx(OozeRig.P_SPRAY), regent.getX(), regent.getY() + 1.5, regent.getZ(), 30, 1.5, 1.0, 1.5, 0.1);
        });
    }

    /** The septum stands across its middle; the half behind it (from its target) clenches and expels through its own face. */
    private void halfClench(ServerLevel level) {
        Face half = regent.getRandom().nextBoolean() ? Face.FRONT : Face.BACK;
        regent.gape(half == Face.FRONT ? Gape.HALF_FRONT : Gape.HALF_BACK);
        regent.act(half == Face.FRONT ? Act.SQUEEZE_FRONT : Act.SQUEEZE_BACK);
        regent.windUp(OozeRig.HALF_TELL, () -> regent.inside().clench(level, HALF, half));
    }

    /** The top pumps twice and corks pop off it, to land beside the open faces and seat on them. */
    private void corks(ServerLevel level, int count) {
        if (!regent.inside().anyOpen() || regent.corks().room() == 0) return;
        regent.act(Act.CORKS);
        regent.windUp(OozeRig.CORKS_POP, () -> regent.corks().pop(level, count));
    }

    // ---- Settle, Surge, Buffet ----

    /** A hop at the nearest player: a shadow marks its landing, which it never moves; only the footprint hurts. */
    private void settle(ServerLevel level, int nth) {
        if (regent.inside().anyOpen()) return; // never while a face is open
        Player p = nearest();
        if (p == null) return;
        Vec3 to = regent.inArena(p.position(), RIM_MARGIN);
        regent.act(Act.SETTLE);
        OozeRig.sound(level, regent.position(), "gurgle", 1.5F, 0.8F);
        GroundMark shadow = new GroundMark(to, SETTLE_SHADOW, OozeRig.SHADOW);
        regent.windUp(OozeRig.SETTLE_LANDS, shadow, () -> landSettle(level, to));
        regent.hopTo(Leap.hop(regent.position(), to), OozeRig.SETTLE_LANDS - 24);
    }

    private void landSettle(ServerLevel level, Vec3 at) {
        for (Player p : regent.players(OozeRegentEntity.PRESENT)) {
            Vec3 off = p.position().subtract(at);
            if (Math.abs(off.x) > SETTLE_FOOT || Math.abs(off.z) > SETTLE_FOOT || Math.abs(off.y) > 2.0) continue;
            // pushed to the footprint's edge, never more than a block outward
            regent.strike(p, SETTLE, off.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : off, 0.5);
        }
        OozeRig.sound(level, at, "land", 2.0F, 0.7F);
        level.sendParticles(OozeRig.fx(OozeRig.P_GLOB), at.x, at.y + 0.5, at.z, 24, 2.0, 0.4, 2.0, 0.2);
        BossImpact.shake(level, at, 16.0, 0.4F, 8);
        if (regent.phase() >= 2) regent.film().puddle(level, at, SETTLE_PUDDLE);
    }

    /** It draws back, then throws itself down a lane drawn the moment it is cued, and reforms where it stood. */
    private void surge(ServerLevel level) {
        if (regent.inside().anyOpen()) return;
        Player p = nearest();
        if (p == null) return;
        Vec3 from = regent.position();
        Vec3 dir = flat(p.position().subtract(from));
        if (dir.lengthSqr() < 1.0E-4) return;
        dir = dir.normalize();
        Vec3 to = from.add(dir.scale(SURGE_LENGTH + OozeInside.HALF));
        regent.aimAt(p.position());
        regent.act(Act.SURGE);
        OozeRig.sound(level, from, "slosh", 1.5F, 0.6F);
        GroundLane lane = new GroundLane(from, to, SURGE_HALF, OozeRig.SHADOW);
        Vec3 d = dir;
        regent.windUp(OozeRig.SURGE_LANDS, lane, () -> {
            for (Player q : regent.players(OozeRegentEntity.PRESENT)) {
                Vec3 off = q.position().subtract(from);
                double along = off.x * d.x + off.z * d.z, side = Math.abs(off.x * d.z - off.z * d.x);
                if (along < 0.0 || along > SURGE_LENGTH + OozeInside.HALF || side > SURGE_HALF) continue;
                regent.strike(q, SURGE, d, 0.4); // carried a block on along the lane
            }
            level.sendParticles(OozeRig.fx(OozeRig.P_SPRAY), to.x, to.y + 0.3, to.z, 30, 1.5, 0.3, 1.5, 0.1);
        });
    }

    /** A player hugging a closed face is slapped back off it. */
    private void buffet(ServerLevel level) {
        if (--buffetIn > 0 || regent.windingUp()) return;
        for (Player p : regent.players(OozeInside.HALF + 1.0)) {
            if (regent.inside().holds(p)) continue;
            double d = Math.max(Math.abs(p.getX() - regent.getX()), Math.abs(p.getZ() - regent.getZ()));
            if (d > OozeInside.HALF + 0.8) continue;
            if (!regent.director().admit(p.getUUID(), level.getGameTime(), OozeRig.BUFFET_LANDS)) return;
            buffetIn = BUFFET_COOLDOWN;
            regent.act(Act.BUFFET);
            OozeRig.sound(level, regent.position(), "slap", 1.2F, 1.0F);
            Player hit = p;
            regent.windUp(OozeRig.BUFFET_LANDS, () -> {
                double still = Math.max(Math.abs(hit.getX() - regent.getX()), Math.abs(hit.getZ() - regent.getZ()));
                if (still <= OozeInside.HALF + 1.0 && !regent.inside().holds(hit)) {
                    regent.strike(hit, BUFFET, hit.position().subtract(regent.position()), 0.5);
                }
            });
            return;
        }
    }

    // ---- phase two's own ----

    /** It swells and pulls everyone within reach toward it, slower than a walk; it always comes during a gape. */
    private void undertow(ServerLevel level) {
        regent.act(Act.INHALE);
        OozeRig.sound(level, regent.position(), "hiss", 2.0F, 0.6F);
        regent.windUp(OozeRig.INHALE_PULL, () -> pulling = true);
    }

    private void tickUndertow(ServerLevel level) {
        if (!pulling) return;
        if (t >= 140 || regent.phase() < 2) {
            pulling = false;
            return;
        }
        for (Player p : regent.players(UNDERTOW_REACH)) {
            if (regent.inside().holds(p)) continue;
            Vec3 in = flat(regent.position().subtract(p.position()));
            if (in.lengthSqr() < 1.0E-3) continue;
            in = in.normalize().scale(UNDERTOW_PULL);
            p.push(in.x, 0.0, in.z);
            p.hurtMarked = true;
        }
        if (t % 4 == 0) {
            level.sendParticles(OozeRig.fx(OozeRig.P_MIST), regent.getX(), regent.getY() + 1.0, regent.getZ(), 12,
                    UNDERTOW_REACH * 0.4, 0.5, UNDERTOW_REACH * 0.4, -0.1);
        }
    }

    /** A pseudopod grows into the sky; its shadow follows a player, locks, and the bulb comes down there. */
    private void skySlam(ServerLevel level) {
        Player p = nearest();
        if (p == null || !regent.director().admit(p.getUUID(), level.getGameTime(), OozeRig.SLAM_LANDS)) return;
        slamTarget = p;
        regent.aimAt(p.position());
        regent.act(Act.SKY_SLAM);
        OozeRig.sound(level, regent.position(), "slosh", 1.5F, 1.4F);
        regent.windUp(OozeRig.SLAM_LOCKS, () -> {
            slamAt = slamTarget != null && slamTarget.isAlive() ? slamTarget.position() : regent.position();
            regent.aimAt(slamAt);
            GroundMark locked = new GroundMark(slamAt, SLAM_HALF + 0.5, OozeRig.SHADOW);
            regent.windUp(OozeRig.SLAM_LANDS - OozeRig.SLAM_LOCKS, locked, () -> {
                for (Player q : regent.players(OozeRegentEntity.PRESENT)) {
                    Vec3 off = q.position().subtract(slamAt);
                    if (Math.abs(off.x) <= SLAM_HALF && Math.abs(off.z) <= SLAM_HALF && Math.abs(off.y) < 2.0) {
                        regent.strike(q, SLAM, Vec3.ZERO, 0.0);
                    }
                }
                level.sendParticles(OozeRig.fx(OozeRig.P_GLOB), slamAt.x, slamAt.y + 0.4, slamAt.z, 30, 1.2, 0.3, 1.2, 0.2);
                regent.film().puddle(level, slamAt, SLAM_PUDDLE);
                OozeRig.sound(level, slamAt, "land", 2.0F, 0.6F);
                BossImpact.shake(level, slamAt, 16.0, 0.5F, 8);
            });
        });
        // the shadow follows its target until it locks
        regent.followShadow(p, OozeRig.SLAM_LOCKS, SLAM_HALF + 0.5);
    }

    // ---- who ----

    private @Nullable Player nearest() {
        List<Player> all = regent.players(OozeRegentEntity.PRESENT);
        return all.stream().filter(p -> !regent.inside().holds(p))
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(regent))).orElse(null);
    }

    private static Vec3 flat(Vec3 v) {
        return new Vec3(v.x, 0.0, v.z);
    }

    void save(CompoundTag tag) {
        tag.putInt("CycleT", t);
        tag.putInt("Cycles", cycles);
    }

    void load(CompoundTag tag) {
        t = Mth.clamp(tag.getInt("CycleT"), 0, CYCLE_TWO - 1);
        picked = null;
        cycles = tag.getInt("Cycles");
    }
}
