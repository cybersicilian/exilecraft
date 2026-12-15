package com.cybersicilian.exile_frontier.boss.warden;

import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.sense.NoiseField;
import com.cybersicilian.exile_frontier.boss.warden.WardenFight.State;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Warden's attacks (docs/bosses/09-warden.md § Attacks, § The memorable moment, § Resonance modes), run by
 * {@link WardenFight}. Everything goes at what it hears and nothing else: the Swing and the Sonic Lance in the
 * Listening; the Listen, whose silence punishes whoever stirs; the Stalk at half health; in the Heart the Rending
 * Leap, the Triple Lance and the Sound Marks a player's own noise leaves behind them; in Dissonant the Sound Step and
 * the shriekers' Choir. Every blow shows where it will land on the floor before it lands. The numbers are the plan's.
 */
final class WardenMoves {
    static final double SWING_REACH = 3.5, LEAP_REACH = 8.0;
    static final int LISTEN_EVERY = 600, LANCE_EVERY = 120, SWING_EVERY = 40, LEAP_EVERY = 160, STEP_EVERY = 300,
            CHOIR_EVERY = 100, MARK_FUSE = 60, MARK_FUSE_SHORT = 40, GRACE = 40;
    /** A held Triple Lance looks for its patch again every HOLD_STEP ticks, for one mark's fuse at most. */
    static final int HOLD_STEP = 4, HOLD_LIMIT = MARK_FUSE;

    /** A Sound Mark: where a player was loud, when it bursts, and whose noise it was. */
    record Mark(Vec3 at, long burstAt, UUID by) {
    }

    private final WardenFight f;
    long lastListen, lastLance = Long.MIN_VALUE / 2, lastSwing = Long.MIN_VALUE / 2, lastLeap = Long.MIN_VALUE / 2,
            lastStep = Long.MIN_VALUE / 2, lastChoir = Long.MIN_VALUE / 2;
    private boolean busy;
    /** Whose Swing or Leap is in flight: no Lance starts at them. */
    private @Nullable UUID inFlightAt;
    final List<Mark> marks = new ArrayList<>();
    private final Map<UUID, Long> lastMark = new HashMap<>(), graceUntil = new HashMap<>();
    private final Set<UUID> spiked = new HashSet<>();
    private boolean anyHeard;
    private int choirTurn;
    // The leap in flight.
    private @Nullable Vec3 leapFrom, leapTo;
    private int leapTicks;
    // The Stalk.
    private List<Vec3> spots = new ArrayList<>();
    private int spot, sniffing, stalkEnd;
    private boolean bell, caught, goingHome;

    WardenMoves(WardenFight fight) {
        this.f = fight;
    }

    void cancel() {
        busy = false;
        inFlightAt = null;
        leapFrom = null;
        leapTo = null;
    }

    void graced(UUID player, long now) {
        graceUntil.put(player, now + GRACE);
    }

