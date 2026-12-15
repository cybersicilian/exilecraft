package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundPath;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterEntity.Leg;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Act;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.Mode;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

/**
 * The Splinter Matriarch's phase two (docs/bosses/03-splinter-matriarch.md § Phase two: the swarm). She no longer
 * crawls; she moves by shattering. One attack starts at most every {@link #PERIOD} ticks, each asked of the director.
 *
 * <ul>
 *   <li><b>Shatter-run</b>: her cracks crackle for {@link #RUN_TELL} ticks while the path she will take lights faintly
 *   and its end flares ({@link GroundPath}); then she bursts into a stream that runs it (along her strand, round the
 *   knot and out another; up a wall to a peg; down and over the floor) and reforms at its end. The stream cuts whoever
 *   stands within a block of it, the reform shoves whoever stands on the spot, and every strand a run goes along has
 *   both its pegs cracked by a tenth, so the web frays as the fight goes on.</li>
 *   <li><b>Shard volley II</b>: phase one's volley with two shards more, fired twice 15 ticks apart.</li>
 *   <li><b>Pluck</b>: phase one's, from a strand she reformed on ({@link MatriarchStrands}).</li>
 *   <li><b>Converge</b>: she shatters whole and a dozen splinters run to points round the walls; one player gets a
 *   ring and a rising, discordant chord, and a line is drawn from every splinter to the ring. The ring follows them
 *   until {@link #LOCK} ticks before it lands; then the splinters fly their lines, cutting whoever stands on one, and
 *   she reforms in the ring.</li>
 *   <li>Phase three (Dissonant, {@link MatriarchDiscord}): on her web she strikes up a <b>harp run</b>
 *   ({@link MatriarchStrands#harp}); every reform is a <b>reform burst</b>, a low ring of light at her feet through the
 *   reform and then {@link #BURST_SHARDS} shards flying out flat at knee height, {@link MatriarchShard#BURST_REACH}
 *   blocks (stand behind a ridge, beyond their reach, or jump them); and every shatter-run leaves a <b>brood
 *   trail</b>, {@link #TRAIL} splinterlings dropped along its path, up to her brood's cap.</li>
 *   <li>On the floor with someone at her fangs, her bite; otherwise her brood. Her pounce, venom and web are phase
 *   one's (Ian, 2026-12-03: the swarm's own moves plus her bite), so the shatter turns the fight into a new one.</li>
 * </ul>
 *
 * <p>For {@link #EXPOSED} ticks after any reform she takes a quarter again from every blow: wait where she is going.
 */
final class MatriarchSwarm {
    private static final BossParticles.Set FX = BossParticles.of("splinter_matriarch");
    static final int PERIOD = 40;
    /** The run's tell (her burst clip bursts on its last frame), her reform clip, and how long she is exposed after. */
    static final int RUN_TELL = 20, REFORM = 30, EXPOSED = 30;
    /** The stream's pace (blocks a tick) and reach, the reform's shove ring, and how far from her target a floor run ends. */
    static final double STREAM = 0.8, STREAM_REACH = 1.0, SHOVE_RING = 2.0, FLOOR_RUN = 4.0;
    /** Damage (rung 2, about 28.5 health on band): 12% from the stream, 8% at the reform; then what exposure and a run cost. */
    static final float STREAM_DAMAGE = 3.4F, SHOVE_DAMAGE = 2.3F, EXPOSED_HURT = 1.25F, FRAY = 0.10F;
    static final int VOLLEY_EXTRA = 2, VOLLEY_GAP = 15;
    /** The converge in ticks: out to the walls, the lines' tell, the ring locked before landing, the flight; and its period. */
    static final int SPLINTERS = 12, OUT = 40, LINES = 30, LOCK = 10, FLY = 6, CONVERGE_EVERY = 300;
    static final int CONVERGE_TELL = RUN_TELL + OUT + LINES + FLY;
    /** The converge's ring radius, and where its splinters wait: this high on the walls, looked for this far out. */
    static final double RING = 1.25, WALL_HEIGHT = 3.0, WALL_REACH = 16.0;
    /** 30% in the ring, 10% on a line. */
    static final float RING_DAMAGE = 8.5F, LINE_DAMAGE = 2.8F;
    /** Phase three: the reform burst's shards, their speed (blocks a tick) and its ring; splinterlings a run leaves. */
    static final int BURST_SHARDS = 16, TRAIL = 2;
    static final float BURST_SPEED = 0.8F;
    static final double BURST_RING = 2.0, KNEE = 0.5;
    /** A run to the floor rather than to another strand, when she could take either. */
    private static final float FLOOR_CHANCE = 0.3F;

