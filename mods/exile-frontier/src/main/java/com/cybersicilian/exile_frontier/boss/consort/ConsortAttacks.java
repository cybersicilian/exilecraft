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
 *
 * <p>Slice 2 (#3147, not compiled): while burdened it fans at its top cutter on the cradle's own clock
 * ({@link #burdenedFan}); after the Veil the fan is refracted (seven shards over 90°, two more for each gleamlet that
 * merged since the last, and any gleamlet in the arc lit white), the majors turn plunge pair, swallow, prism lance
 * ({@link ConsortLate}), the minors add the starfall, and whoever hangs {@link #ALOFT} above the floor for
 * {@link #ALOFT_TICKS} ticks is the next blink burst's mark. With Dissonant's twin beside it ({@link ConsortPair}) the
 * twin fans {@link #CROSSFIRE} ticks after and takes the pair's second plunge.
 */
final class ConsortAttacks {
    /** Weights of its attack damage: the plunge is the unit (35%). */
    static final float SHARD = 0.34F, BURST = 0.29F, TOUCH = 0.29F, PLUNGE = 1.0F;
    static final int MAJOR = 200, MAJOR_LATE = 180, MINOR = 80, MINOR_LATE = 70, MINOR_GAP = 15;
    static final int PLUNGE_FOLLOW = 30, PLUNGE_LOCK = 15;
    static final double PLUNGE_RISE = 10.0, PLUNGE_RADIUS = 4.0, RING_SPEED = 0.15, PLUNGE_THROW = 0.9;
    static final double FAN_HALF = 30.0, BURST_REACH = 10.0;
    static final int FAN_SHARDS = 5, BURST_SHARDS = 8, TOUCH_EVERY = 20;
    static final int LATE_SHARDS = 7, CROWD_SHARDS = 9, MERGE_SHARDS = 2, CROSSFIRE = 15, ALOFT_TICKS = 100;
    static final double LATE_HALF = 45.0, ALOFT = 20.0;

    /** A fan owed on a clock of its own (the burdened fan, the twin's crossfire): who, and when it locks and flies. */
    private record Owed(UUID target, long locks, long flies) {
    }

    private final GleamConsortEntity consort;
    private int major = 120, minor = 50, majors;
    private long majorLands = Long.MIN_VALUE;
    /** Who each volley has struck: one shard a volley a player. */
    private final Map<UUID, Set<UUID>> volleys = new HashMap<>();
    private final Map<UUID, Long> touched = new HashMap<>();
    private final Map<UUID, Integer> aloft = new HashMap<>();
    private final ConsortLate late;
    private int bonus;
    private @Nullable Owed owed;
    private @Nullable Vec3 owedAim;

    ConsortAttacks(GleamConsortEntity consort) {
        this.consort = consort;
        this.late = new ConsortLate(consort);
    }

    /** The starfall and the lance. */
    ConsortLate late() {
        return late;
    }

    /** A gleamlet merged: its next fan throws two more shards. */
    void merged() {
        bonus += MERGE_SHARDS;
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
        if (--major <= 0) {
            // The Courtship alternates the plunge (the farthest) and the swallow (the nearest); after the Veil the
            // majors turn plunge pair, swallow, prism lance.
            int turn = late ? majors % 3 : majors % 2;
            boolean began;
            if (turn == 1) {
                Player mark = consort.swallow().mark(level); // Hollow: whoever freed the last captive is next
                began = consort.swallow().start(level, mark != null ? mark : nearest(target));
            } else if (turn == 2) {
                began = this.late.lance(level, target);
                if (began) majorLands = now() + ConsortLate.LANCE_WHOLE;
            } else {
                began = plunge(level, target, late ? (consort.players(GleamConsortEntity.PRESENT).size() >= 8 ? 2 : 1) : 0);
            }
            if (began) {
                majors++;
                major = late ? MAJOR_LATE : MAJOR;
                return;
            }
        }
        if (--minor <= 0 && now() + ConsortRig.FAN_TELL > majorLands + MINOR_GAP) {
            Player high = highest(level);
            int pick = consort.getRandom().nextInt(late ? 3 : 2);
            boolean fired = high != null ? burst(level, high)
                    : pick == 0 ? fan(level, target) : pick == 1 ? burst(level, target) : this.late.starfall(level);
            minor = fired ? (late ? MINOR_LATE : MINOR) : 10;
        }
    }

    /** Whoever has hung {@link #ALOFT} over the floor for {@link #ALOFT_TICKS}: the next blink burst is theirs. */
    private @Nullable Player highest(ServerLevel level) {
        for (Map.Entry<UUID, Integer> e : aloft.entrySet()) {
            if (e.getValue() < ALOFT_TICKS) continue;
            Player p = level.getPlayerByUUID(e.getKey());
            if (p != null && p.isAlive()) {
                e.setValue(0);
                return p;
            }
        }
        return null;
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
        late.tick(level);
        double floor = consort.bed().y;
        for (Player p : consort.players(GleamConsortEntity.PRESENT)) {
            if (p.getY() > floor + ALOFT) aloft.merge(p.getUUID(), 1, Integer::sum);
            else aloft.remove(p.getUUID());
        }
        tickOwed(level);
    }

    /**
     * Burdened, it still fans: at its top cutter, on the cradle's clock, with the same tell and lock as any fan. It
     * holds nothing up: the cradle keeps turning and the captive keeps digesting.
     */
    void burdenedFan(ServerLevel level, Player at) {
        fanIn(level, at, 0);
    }

    /** A fan owed {@code delay} ticks from now (the twin's crossfire: the two tells and locks never coincide). */
    void fanIn(ServerLevel level, LivingEntity at, int delay) {
        if (owed != null) return;
        long start = now() + delay;
        owed = new Owed(at.getUUID(), start + ConsortRig.FAN_LOCK, start + ConsortRig.FAN_TELL);
        owedAim = at.getEyePosition();
    }

    private void tickOwed(ServerLevel level) {
        if (owed == null || owedAim == null) return;
        long now = now();
        if (consort.veiled() || consort.isDeadOrDying()) {
            owed = null;
            return;
        }
        long start = owed.flies - ConsortRig.FAN_TELL;
        if (now < start) return;
        if (now == start) {
            consort.act(Act.FAN_CHARGE);
            chime(level);
        }
        if (now < owed.locks && level.getEntity(owed.target) instanceof LivingEntity t && t.isAlive()) owedAim = t.getEyePosition();
        if (now == owed.locks) lock(level);
        int n = shards();
        double half = half();
        if (consort.tickCount % 3 == 0) drawFan(level, owedAim, n, half);
        if (now < owed.flies) return;
        owed = null;
        loose(level, owedAim, n, half);
    }

    /** How many shards its fan throws now, and how wide: five over 60°; after the Veil seven over 90° (nine for eight). */
    private int shards() {
        boolean late = consort.phase() >= 2;
        int n = !late ? FAN_SHARDS : consort.players(GleamConsortEntity.PRESENT).size() >= 8 ? CROWD_SHARDS : LATE_SHARDS;
        return n + bonus;
    }

    private double half() {
        return consort.phase() >= 2 ? LATE_HALF : FAN_HALF;
    }

    private void loose(ServerLevel level, Vec3 aim, int n, double half) {
        consort.act(Act.FAN_RELEASE);
        ConsortRig.sound(level, consort.position(), ConsortRig.S_SHARD_FIRE, 2.5F, 1.0F);
        bonus = 0;
        UUID volley = UUID.randomUUID();
        Vec3 flat = new Vec3(aim.x - consort.getX(), 0.0, aim.z - consort.getZ());
        Vec3 out = flat.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, consort.getYRot()) : flat.normalize();
        Vec3 from = core().add(out.scale(consort.getBbWidth() / 2.0 + 0.2));
        Vec3 dir = aim.subtract(from);
        for (int i = 0; i < n; i++) {
            double turn = -half + 2.0 * half * i / (n - 1);
            GleamShard.loose(level, consort, from, dir.yRot((float) Math.toRadians(turn)), volley, SHARD);
        }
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
        aloft.clear();
        owed = null;
        bonus = 0;
        late.clear();
        GleamletEntity.clear(level, consort);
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
        int n = shards();
        double half = half();
        GroundTell lanes = (lvl, progress) -> {
            if (progress * ConsortRig.FAN_TELL < ConsortRig.FAN_LOCK) aim[0] = target.getEyePosition();
            if (consort.tickCount % 3 == 0) drawFan(lvl, aim[0], n, half);
        };
        GleamConsortEntity twin = consort.pair().other(level);
        if (twin != null) twin.attacks().fanIn(level, target, CROSSFIRE);
        consort.windUp(ConsortRig.FAN_LOCK, null, () -> lock(level));
        consort.windUp(ConsortRig.FAN_TELL, lanes, () -> loose(level, aim[0], n, half));
        return true;
    }

    /**
     * The fan's lanes on the floor, as far as the shards fly. After the Veil any gleamlet in the arc turns its prism
     * to the Consort and glows white, and the two lanes it will add are drawn in thin white lines.
     */
    private void drawFan(ServerLevel level, Vec3 aim, int n, double half) {
        Vec3 from = consort.position();
        Vec3 flat = new Vec3(aim.x - from.x, 0.0, aim.z - from.z);
        if (flat.lengthSqr() < 1.0E-4) return;
        flat = flat.normalize();
        for (int i = 0; i < n; i++) {
            Vec3 lane = flat.yRot((float) Math.toRadians(-half + 2.0 * half * i / (n - 1)));
            for (double d = 3.0; d <= GleamShard.RANGE; d += 1.5) {
                Vec3 p = from.add(lane.scale(d));
                double y = GroundTell.surface(level, p.x, from.y, p.z);
                level.sendParticles(ConsortRig.WHITE, p.x, y + 0.1, p.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        if (consort.phase() < 2) return;
        double cos = Math.cos(Math.toRadians(half));
        for (GleamletEntity g : GleamletEntity.of(level, consort)) {
            Vec3 to = new Vec3(g.getX() - from.x, 0.0, g.getZ() - from.z);
            if (to.lengthSqr() < 1.0E-4 || to.length() > GleamShard.RANGE || to.normalize().dot(flat) < cos) continue;
            g.light(6);
            for (int side = -1; side <= 1; side += 2) {
                Vec3 lane = to.normalize().yRot((float) Math.toRadians(GleamShard.REFRACT * side));
                for (double d = 1.0; d <= 8.0; d += 1.0) {
                    Vec3 p = g.position().add(lane.scale(d));
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, p.x, g.getY() + 0.4, p.z, 1, 0.0, 0.0, 0.0, 0.0);
                }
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

    /**
     * The plunge on {@code target}; with {@code more}, the plunge pair: once it lands, another whole plunge (rise,
     * follow and lock) on another player, {@code more} times. Alone against one player the pair's second is a fan
     * instead; with Dissonant's twin the second drop is the twin's.
     */
    boolean plunge(ServerLevel level, LivingEntity target, int more) {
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
                    consort.fly(new Leap(consort.position(), land, ConsortRig.DROP_TICKS, 0.0), () -> {
                        landPlunge(level, land);
                        if (more > 0) second(level, target, more - 1);
                    });
                }));
        return true;
    }

    /** The pair's second drop: on someone other than {@code first}, the farthest from where it landed. */
    private void second(ServerLevel level, LivingEntity first, int more) {
        Player next = null;
        double far = -1.0;
        for (Player p : consort.players(GleamConsortEntity.PRESENT)) {
            if (p == first || consort.swallow().holds(p)) continue;
            double d = p.distanceToSqr(consort);
            if (d > far) {
                far = d;
                next = p;
            }
        }
        if (next == null) { // one player: a fan follows the plunge, never the same ring twice
            if (first.isAlive()) fanIn(level, first, 10);
            return;
        }
        GleamConsortEntity twin = consort.pair().other(level);
        if (twin != null && !twin.busy()) twin.attacks().plunge(level, next, more);
        else plunge(level, next, more);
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
        // Four gel puddles round the ring's edge: a slow for 100 ticks (ConsortArena).
        for (int i = 0; i < 4; i++) {
            double a = Math.toRadians(45.0 + 90.0 * i);
            double x = at.x + Mth.cos((float) a) * PLUNGE_RADIUS, z = at.z + Mth.sin((float) a) * PLUNGE_RADIUS;
            level.sendParticles(ConsortRig.fx(ConsortRig.P_DROP), x, at.y + 0.2, z, 12, 0.6, 0.05, 0.6, 0.02);
            consort.rimArena().puddle(level, new Vec3(x, at.y, z));
        }
    }
}