    void face(Mob warden, Vec3 at) {
        float yaw = (float) (Mth.atan2(at.z - warden.getZ(), at.x - warden.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        warden.setYRot(yaw);
        warden.yBodyRot = yaw;
        warden.yHeadRot = yaw;
    }

    /** Throws everyone on the ground within {@code radius} of {@code at} away from it. */
    void shove(ServerLevel level, Mob warden, Vec3 at, double radius, double strength) {
        for (ServerPlayer p : f.fighters(level)) {
            double dx = p.getX() - at.x, dz = p.getZ() - at.z;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > radius || !p.onGround()) continue;
            Vec3 away = d < 0.01 ? new Vec3(1, 0, 0) : new Vec3(dx / d, 0, dz / d);
            p.setDeltaMovement(away.x * strength, 0.35, away.z * strength);
            p.hurtMarked = true;
        }
    }

    /** Whether a hit came at the open heart: from the front, and for a shot at the chest's height. */
    boolean onHeart(Mob warden, DamageSource source) {
        Entity from = source.getDirectEntity() != null ? source.getDirectEntity() : source.getEntity();
        if (from == null) return false;
        Vec3 to = new Vec3(from.getX() - warden.getX(), 0.0, from.getZ() - warden.getZ());
        if (to.lengthSqr() < 1.0E-4) return true;
        float yaw = warden.yBodyRot * Mth.DEG_TO_RAD;
        Vec3 facing = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        if (facing.dot(to.normalize()) < 0.5) return false; // within 60 degrees of its front
        if (from instanceof Projectile) {
            double up = from.getY() - warden.getY();
            return up >= 1.6 && up <= 3.3;
        }
        return true;
    }

    // ---- the hunt ---------------------------------------------------------------------------------------------------

    void huntTick(ServerLevel level, Warden warden, List<ServerPlayer> in, long now) {
        NoiseField.Source heard = f.hear(level, warden, in, now);
        if (leapTo != null) {
            flyLeap(level, warden);
            return;
        }
        if (busy) return;
        if (now - lastListen >= LISTEN_EVERY && now - lastLance >= 40) {
            startListen(level, warden, now);
            return;
        }
        if (f.third && now - lastChoir >= CHOIR_EVERY) choir(level, warden, in, now);
        if (heard == null) {
            settle(level, warden, now);
            return;
        }
        Vec3 at = heard.at();
        ServerPlayer target = heard.player() == null ? null : (ServerPlayer) level.getPlayerByUUID(heard.player());
        if (target != null) warden.setTarget(target);
        if (at.y < f.floorY() - 2.0 || f.blockedFor() > 60) {
            f.unblock();
            f.digTo(level, warden, at);
            return;
        }
        double d = Math.hypot(at.x - warden.getX(), at.z - warden.getZ());
        face(warden, at);
        if (f.third && !marks.isEmpty() && now - lastStep >= STEP_EVERY) {
            soundStep(level, warden, now);
            return;
        }
        if (f.phase() >= 2 && target != null && d > SWING_REACH && d <= LEAP_REACH && now - lastLeap >= LEAP_EVERY
                && f.director.admit(target.getUUID(), now, 20)) {
            leap(level, warden, target, now);
            return;
        }
        if (d >= 6.0 && now - lastLance >= LANCE_EVERY && (target == null || !target.getUUID().equals(inFlightAt))
                && f.director.admit(target == null ? null : target.getUUID(), now, 34)) {
            lance(level, warden, at, target, now, f.phase() >= 2 ? 3 : 1, in.size() >= 8 && f.phase() >= 2);
            return;
        }
        if (d <= SWING_REACH) {
            if (target != null && now - lastSwing >= SWING_EVERY && f.director.admit(target.getUUID(), now, 14)) {
                swing(level, warden, target, now, null);
            } else if (target == null && now % 60 == 0) {
                warden.setPose(Pose.SNIFFING); // a decoy: it stoops over the noise and finds nothing
                level.playSound(null, warden.blockPosition(), SoundEvents.WARDEN_SNIFF, SoundSource.HOSTILE, 2.0F, 1.0F);
                f.windup(30, null, () -> {
                    if (f.state == State.HUNT) warden.setPose(Pose.STANDING);
                });
            }
            return;
        }
        f.walk(level, warden, at, f.phase() >= 2 ? 0.2 : 0.17);
    }

    /** Nothing heard: it listens, drifts back to where it came up, and sniffs now and then. */
    private void settle(ServerLevel level, Warden warden, long now) {
        warden.setTarget(null);
        if (warden.position().distanceToSqr(f.home) > 9.0) f.walk(level, warden, f.home, 0.1);
        if (now % 200 == 0) {
            level.playSound(null, warden.blockPosition(), SoundEvents.WARDEN_TENDRIL_CLICKS, SoundSource.HOSTILE, 2.0F, 1.0F);
            level.broadcastEntityEvent(warden, (byte) 61);
        }
    }

    /** Swing: 14 ticks, a 100-degree arc 3.5 blocks deep, at the heard target only. {@code then} runs after it. */
    private void swing(ServerLevel level, Warden warden, ServerPlayer target, long now, @Nullable Runnable then) {
        busy = true;
        inFlightAt = target.getUUID();
        lastSwing = now;
        face(warden, target.position());
        level.broadcastEntityEvent(warden, (byte) 4);
        BossSound.play(level, warden.position(), "boss.warden.attack_wind", 2.0F, 1.0F);
        GroundArc arc = new GroundArc(warden.position(), warden.getYRot(), 0.0, SWING_REACH, 50.0, WardenFight.TEAL);
        f.windup(14, arc, () -> {
            level.playSound(null, warden.blockPosition(), SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.HOSTILE, 2.0F, 1.0F);
            if (target.isAlive() && arc.contains(target.position()) && Math.abs(target.getY() - warden.getY()) < 4.0) {
                f.strike(warden, target, "warden_swing", 0.35F, true);
            }
            f.windup(6, null, () -> {
                busy = false;
                inFlightAt = null;
                if (then != null) then.run();
            });
        });
    }

    /**
     * Sonic Lance: 34 ticks. The aim follows the heard spot for 20, then locks and a line burns along the floor through
     * walls; 14 ticks later the beam fires down it. {@code beams} of 3 is the Heart's Triple Lance, planned so a clear
     * patch is in reach ({@link LancePlan}); when the target's own Sound Marks leave none, the volley is held, still
     * charged and unlocked, until one exists (Ian, 2026-12-14).
     */
    private void lance(ServerLevel level, Warden warden, Vec3 at, @Nullable ServerPlayer target, long now, int beams,
            boolean second) {
        busy = true;
        lastLance = now;
        level.broadcastEntityEvent(warden, (byte) 62);
        level.playSound(null, warden.blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 3.0F, 1.0F);
        f.windup(20, null, () -> lockLance(level, warden, at, target, beams, second, 0));
    }

    /**
     * The lock at the end of a lance's aim. A Triple Lance with no clear patch to leave does not lock: it looks again
     * every {@link #HOLD_STEP} ticks, following its target, and locks when a mark has burst or the target has moved
     * and a patch exists. After {@link #HOLD_LIMIT} ticks (a mark's whole fuse) it lets the charge go unfired.
     */
    private void lockLance(ServerLevel level, Warden warden, Vec3 at, @Nullable ServerPlayer target, int beams,
            boolean second, int held) {
        Vec3 locked = target != null && target.isAlive() ? target.position() : at;
        face(warden, locked);
        List<Vec3> live = new ArrayList<>();
        for (Mark m : marks) live.add(m.at());
        List<LancePlan.Beam> fan = LancePlan.fan(warden.position(), locked, beams, live);
        if (fan.isEmpty()) {
            if (held >= HOLD_LIMIT) {
                lastLance = level.getGameTime();
                f.windup(16, null, () -> busy = false);
                return;
            }
            f.windup(HOLD_STEP, null, () -> lockLance(level, warden, at, target, beams, second, held + HOLD_STEP));
            return;
        }
        if (held > 0) lastLance = level.getGameTime();
        BossSound.play(level, warden.position(), "boss.warden.lance_lock", 2.0F, 1.0F);
        GroundTell lines = (lvl, progress) -> {
            for (LancePlan.Beam b : fan) new GroundLane(b.from(), b.to(), LancePlan.HALF_WIDTH, WardenFight.TEAL).draw(lvl, progress);
        };
        f.windup(14, lines, () -> {
            fireLances(level, warden, fan, null, "warden_lance", 0.4F);
            f.windup(16, null, () -> {
                busy = false;
                if (second) secondLance(level, warden, target);
            });
        });
    }

    /** Eight players: a second Triple Lance locks on the second-loudest, 30 ticks after the first. */
    private void secondLance(ServerLevel level, Warden warden, @Nullable ServerPlayer first) {
        ServerPlayer next = null;
        for (ServerPlayer p : f.fighters(level)) {
            if (p == first) continue;
            if (next == null || f.noise.noise(p.getUUID()) > f.noise.noise(next.getUUID())) next = p;
        }
        long now = level.getGameTime();
        if (next == null || f.state != State.HUNT || !f.director.admit(next.getUUID(), now, 34)) return;
        lance(level, warden, next.position(), next, now, 3, false);
    }

    private void fireLances(ServerLevel level, Mob warden, List<LancePlan.Beam> fan, @Nullable Vec3 from, String blow, float share) {
        level.playSound(null, warden.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 3.0F, 1.0F);
        Set<UUID> struck = new HashSet<>();
        for (LancePlan.Beam b : fan) {
            Vec3 run = b.to().subtract(b.from());
            int n = (int) (run.length() / 2.0);
            for (int i = 1; i <= n; i++) {
                Vec3 p = b.from().add(run.scale(i / (double) n));
                level.sendParticles(ParticleTypes.SONIC_BOOM, p.x, p.y + 1.6, p.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
            for (ServerPlayer p : f.fighters(level)) {
                if (struck.contains(p.getUUID()) || !b.strikes(p.position())) continue; // one beam a player a volley
                if (Math.abs(p.getY() - b.from().y) > 6.0) continue;
                struck.add(p.getUUID());
                f.strike(warden, p, blow, share, true);
            }
        }
    }

    // ---- the Listen -------------------------------------------------------------------------------------------------

    private void startListen(ServerLevel level, Warden warden, long now) {
        lastListen = now;
        spiked.clear();
        anyHeard = false;
        f.noise.forget();
        warden.setTarget(null);
        warden.setPose(Pose.SNIFFING); // stand-in for the kneel until the rig's own clip (palms on the floor)
        BossSound.play(level, warden.position(), "boss.warden.listen_drone", 3.0F, 1.0F);
        f.enter(State.LISTEN);
    }

    /** 30 ticks of drone, then 40 of silence in which whoever stirs is heard and a spike comes up where they stood. */
    void listenTick(ServerLevel level, Warden warden, List<ServerPlayer> in, long now) {
        int t = f.stateTicks;
        if (t <= 30) {
            if (t % 5 == 0) {
                level.sendParticles(WardenFight.TEAL, warden.getX(), warden.getY() + 0.1, warden.getZ(), 12, 1.5, 0.0, 1.5, 0.0);
            }
            return;
        }
        if (t <= 70) {
            for (ServerPlayer p : in) {
                UUID id = p.getUUID();
                if (!Boolean.TRUE.equals(f.stirred.get(id)) || !spiked.add(id)) continue;
                anyHeard = true;
                f.noise.expose(id, 60.0F);
                Vec3 at = p.position();
                level.playSound(null, p.blockPosition(), SoundEvents.SCULK_CLICKING, SoundSource.HOSTILE, 2.0F, 1.0F);
                if (f.phase() >= 2) level.sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y + 0.2, at.z, 8, 0.4, 0.1, 0.4, 0.01);
                f.windup(15, new GroundMark(at, 0.7, WardenFight.TEAL), () -> spike(level, warden, at, now));
            }
            return;
        }
        warden.setPose(Pose.STANDING);
        if (anyHeard) {
            f.enter(State.HUNT);
            return;
        }
        // Nobody stirred: it roars in frustration and takes half again as much for a while.
        warden.setPose(Pose.ROARING);
        level.playSound(null, warden.blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 3.0F, 1.2F);
        f.bonus = 1.5F;
        f.bonusUntil = now + (f.solo(level) ? 100 : 60);
        f.enter(State.VEXED);
    }

    private void spike(ServerLevel level, Mob warden, Vec3 at, long now) {
        for (int i = 0; i < 6; i++) {
            level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, at.x, at.y + i * 0.5, at.z, 4, 0.2, 0.1, 0.2, 0.02);
        }
        level.playSound(null, BlockPos.containing(at), SoundEvents.SCULK_BLOCK_BREAK, SoundSource.HOSTILE, 2.0F, 0.7F);
        for (ServerPlayer p : f.fighters(level)) {
            if (Math.hypot(p.getX() - at.x, p.getZ() - at.z) <= 0.7 && p.getY() >= at.y - 0.5 && p.getY() <= at.y + 3.0) {
                f.strike(warden, p, "warden_spike", 0.25F, false);
            }
        }
        if (f.phase() >= 2) { // the Deep Listen: a spike bursts the Sound Marks beside it
            for (Mark m : new ArrayList<>(marks)) {
                if (m.at().distanceToSqr(at) <= 4.0) burst(level, warden, m, level.getGameTime());
            }
        }
    }

    // ---- the Heart --------------------------------------------------------------------------------------------------

    /** A noise of 8 or more in the Heart leaves a mark where it was made, at most one a player every 20 ticks. */
    void mark(ServerLevel level, Player player, long now) {
        if (f.phase() < 2 || f.state == State.STALK) return;
        UUID id = player.getUUID();
        if (f.fighters(level).size() >= 8 && f.noise.noise(id) <= 30.0F) return;
        if (now - lastMark.getOrDefault(id, Long.MIN_VALUE / 2) < 20) return;
        lastMark.put(id, now);
        marks.add(new Mark(player.position(), now + (f.third ? MARK_FUSE_SHORT : MARK_FUSE), id));
        BossSound.play(level, player.position(), "boss.warden.sound_mark", 1.0F, 1.0F);
    }

    /** Every tick: draws the live marks, brighter and clicking as they come due, and bursts those whose time is up. */
    void tickMarks(ServerLevel level, Mob warden, long now) {
        graceUntil.values().removeIf(until -> until <= now);
        Iterator<Mark> it = new ArrayList<>(marks).iterator();
        while (it.hasNext()) {
            Mark m = it.next();
            long left = m.burstAt() - now;
            if (left <= 0) {
                burst(level, warden, m, now);
                continue;
            }
            if (now % 2 == 0) {
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4.0;
                    level.sendParticles(left <= 20 ? WardenFight.BONE : WardenFight.TEAL, m.at().x + Math.cos(a) * 0.75,
                            m.at().y + 0.08, m.at().z + Math.sin(a) * 0.75, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            if (left == 10) {
                level.playSound(null, BlockPos.containing(m.at()), SoundEvents.WARDEN_TENDRIL_CLICKS, SoundSource.HOSTILE, 1.0F, 1.6F);
            }
        }
    }

    private void burst(ServerLevel level, Mob warden, Mark m, long now) {
        if (!marks.remove(m)) return;
        level.sendParticles(ParticleTypes.SONIC_BOOM, m.at().x, m.at().y + 0.5, m.at().z, 1, 0.0, 0.0, 0.0, 0.0);
        BossSound.play(level, m.at(), "boss.warden.sound_burst", 1.5F, 1.0F);
        for (ServerPlayer p : f.fighters(level)) {
            if (graceUntil.getOrDefault(p.getUUID(), Long.MIN_VALUE) > now) continue;
            if (Math.hypot(p.getX() - m.at().x, p.getZ() - m.at().z) <= 0.75 && Math.abs(p.getY() - m.at().y) < 2.0) {
                f.strike(warden, p, "warden_sound_mark", 0.15F, false);
            }
        }
    }

    /** Rending Leap: 20 ticks; a white ring marks the landing (the target's spot at tick 5); a shock on landing. */
    private void leap(ServerLevel level, Warden warden, ServerPlayer target, long now) {
        busy = true;
        inFlightAt = target.getUUID();
        lastLeap = now;
        BossSound.play(level, warden.position(), "boss.warden.leap_chuff", 2.0F, 1.0F);
        Vec3 chest = warden.position().add(0.0, 2.2, 0.0);
        level.sendParticles(ParticleTypes.END_ROD, chest.x, chest.y, chest.z, 12, 0.2, 0.2, 0.2, 0.02); // the heart flashes white
        f.windup(5, null, () -> {
            Vec3 from = warden.position();
            Vec3 to = target.isAlive() ? target.position() : from;
            Vec3 run = new Vec3(to.x - from.x, 0.0, to.z - from.z);
            if (run.length() > LEAP_REACH) run = run.normalize().scale(LEAP_REACH);
            Vec3 land = new Vec3(from.x + run.x, GroundTell.surface(level, from.x + run.x, to.y, from.z + run.z), from.z + run.z);
            if (f.flat(land) > WardenFight.ARENA * WardenFight.ARENA) land = from;
            Vec3 at = land;
            f.windup(15, new GroundMark(at, 3.0, WardenFight.BONE), () -> {
                leapFrom = warden.position();
                leapTo = at;
                leapTicks = 0;
            });
        });
    }

    private void flyLeap(ServerLevel level, Warden warden) {
        Vec3 from = leapFrom, to = leapTo;
        if (from == null || to == null) return;
        leapTicks++;
        double t = Math.min(1.0, leapTicks / 8.0);
        Vec3 at = from.lerp(to, t).add(0.0, Math.sin(t * Math.PI) * 2.5, 0.0);
        warden.setPos(at.x, at.y, at.z);
        face(warden, to);
        if (t < 1.0) return;
        leapFrom = null;
        leapTo = null;
        level.playSound(null, warden.blockPosition(), SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.HOSTILE, 3.0F, 0.6F);
        level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, to.x, to.y + 0.2, to.z, 40, 1.5, 0.1, 1.5, 0.05);
        for (ServerPlayer p : f.fighters(level)) {
            double d = Math.hypot(p.getX() - to.x, p.getZ() - to.z);
            if (Math.abs(p.getY() - to.y) > 3.0) continue;
            if (d <= 1.5) f.strike(warden, p, "warden_leap", 0.30F, false);
            else if (d <= 3.0 && p.onGround()) f.strike(warden, p, "warden_shock", 0.15F, false); // a jump clears the shock
        }
        f.windup(10, null, () -> {
            busy = false;
            inFlightAt = null;
        });
    }

    // ---- Dissonant: the Otherside Answers ---------------------------------------------------------------------------

    /** The frame behind it lights with the Otherside's gloom and the four shriekers wake. */
    void othersideAnswers(ServerLevel level) {
        level.sendParticles(ParticleTypes.PORTAL, f.home.x, f.home.y + 4.0, f.home.z, 200, 3.0, 4.0, 3.0, 0.2);
        BossSound.play(level, f.home, "boss.warden.choir", 3.0F, 1.0F);
        lastChoir = level.getGameTime();
        lastStep = level.getGameTime();
    }

    /** Sound Step: it sinks into the loudest live mark, which flares white for 24 ticks, and rises there with a shock. */
    private void soundStep(ServerLevel level, Warden warden, long now) {
        Mark into = marks.stream().max(Comparator.comparingDouble(m -> f.noise.noise(m.by()))).orElse(null);
        if (into == null) return;
        busy = true;
        lastStep = now;
        marks.remove(into); // it is the Warden's now: it flares instead of bursting
        BossSound.play(level, into.at(), "boss.warden.sound_mark", 2.0F, 0.5F);
        level.sendParticles(ParticleTypes.SCULK_SOUL, warden.getX(), warden.getY() + 0.5, warden.getZ(), 30, 0.6, 0.8, 0.6, 0.02);
        f.windup(24, new GroundMark(into.at(), 3.0, WardenFight.BONE), () -> {
            warden.setPos(into.at().x, into.at().y, into.at().z);
            level.playSound(null, warden.blockPosition(), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 2.0F, 1.6F);
            level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, into.at().x, into.at().y + 0.2, into.at().z, 40, 1.5, 0.1, 1.5, 0.05);
            for (ServerPlayer p : f.fighters(level)) {
                if (Math.hypot(p.getX() - into.at().x, p.getZ() - into.at().z) <= 3.0 && Math.abs(p.getY() - into.at().y) < 3.0) {
                    f.strike(warden, p, "warden_shock", 0.25F, false);
                }
            }
            f.windup(10, null, () -> busy = false);
        });
    }

    /** Choir: each shrieker in turn round the compass lances the loudest player within 10 blocks of it. */
    private void choir(ServerLevel level, Warden warden, List<ServerPlayer> in, long now) {
        lastChoir = now;
        List<BlockPos> ring = f.shriekersNear(level);
        if (ring.isEmpty()) return;
        BlockPos shrieker = ring.get(choirTurn++ % ring.size());
        Vec3 from = Vec3.atBottomCenterOf(shrieker);
        ServerPlayer loudest = null;
        for (ServerPlayer p : in) {
            if (p.position().distanceToSqr(from) > 100.0 || f.noise.noise(p.getUUID()) <= 0.0F) continue;
            if (loudest == null || f.noise.noise(p.getUUID()) > f.noise.noise(loudest.getUUID())) loudest = p;
        }
        level.sendParticles(ParticleTypes.SCULK_SOUL, from.x, from.y + 0.8, from.z, 10, 0.2, 0.3, 0.2, 0.02); // the lit shrieker
        if (loudest == null || !f.director.admit(loudest.getUUID(), now, 34)) return;
        ServerPlayer target = loudest;
        level.playSound(null, shrieker, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 2.0F, 1.0F);
        f.windup(20, null, () -> {
            if (!target.isAlive()) return;
            List<LancePlan.Beam> one = LancePlan.fan(from, target.position(), 1, List.of());
            GroundTell line = (lvl, progress) -> new GroundLane(one.get(0).from(), one.get(0).to(), LancePlan.HALF_WIDTH,
                    WardenFight.BONE).draw(lvl, progress);
            f.windup(14, line, () -> fireLances(level, warden, one, from, "warden_choir", 0.3F));
        });
    }

    // ---- the Stalk --------------------------------------------------------------------------------------------------

    /** At half health: the roar, the lanterns, the flood, then 200 ticks of walking to where each player stood. */
    void startStalk(ServerLevel level, Warden warden, List<ServerPlayer> in, long now) {
        f.dropBlows();
        cancel();
        f.noise.forget();
        f.findLanterns(level);
        spots = new ArrayList<>();
        spot = 0;
        sniffing = 0;
        stalkEnd = 0;
        bell = false;
        caught = false;
        goingHome = false;
        warden.setTarget(null);
        warden.setPose(Pose.ROARING);
        level.playSound(null, warden.blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 3.0F, 0.8F);
        Vec3 chest = warden.position().add(0.0, 2.2, 0.0);
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                net.minecraft.world.level.block.Blocks.BONE_BLOCK.defaultBlockState()), chest.x, chest.y, chest.z, 40, 0.8, 0.8, 0.8, 0.1);
        f.enter(State.STALK);
    }

    void bellInStalk() {
        if (!caught) bell = true;
    }

    void stalkTick(ServerLevel level, Warden warden, List<ServerPlayer> in, long now) {
        int t = f.stateTicks;
        if (t <= 84) {
            if (t % 5 == 0) f.snuffLantern(level);
            if (t % 6 == 0 && t / 6 <= WardenFight.FLOOD) f.floodRing(level, t / 6);
            if (t == 84) {
                warden.setPose(Pose.STANDING);
                Vec3 here = warden.position();
                for (ServerPlayer p : in) spots.add(p.position());
                spots.sort(Comparator.comparingDouble(s -> s.distanceToSqr(here)));
            }
            return;
        }
        if (stalkEnd > 0) { // the sniff at the bell, or the walk back to the frame, is done: the ribs open
            if (--stalkEnd > 0) return;
            warden.setPose(Pose.STANDING);
            endStalk(level, warden, now, goingHome && !caught && !bell);
            return;
        }
        if (caught) return; // its swing is winding up; it ends the Stalk when it lands
        // What it hears: within 6 blocks anything but standing still; beyond, anything but a sneak.
        if (!goingHome || sniffing > 0) {
            for (ServerPlayer p : in) {
                UUID id = p.getUUID();
                boolean stirred = Boolean.TRUE.equals(f.stirred.get(id));
                boolean near = p.distanceToSqr(warden) <= 36.0;
                if (!(stirred || (near && f.movedBy.getOrDefault(id, 0.0) > 0.02))) continue;
                caught = true;
                Vec3 to = p.position();
                Vec3 gap = warden.position().subtract(to).multiply(1, 0, 1);
                if (gap.length() > 2.5) { // it is on them in a stride
                    Vec3 beside = to.add(gap.normalize().scale(2.5));
                    warden.setPos(beside.x, GroundTell.surface(level, beside.x, to.y, beside.z), beside.z);
                }
                warden.setPose(Pose.STANDING);
                swing(level, warden, p, now, () -> endStalk(level, warden, level.getGameTime(), false));
                return;
            }
        }
        if (bell) { // the cautious way out: it goes to the bell and sniffs it
            Vec3 at = f.centreVec();
            if (Math.hypot(at.x - warden.getX(), at.z - warden.getZ()) > 2.5) {
                f.walk(level, warden, at, 0.25);
            } else {
                warden.setPose(Pose.SNIFFING);
                level.playSound(null, warden.blockPosition(), SoundEvents.WARDEN_SNIFF, SoundSource.HOSTILE, 2.0F, 1.0F);
                stalkEnd = 30;
            }
            return;
        }
        if (sniffing > 0) {
            if (--sniffing == 0) {
                warden.setPose(Pose.STANDING);
                spot++;
            }
            return;
        }
        if (spot >= spots.size() || t >= 84 + 200) { // nobody heard: back to the frame, and the heart is exposed
            goingHome = true;
            if (warden.position().distanceToSqr(f.home) > 4.0 && t < 84 + 200 + 100 && f.walk(level, warden, f.home, 0.25)) return;
            stalkEnd = 1;
            return;
        }
        Vec3 to = spots.get(spot);
        if (Math.hypot(to.x - warden.getX(), to.z - warden.getZ()) > 1.5) {
            if (!f.walk(level, warden, to, 0.2) && f.blockedFor() > 20) {
                f.unblock();
                spot++; // it cannot reach that spot: on to the next
            }
        } else {
            warden.setPose(Pose.SNIFFING); // stooped, its head at chest height, where you were
            level.playSound(null, warden.blockPosition(), SoundEvents.WARDEN_SNIFF, SoundSource.HOSTILE, 2.0F, 1.0F);
            sniffing = 30;
        }
    }

    /** The ribs swing open and the Heart begins; a clean Stalk leaves the heart exposed, x2 for 100 ticks. */
    private void endStalk(ServerLevel level, Warden warden, long now, boolean clean) {
        f.openHeart(level, warden);
        if (clean) {
            f.bonus = 2.0F;
            f.bonusUntil = now + 100;
        }
        lastListen = now;
        cancel();
        f.enter(State.HUNT);
    }
}
