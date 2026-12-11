package com.cybersicilian.exile_frontier.boss.consort;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.consort.ConsortRig.Act;
import com.cybersicilian.exile_frontier.boss.consort.GleamConsortEntity.Blow;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Gleam Consort's blows, slice 1 (docs/bosses/12-gleam-consort.md § Attacks, #3025): each a fair blow through
 * {@code FrontierBoss.windup}, asked of the {@code AttackDirector} first, with the shared lock cue (a rising glass
 * chime through every tell; when it cuts off, the blow is committed and stops tracking you). Damage is its attack
 * damage (the plunge's blow, 35% of an on-band player's health) times the blow's weight.
 * <ul>
 *   <li><b>Shard fan</b> (minor): the front plates lift and the spikes brighten, 25 ticks, aim locked at 15; five of its
 *   own {@link GleamShard}s in a 60° fan, their lanes drawn on the floor. At most one shard a fan per player.</li>
 *   <li><b>Blink burst</b> (minor): its echo stands at the destination for 20 ticks (drawn in motes, no hitbox); it
 *   blinks there and throws eight shards out at 45° steps.</li>
 *   <li><b>Plunge</b> (major): it rises 10 blocks over 20 ticks; a ring of radius 4 follows the target at 0.15 blocks a
 *   tick for 30 ticks (white), then locks (violet) for 15 with the chime cut; it drops onto it in 6. Whoever is inside
 *   is thrown up, with 20 ticks of grace.</li>
 * </ul>
 * Majors come every {@link #MAJOR} ticks, minors every {@link #MINOR}, never a minor landing within 15 ticks of a major.
 * Phase two's refracted fans, starfall, plunge pairs and lance come with the gleamlets in slice 2, as does the swallow.
 */
final class ConsortAttacks {
    /** Weights of its attack damage: the plunge is the unit (35%). */
    static final float SHARD = 0.34F, BURST = 0.29F, TOUCH = 0.29F, PLUNGE = 1.0F;
    static final int MAJOR = 200, MAJOR_LATE = 180, MINOR = 80, MINOR_LATE = 70, MINOR_GAP = 15;
    static final int PLUNGE_FOLLOW = 30, PLUNGE_LOCK = 15;
    static final double PLUNGE_RISE = 10.0, PLUNGE_RADIUS = 4.0, RING_SPEED = 0.15, PLUNGE_THROW = 0.9;
    static final double FAN_HALF = 30.0, BURST_REACH = 10.0;
    static final int FAN_SHARDS = 5, BURST_SHARDS = 8, TOUCH_EVERY = 20;

    private final GleamConsortEntity consort;
    private int major = 120, minor = 50, majors;
    private long majorLands = Long.MIN_VALUE;
    /** Who each volley has struck: one shard a volley a player. */
    private final Map<UUID, Set<UUID>> volleys = new HashMap<>();
    private final Map<UUID, Long> touched = new HashMap<>();

    ConsortAttacks(GleamConsortEntity consort) {
        this.consort = consort;
    }

    private long now() {
        return consort.level().getGameTime();
    }

    /** Server: picks and starts its next blow when it is free. */
    void tick(ServerLevel level) {
        if (consort.busy()) return;
        LivingEntity target = consort.getTarget();
        if (target == null || !target.isAlive()) return;
        boolean late = consort.phase() >= 2;
        if (--major <= 0) { // majors alternate the plunge (the farthest) and the swallow (the nearest)
            boolean swallow = majors % 2 == 1;
            LivingEntity near = swallow ? nearest(target) : target;
            if (swallow ? consort.swallow().start(level, near) : plunge(level, target)) {
                majors++;
                major = late ? MAJOR_LATE : MAJOR;
                return;
            }
        }
        if (--minor <= 0 && now() + ConsortRig.FAN_TELL > majorLands + MINOR_GAP) {
            boolean fired = consort.getRandom().nextBoolean() ? fan(level, target) : burst(level, target);
            minor = fired ? (late ? MINOR_LATE : MINOR) : 10;
        }
    }

    /** The player nearest it, the swallow's mark ({@code fallback} with nobody near). */
    private LivingEntity nearest(LivingEntity fallback) {
        LivingEntity best = fallback;
        double d = consort.distanceToSqr(fallback);
        for (Player p : consort.players(GleamConsortEntity.PRESENT)) {
            if (consort.distanceToSqr(p) < d) {
                d = consort.distanceToSqr(p);
                best = p;
            }
        }
        return best;
    }

    /** Server, every tick: forgets finished volleys. */
    void tickHazards(ServerLevel level) {
        if (consort.tickCount % 100 == 0) volleys.clear();
    }

    /** Touching it: 10% and a soft push, once each {@link #TOUCH_EVERY} ticks a player. */
    void touch(ServerLevel level) {
        for (Player p : level.getEntitiesOfClass(Player.class, consort.getBoundingBox().inflate(0.3),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative())) {
            long last = touched.getOrDefault(p.getUUID(), Long.MIN_VALUE);
            if (now() - last < TOUCH_EVERY) continue;
            touched.put(p.getUUID(), now());
            if (consort.strike(p, Blow.TOUCH, TOUCH, 0.0)) {
                Vec3 out = p.position().subtract(consort.position());
                p.knockback(0.6, -out.x, -out.z);
            }
        }
    }

    /** True the first time {@code p} is struck by {@code volley} (one shard a fan a player). */
    boolean struck(Player p, @Nullable UUID volley) {
        if (volley == null) return true;
        return volleys.computeIfAbsent(volley, v -> new HashSet<>()).add(p.getUUID());
    }

    /** The Veil: every tell fades out without landing. */
    void fadeAll() {
        major = Math.max(major, 60);
        minor = Math.max(minor, 40);
    }

    /** Takes down everything it left (death, reset). */
    void clear(ServerLevel level) {
        volleys.clear();
        touched.clear();
    }

    private Vec3 core() {
        return consort.position().add(0.0, 3.6, 0.0);
    }

    private void chime(ServerLevel level) {
        ConsortRig.sound(level, consort.position(), ConsortRig.S_CHIME_CHARGE, 2.0F, 1.0F);
        Vec3 c = core();
        level.sendParticles(ConsortRig.fx(ConsortRig.P_CHIME), c.x, c.y + 1.0, c.z, 1, 0.0, 0.0, 0.0, 0.0);
    }

    private void lock(ServerLevel level) {
        ConsortRig.sound(level, consort.position(), ConsortRig.S_CHIME_LOCK, 2.0F, 1.0F);
        Vec3 c = core();
        level.sendParticles(ConsortRig.fx(ConsortRig.P_CHIME), c.x, c.y + 1.0, c.z, 2, 0.2, 0.2, 0.2, 0.0);
    }

    // ---- the shard fan ----

    private boolean fan(ServerLevel level, LivingEntity target) {
        if (!consort.director().admit(target.getUUID(), now(), ConsortRig.FAN_TELL)) return false;
        Vec3[] aim = {target.getEyePosition()};
        consort.face(target.position());
        consort.act(Act.FAN_CHARGE);
        chime(level);
        GroundTell lanes = (lvl, progress) -> {
            if (progress * ConsortRig.FAN_TELL < ConsortRig.FAN_LOCK) aim[0] = target.getEyePosition();
            if (consort.tickCount % 3 == 0) drawFan(lvl, aim[0]);
        };
        consort.windUp(ConsortRig.FAN_LOCK, null, () -> lock(level));
        consort.windUp(ConsortRig.FAN_TELL, lanes, () -> {
            consort.act(Act.FAN_RELEASE);
            ConsortRig.sound(level, consort.position(), ConsortRig.S_SHARD_FIRE, 2.5F, 1.0F);
            UUID volley = UUID.randomUUID();
            Vec3 from = core().add(Vec3.directionFromRotation(0.0F, consort.getYRot()).scale(2.2));
            Vec3 dir = aim[0].subtract(from);
            for (int i = 0; i < FAN_SHARDS; i++) {
                double turn = -FAN_HALF + 2.0 * FAN_HALF * i / (FAN_SHARDS - 1);
                GleamShard.loose(level, consort, from, dir.yRot((float) Math.toRadians(turn)), volley, SHARD);
            }
        });
        return true;
    }

    /** The fan's five lanes on the floor, as far as the shards fly. */
    private void drawFan(ServerLevel level, Vec3 aim) {
        Vec3 from = consort.position();
        Vec3 flat = new Vec3(aim.x - from.x, 0.0, aim.z - from.z);
        if (flat.lengthSqr() < 1.0E-4) return;
        flat = flat.normalize();
        for (int i = 0; i < FAN_SHARDS; i++) {
            Vec3 lane = flat.yRot((float) Math.toRadians(-FAN_HALF + 2.0 * FAN_HALF * i / (FAN_SHARDS - 1)));
            for (double d = 3.0; d <= GleamShard.RANGE; d += 1.5) {
                Vec3 p = from.add(lane.scale(d));
                double y = GroundTell.surface(level, p.x, from.y, p.z);
                level.sendParticles(ConsortRig.WHITE, p.x, y + 0.1, p.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    // ---- the blink burst ----

    private boolean burst(ServerLevel level, LivingEntity target) {
        if (!consort.director().admit(null, now(), ConsortRig.BLINK_TELL)) return false;
        Vec3 to = blinkSpot(target.position());
        consort.act(Act.BLINK_OUT);
        consort.setCoreLight(0.35F);
        ConsortRig.sound(level, to, ConsortRig.S_BLINK_OUT, 2.0F, 1.0F);
        GroundTell echo = (lvl, progress) -> {
            if (consort.tickCount % 2 == 0) drawEcho(lvl, to);
        };
        consort.windUp(ConsortRig.BLINK_TELL, echo, () -> {
            consort.teleportTo(to.x, to.y, to.z);
            consort.act(Act.BLINK_IN);
            consort.setCoreLight(0.8F);
            ConsortRig.sound(level, to, ConsortRig.S_BLINK_IN, 2.0F, 1.0F);
            UUID volley = UUID.randomUUID();
            Vec3 c = core();
            for (int i = 0; i < BURST_SHARDS; i++) {
                Vec3 dir = new Vec3(0.0, 0.0, 1.0).yRot((float) Math.toRadians(45.0 * i));
                GleamShard.loose(level, consort, c.add(dir.scale(2.2)), dir, volley, BURST);
            }
        });
        return true;
    }

    /** A spot near {@code near} within its leash, on the floor. */
    private Vec3 blinkSpot(Vec3 near) {
        Vec3 bed = consort.bed();
        Vec3 off = near.subtract(consort.position());
        Vec3 want = consort.position().add(off.normalize().scale(Math.min(BURST_REACH, off.length() * 0.6)));
        Vec3 fromBed = new Vec3(want.x - bed.x, 0.0, want.z - bed.z);
        if (fromBed.length() > GleamConsortEntity.LEASH - 2.0) {
            want = bed.add(fromBed.normalize().scale(GleamConsortEntity.LEASH - 2.0));
        }
        return new Vec3(want.x, GroundTell.surface((ServerLevel) consort.level(), want.x, consort.getY(), want.z), want.z);
    }

    /** Its echo: the Consort's box outlined in motes where it will be, at a third of its light. */
    private void drawEcho(ServerLevel level, Vec3 at) {
        double half = consort.getBbWidth() / 2.0, h = consort.getBbHeight();
        for (int i = 0; i < 12; i++) {
            double a = consort.getRandom().nextDouble() * Math.PI * 2.0;
            double x = at.x + Math.cos(a) * half, z = at.z + Math.sin(a) * half;
            level.sendParticles(ConsortRig.fx(ConsortRig.P_MOTE), x, at.y + 1.5 + consort.getRandom().nextDouble() * (h - 1.5), z,
                    1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** Leash: past its reach from the bed, it blinks home (an echo first, as every blink). */
    void blinkHome(ServerLevel level) {
        Vec3 bed = consort.bed();
        consort.act(Act.BLINK_OUT);
        consort.windUp(ConsortRig.BLINK_TELL, (lvl, p) -> drawEcho(lvl, bed), () -> {
            consort.teleportTo(bed.x, bed.y, bed.z);
            consort.act(Act.BLINK_IN);
        });
    }

    // ---- the plunge ----

    private boolean plunge(ServerLevel level, LivingEntity target) {
        int whole = ConsortRig.RISE_TICKS + PLUNGE_FOLLOW + PLUNGE_LOCK + ConsortRig.DROP_TICKS;
        if (!consort.director().admit(target.getUUID(), now(), whole)) return false;
        majorLands = now() + whole;
        Vec3 from = consort.position(), top = from.add(0.0, PLUNGE_RISE, 0.0);
        Vec3[] ring = {target.position()};
        consort.act(Act.RISE);
        chime(level);
        ConsortRig.sound(level, from, ConsortRig.S_PLUNGE_RISE, 2.5F, 1.0F);
        int[] t = {0};
        GroundTell follow = (lvl, progress) -> {
            int tick = t[0]++;
            boolean locked = tick >= ConsortRig.RISE_TICKS + PLUNGE_FOLLOW;
            if (!locked && tick >= ConsortRig.RISE_TICKS) {
                Vec3 to = target.position().subtract(ring[0]);
                Vec3 step = new Vec3(to.x, 0.0, to.z);
                if (step.length() > RING_SPEED) step = step.normalize().scale(RING_SPEED);
                ring[0] = ring[0].add(step);
            }
            if (tick == ConsortRig.RISE_TICKS + PLUNGE_FOLLOW) lock(lvl);
            new GroundMark(ring[0], PLUNGE_RADIUS, locked ? ConsortRig.VIOLET : ConsortRig.WHITE).draw(lvl, progress);
        };
        consort.windUp(whole, follow, () -> {});
        consort.fly(new Leap(from, top, ConsortRig.RISE_TICKS, 0.0), () ->
                consort.fly(new Leap(top, top, PLUNGE_FOLLOW + PLUNGE_LOCK, 0.0), () -> {
                    consort.act(Act.PLUNGE_DROP);
                    Vec3 land = new Vec3(ring[0].x, GroundTell.surface(level, ring[0].x, ring[0].y, ring[0].z), ring[0].z);
                    consort.fly(new Leap(consort.position(), land, ConsortRig.DROP_TICKS, 0.0), () -> landPlunge(level, land));
                }));
        return true;
    }

    private void landPlunge(ServerLevel level, Vec3 at) {
        consort.act(Act.LAND);
        ConsortRig.sound(level, at, ConsortRig.S_PLUNGE_LAND, 4.0F, 1.0F);
        BossImpact.shake(level, at, 24.0, 0.7F, 16);
        level.sendParticles(ConsortRig.fx(ConsortRig.P_DROP), at.x, at.y + 0.3, at.z, 50, PLUNGE_RADIUS * 0.5, 0.2,
                PLUNGE_RADIUS * 0.5, 0.15);
        for (Player p : consort.players(PLUNGE_RADIUS + 1.0)) {
            Vec3 off = p.position().subtract(at);
            if (off.x * off.x + off.z * off.z > PLUNGE_RADIUS * PLUNGE_RADIUS || Math.abs(off.y) > 3.0) continue;
            if (consort.strike(p, Blow.PLUNGE, PLUNGE, PLUNGE_THROW)) consort.director().grace(p.getUUID(), now());
        }
        // Four gel puddles round the ring's edge (40% slow, 100 ticks) come with the arena's fight blocks in slice 2.
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(45.0 + 90.0 * i);
            double x = at.x + Mth.cos((float) a) * PLUNGE_RADIUS, z = at.z + Mth.sin((float) a) * PLUNGE_RADIUS;
            level.sendParticles(ConsortRig.fx(ConsortRig.P_DROP), x, at.y + 0.2, z, 12, 0.6, 0.05, 0.6, 0.02);
        }
    }
}