    /** A run: the path its stream runs, the strands it goes along, and where it ends (hanging on a strand at a point, or -1: the floor). */
    private record Run(GroundPath path, List<Integer> along, int strand, double at) {}

    private final SplinterMatriarchEntity her;
    private final MatriarchWeb web;
    private final MatriarchAttacks attacks;
    private final Set<UUID> hit = new HashSet<>();
    private final List<SplinterEntity> converging = new ArrayList<>();
    private @Nullable Run run;
    private double head;
    private @Nullable LivingEntity marked;
    private Vec3 ring = Vec3.ZERO;
    private int timer, exposedUntil = -1;
    private long convergeAt;

    MatriarchSwarm(SplinterMatriarchEntity her, MatriarchWeb web, MatriarchAttacks attacks) {
        this.her = her;
        this.web = web;
        this.attacks = attacks;
    }

    /** Whether she is in the window after a reform where every blow takes a quarter again. */
    boolean exposed() {
        return her.tickCount < exposedUntil;
    }

    /** Starts one attack when one fits where she is and the director lets it. True when one started. */
    boolean start(LivingEntity target, long now) {
        Mode mode = her.mode();
        if (mode == Mode.FLOOR ? !her.floorReady() : mode == Mode.RIDE ? her.crawling() : mode != Mode.WALL) return false;
        if (mode == Mode.FLOOR && her.distanceTo(target) < MatriarchAttacks.BITE_REACH + 1.5
                && admit(target, now, MatriarchAttacks.BITE_TELL)) {
            attacks.bite(target);
            return true;
        }
        if (mode == Mode.RIDE && attacks.strands().harp(now)) return true; // phase three: the web plays itself
        float roll = her.getRandom().nextFloat();
        if (roll < 0.25F && now >= convergeAt && admit(target, now, CONVERGE_TELL)) {
            converge(target);
            convergeAt = now + CONVERGE_EVERY;
            return true;
        }
        if (roll < 0.6F && admit(target, now, RUN_TELL)) {
            tell(plan(target));
            return true;
        }
        if (mode == Mode.RIDE && roll < 0.8F && attacks.strands().pluck(target, now)) return true;
        if (mode != Mode.WALL && her.distanceTo(target) > 4.0 && admit(target, now, MatriarchAttacks.VOLLEY_TELL)) {
            volley(target);
            return true;
        }
        return her.strikes().brood(now); // pounce, spit and web stay in phase one (Ian, 2026-12-03)
    }

    private boolean admit(LivingEntity target, long now, int tell) {
        return her.director().admit(target.getUUID(), now, tell);
    }

    /** A tick of her as a stream or a swarm ({@link Mode#STREAM}). */
    void tick(ServerLevel level) {
        if (run != null) {
            stream(level);
        } else if (marked != null) {
            gathering(level);
        } else {
            her.reform(-1, 0.0); // nothing drives her (loaded mid-run): she stands up where she is
        }
    }

    /** She bursts: off her web and walls, unseen and unhurt until she reforms. */
    private void scatter() {
        her.loose(Mode.STREAM);
        her.setInvisible(true);
    }

    /** Her pieces go with her. */
    void clear() {
        for (SplinterEntity s : converging) s.discard();
        converging.clear();
        run = null;
        marked = null;
    }

    // ---- the shatter-run ----

    /**
     * Where a run goes: to another strand standing (round the knot from hers, or up a wall to its low peg), or with
     * none to go to, or now and then, down to the floor a little short of her target.
     */
    private Run plan(LivingEntity target) {
        RandomSource random = her.getRandom();
        boolean riding = her.mode() == Mode.RIDE && her.strandHeld() >= 0;
        int cur = riding ? her.strandHeld() : -1;
        Vec3 from = riding ? her.grip() : her.position().add(0, 0.5, 0);
        int to = web.pick(random, cur);
        List<Vec3> path = new ArrayList<>(List.of(from));
        List<Integer> along = new ArrayList<>();
        if (to < 0 || to == cur || random.nextFloat() < FLOOR_CHANCE) {
            Vec3 off = her.position().subtract(target.position()).multiply(1, 0, 1);
            Vec3 dir = off.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : off.normalize();
            Vec3 end = target.position().add(dir.scale(FLOOR_RUN));
            end = new Vec3(end.x, MatriarchWeb.ground((ServerLevel) her.level(), end), end.z);
            if (riding) path.add(new Vec3(from.x, MatriarchWeb.ground((ServerLevel) her.level(), from) + 0.5, from.z));
            path.add(end.add(0, 0.5, 0));
            return new Run(new GroundPath(path, FX.get("glitter"), FX.get("glint")), along, -1, 0.0);
        }
        MatriarchWeb.Strand s = web.strand(to);
        double at = 2.0 + random.nextDouble() * Math.max(0.0, s.length() - 4.0);
        if (riding) {
            path.add(web.strand(cur).knot);
            along.add(cur);
            path.add(s.knot);
        } else {
            path.add(s.low);
            if (at > s.lowLength()) path.add(s.knot);
        }
        path.add(s.at(at));
        along.add(to);
        return new Run(new GroundPath(path, FX.get("glitter"), FX.get("glint")), along, to, at);
    }

    /** Her cracks crackle and the path lights; then she bursts and runs it. */
    private void tell(Run r) {
        Mode from = her.mode();
        Vec3 end = r.path().at(r.path().length());
        her.act(Act.BURST);
        her.level().playSound(null, her.getX(), her.getY(), her.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                SoundSource.HOSTILE, 3.0F, 1.6F);
        her.level().playSound(null, end.x, end.y, end.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 3.0F, 1.2F);
        her.windUp(RUN_TELL, r.path(), () -> {
            if (her.mode() != from || !(her.level() instanceof ServerLevel level)) return;
            scatter();
            run = r;
            head = 0.0;
            hit.clear();
            burst(level, her.position().add(0, her.getBbHeight() * 0.5, 0));
        });
    }

    /** The stream runs on down its path, cutting whoever stands on it; at its end she reforms. */
    private void stream(ServerLevel level) {
        Run r = run;
        double total = r.path().length();
        Vec3 prev = r.path().at(head);
        head = Math.min(total, head + STREAM);
        Vec3 next = r.path().at(head);
        her.setPos(next.x, next.y - 0.5, next.z);
        level.sendParticles(FX.get("shard"), next.x, next.y, next.z, 4, 0.15, 0.15, 0.15, 0.02);
        level.sendParticles(FX.get("glint"), next.x, next.y, next.z, 2, 0.2, 0.2, 0.2, 0.0);
        cut(level, prev, next, STREAM_REACH, STREAM_DAMAGE);
        ShardRidgeBlock.smash(level, prev, next); // the stream crashes through her own fallen strands
        if (head < total) return;
        run = null;
        for (int i : r.along()) fray(level, i);
        if (her.phase() >= 3) trail(level, r.path());
        if (r.strand() >= 0 && web.whole(r.strand())) {
            her.reform(r.strand(), r.at());
        } else {
            her.setPos(next.x, MatriarchWeb.ground(level, next), next.z);
            her.reform(-1, 0.0);
        }
        reformed(level, true);
    }

    /** Her run went along strand {@code i}: both its pegs crack by a tenth (a peg already near snapping snaps). */
    private void fray(ServerLevel level, int i) {
        MatriarchWeb.Strand s = web.strand(i);
        for (UUID id : new UUID[] {s.lowPeg, s.highPeg}) {
            if (id != null && level.getEntity(id) instanceof StrandPegEntity peg) peg.fray(FRAY);
        }
    }

    /** She is whole again: her reform clip, held still through it, exposed; and anyone on the spot is shoved off it. */
    private void reformed(ServerLevel level, boolean shove) {
        her.act(Act.REFORM);
        exposedUntil = her.tickCount + EXPOSED;
        if (her.phase() >= 3) { // the reform burst: a low ring of light at her feet, then the shards
            Vec3 feet = new Vec3(her.getX(), MatriarchWeb.ground(level, her.position()), her.getZ());
            her.windUp(REFORM, new GroundMark(feet, BURST_RING, FX.get("glint")), () -> reformBurst(level, feet));
        } else {
            her.windUp(REFORM, null, () -> { });
        }
        Vec3 body = her.position().add(0, her.getBbHeight() * 0.5, 0);
        level.playSound(null, body.x, body.y, body.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 3.0F, 1.2F);
        if (shove) strike(level, body, SHOVE_RING, SHOVE_DAMAGE, 0.8);
    }

    /** The reform burst: a ring of shards flying out flat from {@code feet} at knee height. */
    private void reformBurst(ServerLevel level, Vec3 feet) {
        if (!her.isAlive()) return;
        double turn = her.getRandom().nextDouble() * Math.PI * 2.0;
        for (int i = 0; i < BURST_SHARDS; i++) {
            double a = turn + i * Math.PI * 2.0 / BURST_SHARDS;
            MatriarchShard shard = new MatriarchShard(level, her).burst(BURST_SPEED);
            shard.setPos(feet.x + Math.cos(a) * 0.6, feet.y + KNEE, feet.z + Math.sin(a) * 0.6);
            shard.shoot(Math.cos(a), 0.0, Math.sin(a), BURST_SPEED, 0.0F);
            level.addFreshEntity(shard);
        }
        level.sendParticles(FX.get("glint"), feet.x, feet.y + KNEE, feet.z, 20, BURST_RING * 0.5, 0.1, BURST_RING * 0.5, 0.05);
        level.playSound(null, feet.x, feet.y, feet.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 3.0F, 0.8F);
    }

    /** The brood trail: splinterlings dropped along a run's path, a third and two thirds of the way, to her cap. */
    private void trail(ServerLevel level, GroundPath path) {
        int room = Math.max(0, MatriarchStrikes.BROOD_CAP - EggSac.broodNear(level, her.position()));
        Player near = level.getNearestPlayer(her, 32.0);
        for (int i = 0; i < Math.min(TRAIL, room); i++) {
            Vec3 at = path.at(path.length() * (i + 1) / (TRAIL + 1.0));
            SplinterlingEntity s = FrontierRegistries.SPLINTERLING.get().create(level);
            if (s == null) continue;
            float yaw = her.getRandom().nextFloat() * 360.0F;
            s.moveTo(at.x, MatriarchWeb.ground(level, at) + 0.1, at.z, yaw, 0.0F);
            s.finalizeSpawn(level, level.getCurrentDifficultyAt(s.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
            if (near != null && !near.isCreative() && !near.isSpectator()) s.setTarget(near);
            level.addFreshEntity(s);
            level.sendParticles(FX.get("shard"), at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.05);
        }
    }

    private void burst(ServerLevel level, Vec3 at) {
        level.sendParticles(FX.get("shard"), at.x, at.y, at.z, 24, 0.6, 0.6, 0.6, 0.2);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 3.0F, 1.2F);
    }

    // ---- shard volley II ----

    private void volley(LivingEntity target) {
        her.face(target.position());
        her.act(Act.VOLLEY);
        Mode from = her.mode();
        her.windUp(MatriarchAttacks.VOLLEY_TELL, null, () -> {
            if (her.mode() != from || !(her.level() instanceof ServerLevel level)) return;
            attacks.fire(level, target, VOLLEY_EXTRA);
            her.windUp(VOLLEY_GAP, null, () -> {
                if (her.mode() == from && target.isAlive()) attacks.fire(level, target, VOLLEY_EXTRA);
            });
        });
    }

    // ---- converge ----

    private void converge(LivingEntity target) {
        Mode from = her.mode();
        her.face(target.position());
        her.act(Act.BURST);
        her.windUp(RUN_TELL, null, () -> {
            if (her.mode() != from || !target.isAlive() || !(her.level() instanceof ServerLevel level)) return;
            scatter();
            marked = target;
            ring = target.position();
            timer = 0;
            hit.clear();
            Vec3 at = her.position().add(0, her.getBbHeight() * 0.5, 0);
            Vec3 centre = web.centre() != null ? web.centre() : her.position();
            double turn = her.getRandom().nextDouble() * Math.PI * 2.0;
            for (int i = 0; i < SPLINTERS; i++) {
                Vec3 post = wallPoint(level, centre, turn + i * Math.PI * 2.0 / SPLINTERS);
                SplinterEntity s = SplinterEntity.spawn(level, her, at, false);
                s.shield();
                s.route(List.of(new Leg(post, Math.max(0.3, at.distanceTo(post) / OUT))));
                s.wander(post);
                converging.add(s);
            }
            burst(level, at);
        });
    }

    /** A point round the walls: where a ray from over the centre meets one, else well out over the floor. */
    private static Vec3 wallPoint(ServerLevel level, Vec3 centre, double angle) {
        Vec3 dir = new Vec3(Math.cos(angle), 0, Math.sin(angle));
        Vec3 from = centre.add(0, WALL_HEIGHT, 0);
        BlockHitResult hit = level.clip(new ClipContext(from, from.add(dir.scale(WALL_REACH)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().subtract(dir.scale(0.4))
                : from.add(dir.scale(WALL_REACH * 0.75));
    }

    /** The converge after she has scattered: out to the walls, the ring and its lines, the flight, her reform in the ring. */
    private void gathering(ServerLevel level) {
        timer++;
        converging.removeIf(Entity::isRemoved);
        int t = timer - OUT;
        if (t < 0) return;
        if (t < LINES) {
            if (t < LINES - LOCK && marked != null && marked.isAlive()) ring = marked.position();
            if (t % 2 == 0) new GroundMark(ring, RING, FX.get("glint")).draw(level, (double) t / LINES);
            if (t % 3 == 0) {
                for (SplinterEntity s : converging) line(level, s.position().add(0, 0.3, 0), ring.add(0, 0.3, 0));
            }
            if (t % 6 == 0) chord(level, 0.6F + 0.6F * t / LINES);
            return;
        }
        if (t == LINES) {
            Vec3 to = ring.add(0, 0.5, 0);
            for (SplinterEntity s : converging) {
                s.cuts(LINE_DAMAGE);
                s.route(List.of(new Leg(to, Math.max(0.5, s.position().distanceTo(to) / FLY))));
            }
            level.playSound(null, ring.x, ring.y, ring.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 3.0F, 1.6F);
            return;
        }
        if (t < LINES + FLY) return;
        for (SplinterEntity s : converging) s.discard();
        converging.clear();
        marked = null;
        her.setPos(ring.x, ring.y, ring.z);
        her.reform(-1, 0.0);
        strike(level, ring, RING, RING_DAMAGE, 1.5);
        burst(level, ring.add(0, 0.5, 0));
        reformed(level, false);
    }

    private static void line(ServerLevel level, Vec3 a, Vec3 b) {
        double length = a.distanceTo(b);
        for (double d = 0; d < length; d += 0.8) {
            Vec3 p = a.lerp(b, d / length);
            level.sendParticles(FX.get("silk"), p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** Rising and off by a semitone: a chord that won't settle. */
    private void chord(ServerLevel level, float pitch) {
        Vec3 at = ring;
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 3.0F, pitch);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 3.0F, pitch * 1.06F);
    }

    // ---- hits ----

    /** Whoever's body the stretch {@code a} to {@code b} passes within {@code reach} of is hurt, once a run. */
    private void cut(ServerLevel level, Vec3 a, Vec3 b, double reach, float damage) {
        for (Player p : players(level, new AABB(a, b).inflate(reach + 1.0))) {
            if (hit.contains(p.getUUID())) continue;
            if (SplinterEntity.distance(p.getBoundingBox().getCenter(), a, b) > reach + p.getBbWidth() / 2) continue;
            hit.add(p.getUUID());
            p.hurt(BossDamage.blow(her, "splinter_matriarch_run"), damage);
        }
    }

    /** Everyone standing within {@code radius} of {@code at} is hurt and shoved out. */
    private void strike(ServerLevel level, Vec3 at, double radius, float damage, double shove) {
        for (Player p : players(level, new AABB(at, at).inflate(radius + 2.0))) {
            Vec3 off = p.position().subtract(at);
            double flat = Math.sqrt(off.x * off.x + off.z * off.z);
            if (flat > radius + p.getBbWidth() / 2 || Math.abs(p.getY() - at.y) > 2.5) continue;
            if (p.hurt(BossDamage.blow(her, "splinter_matriarch_reform"), damage)) {
                Vec3 out = flat < 1.0E-3 ? new Vec3(1, 0, 0) : new Vec3(off.x / flat, 0, off.z / flat);
                p.push(out.x * shove * 0.5, 0.3, out.z * shove * 0.5);
                p.hurtMarked = true;
            }
        }
    }

    private static List<Player> players(ServerLevel level, AABB box) {
        return level.getEntitiesOfClass(Player.class, box, p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }
}
