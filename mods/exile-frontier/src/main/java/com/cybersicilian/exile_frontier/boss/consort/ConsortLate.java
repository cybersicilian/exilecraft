package com.cybersicilian.exile_frontier.boss.consort;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.consort.ConsortRig.Act;
import com.cybersicilian.exile_frontier.boss.consort.GleamConsortEntity.Blow;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What the Veil brings (docs/bosses/12-gleam-consort.md § Attacks, phase two, and § The Veil; #3147, not compiled):
 * <ul>
 *   <li><b>Starfall</b> (minor): rings of radius {@link #STAR_RADIUS} on the floor under players, {@link #STAR_TELL}
 *   ticks, a streak of starlight coming down each; the star lands for 25% and a gleamlet hatches where it struck.
 *   Three rings (one against one player, five against eight).</li>
 *   <li><b>The Second Starfall</b> (the Veil): six stars land between ticks 60 and 140 of the scene, never within
 *   {@link #STAR_APART} of one another, while six streaks run into its core.</li>
 *   <li><b>Prism lance</b> (major): it rises {@link #LANCE_RISE}; a guide line runs from the core to the floor and
 *   stakes of crystal light mark the two ends of a 90° arc for {@link ConsortRig#LANCE_TELL} ticks; then a beam
 *   {@link #LANCE_WIDE} wide runs along the floor from {@link #LANCE_NEAR} to {@link #LANCE_FAR} out and sweeps the
 *   arc in {@link #LANCE_SWEEP} ticks, 20% a touch and no more than once each {@link #LANCE_AGAIN} ticks. A gleamlet
 *   the beam crosses splits it in two, ±{@link #LANCE_SPLIT}° from where it stands; its split lines are drawn through
 *   the charge.</li>
 * </ul>
 */
final class ConsortLate {
    static final float STAR = 0.71F, LANCE = 0.57F;
    static final int STAR_TELL = 40, STAR_GAP = 13, VEIL_STARS = 6, VEIL_FIRST = 60;
    static final double STAR_RADIUS = 2.0, STAR_APART = 4.0, STAR_HIGH = 18.0, STAR_REACH = 13.0;
    static final int LANCE_UP = 20, LANCE_SWEEP = 40, LANCE_DOWN = 10, LANCE_AGAIN = 20,
            LANCE_WHOLE = LANCE_UP + ConsortRig.LANCE_TELL + LANCE_SWEEP + LANCE_DOWN;
    static final double LANCE_RISE = 6.0, LANCE_NEAR = 3.0, LANCE_FAR = 20.0, LANCE_WIDE = 1.5, LANCE_ARC = 90.0,
            LANCE_SPLIT = 30.0, LANCE_SPLIT_LONG = 10.0;

    private record Star(Vec3 at, long lands) {
    }

    private final GleamConsortEntity consort;
    private final List<Star> stars = new ArrayList<>();
    private final Map<UUID, Long> lanced = new HashMap<>();

    ConsortLate(GleamConsortEntity consort) {
        this.consort = consort;
    }

    private long now() {
        return consort.level().getGameTime();
    }

    void clear() {
        stars.clear();
        lanced.clear();
    }

    int falling() {
        return stars.size();
    }

    // ---- the stars ----

    /** The starfall, a minor: rings under players, each a star in {@link #STAR_TELL} ticks. */
    boolean starfall(ServerLevel level) {
        if (!consort.director().admit(null, now(), STAR_TELL)) return false;
        List<Player> players = consort.players(GleamConsortEntity.PRESENT);
        if (players.isEmpty()) return false;
        int rings = players.size() <= 1 ? 1 : players.size() >= 8 ? 5 : 3;
        ConsortRig.sound(level, consort.position(), ConsortRig.S_CHIME_CHARGE, 2.0F, 1.3F);
        consort.windUp(20, null, () -> {}); // it looks up: nothing else begins while the sky answers
        for (int i = 0; i < rings; i++) {
            Player p = players.get(i % players.size());
            Vec3 at = i < players.size() ? p.position() : scatter(p.position(), 5.0);
            call(level, apart(at), STAR_TELL + i * 4);
        }
        return true;
    }

    /** The Veil's own, tick {@code t} of the scene: six stars land from tick 60 on, one each {@link #STAR_GAP}. */
    void veil(ServerLevel level, int t) {
        int first = VEIL_FIRST - STAR_TELL;
        if (t < first || (t - first) % STAR_GAP != 0 || (t - first) / STAR_GAP >= VEIL_STARS) return;
        List<Player> players = consort.players(GleamConsortEntity.PRESENT);
        int i = (t - first) / STAR_GAP;
        Vec3 near = players.isEmpty() ? consort.bed() : players.get(i % players.size()).position();
        call(level, apart(scatter(near, 3.0)), STAR_TELL);
        // A streak into the core for each star that falls.
        Vec3 core = consort.position().add(0.0, consort.getBbHeight() * 0.6, 0.0);
        double a = consort.getRandom().nextDouble() * Math.PI * 2.0;
        Vec3 from = core.add(Math.cos(a) * 10.0, 14.0, Math.sin(a) * 10.0);
        for (double d = 0.0; d <= 1.0; d += 0.05) {
            Vec3 p = from.lerp(core, d);
            level.sendParticles(ConsortRig.fx(ConsortRig.P_STAR), p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    private Vec3 scatter(Vec3 near, double by) {
        double a = consort.getRandom().nextDouble() * Math.PI * 2.0, r = consort.getRandom().nextDouble() * by;
        return near.add(Math.cos(a) * r, 0.0, Math.sin(a) * r);
    }

    /** Keeps a landing inside the rim and {@link #STAR_APART} from every other star still falling. */
    private Vec3 apart(Vec3 want) {
        Vec3 bed = consort.bed();
        for (int tries = 0; tries < 8; tries++) {
            Vec3 off = new Vec3(want.x - bed.x, 0.0, want.z - bed.z);
            if (off.length() > STAR_REACH) want = bed.add(off.normalize().scale(STAR_REACH));
            boolean clear = true;
            for (Star s : stars) {
                if (Math.hypot(s.at.x - want.x, s.at.z - want.z) < STAR_APART) clear = false;
            }
            if (clear) break;
            want = scatter(want, STAR_APART * 1.5);
        }
        return new Vec3(want.x, GroundTell.surface((ServerLevel) consort.level(), want.x, bed.y + 2.0, want.z), want.z);
    }

    private void call(ServerLevel level, Vec3 at, int in) {
        stars.add(new Star(at, now() + in));
    }

    /** Server, every tick: draws each star's ring and its streak coming down, and lands those whose time has come. */
    void tick(ServerLevel level) {
        if (stars.isEmpty()) return;
        long now = now();
        Iterator<Star> it = stars.iterator();
        List<Star> landing = new ArrayList<>();
        while (it.hasNext()) {
            Star s = it.next();
            long left = s.lands - now;
            if (left <= 0) {
                it.remove();
                landing.add(s);
                continue;
            }
            if (left > STAR_TELL) continue;
            float progress = 1.0F - left / (float) STAR_TELL;
            new GroundMark(s.at, STAR_RADIUS, progress > 0.6F ? ConsortRig.VIOLET : ConsortRig.WHITE).draw(level, progress);
            double high = STAR_HIGH * (1.0 - progress);
            level.sendParticles(ConsortRig.fx(ConsortRig.P_STAR), s.at.x, s.at.y + high, s.at.z, 2, 0.05, 0.4, 0.05, 0.0);
            if (left == STAR_TELL) ConsortRig.sound(level, s.at, "star_fall", 2.0F, 1.0F);
        }
        for (Star s : landing) land(level, s.at);
    }

    private void land(ServerLevel level, Vec3 at) {
        ConsortRig.sound(level, at, "star_land", 3.0F, 1.0F);
        BossImpact.shake(level, at, 12.0, 0.4F, 8);
        level.sendParticles(ConsortRig.fx(ConsortRig.P_GLINT), at.x, at.y + 0.3, at.z, 30, STAR_RADIUS * 0.5, 0.3, STAR_RADIUS * 0.5, 0.12);
        if (consort.isDeadOrDying()) return;
        for (Player p : consort.level().getEntitiesOfClass(Player.class,
                new net.minecraft.world.phys.AABB(at, at).inflate(STAR_RADIUS + 0.5, 3.0, STAR_RADIUS + 0.5),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative())) {
            if (Math.hypot(p.getX() - at.x, p.getZ() - at.z) > STAR_RADIUS) continue;
            if (consort.strike(p, Blow.STAR, STAR, 0.4)) consort.director().grace(p.getUUID(), now());
        }
        GleamletEntity.hatch(level, consort, at);
    }

    // ---- the prism lance ----

    boolean lance(ServerLevel level, LivingEntity target) {
        if (!consort.director().admit(target.getUUID(), now(), LANCE_WHOLE)) return false;
        Vec3 from = consort.position(), top = from.add(0.0, LANCE_RISE, 0.0);
        Vec3 flat = new Vec3(target.getX() - from.x, 0.0, target.getZ() - from.z);
        Vec3 mid = flat.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, consort.getYRot()) : flat.normalize();
        double way = consort.getRandom().nextBoolean() ? 1.0 : -1.0; // which end it starts from, staked either way
        consort.face(target.position());
        consort.act(Act.LANCE_CHARGE);
        ConsortRig.sound(level, from, "lance_hum", 3.0F, 1.0F);
        int[] t = {0};
        GroundTell beam = (lvl, progress) -> {
            int tick = t[0]++;
            int charge = tick - LANCE_UP, sweep = charge - ConsortRig.LANCE_TELL;
            if (charge < 0) return;
            if (sweep < 0) {
                if (tick % 2 == 0) stake(lvl, from, mid, way);
                if (charge == ConsortRig.LANCE_TELL - 10) ConsortRig.sound(lvl, from, ConsortRig.S_CHIME_LOCK, 2.0F, 1.0F);
                return;
            }
            if (sweep == 0) {
                consort.setState(GleamConsortEntity.State.LANCE);
                ConsortRig.sound(lvl, from, "lance_fire", 4.0F, 1.0F);
            }
            if (sweep < LANCE_SWEEP) {
                double turn = way * (-LANCE_ARC / 2.0 + LANCE_ARC * sweep / (LANCE_SWEEP - 1.0));
                sweep(lvl, from, mid.yRot((float) Math.toRadians(turn)));
            } else if (sweep == LANCE_SWEEP) {
                consort.setState(GleamConsortEntity.State.DRIFT);
            }
        };
        consort.windUp(LANCE_WHOLE, beam, () -> consort.setState(GleamConsortEntity.State.DRIFT));
        consort.fly(new Leap(from, top, LANCE_UP, 0.0), () ->
                consort.fly(new Leap(top, top, ConsortRig.LANCE_TELL + LANCE_SWEEP, 0.0), () ->
                        consort.fly(new Leap(top, from, LANCE_DOWN, 0.0), () -> {})));
        return true;
    }

    /** The charge's tell: the guide line where the sweep begins, a stake of light at each end of the arc. */
    private void stake(ServerLevel level, Vec3 from, Vec3 mid, double way) {
        Vec3 first = mid.yRot((float) Math.toRadians(-way * LANCE_ARC / 2.0));
        Vec3 last = mid.yRot((float) Math.toRadians(way * LANCE_ARC / 2.0));
        Vec3 core = consort.position().add(0.0, consort.getBbHeight() * 0.6, 0.0);
        Vec3 foot = from.add(first.scale(LANCE_NEAR));
        for (double d = 0.0; d <= 1.0; d += 0.1) {
            Vec3 p = core.lerp(foot, d);
            level.sendParticles(ConsortRig.WHITE, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        for (double d = LANCE_NEAR; d <= LANCE_FAR; d += 1.5) {
            Vec3 p = from.add(first.scale(d));
            level.sendParticles(ConsortRig.WHITE, p.x, GroundTell.surface(level, p.x, from.y, p.z) + 0.1, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        for (Vec3 end : List.of(first, last)) {
            Vec3 p = from.add(end.scale(ConsortArena.RADIUS - 2.0));
            double y = GroundTell.surface(level, p.x, from.y, p.z);
            for (double h = 0.0; h <= 3.0; h += 0.5) level.sendParticles(ConsortRig.VIOLET, p.x, y + h, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        double cos = Math.cos(Math.toRadians(LANCE_ARC / 2.0));
        for (GleamletEntity g : GleamletEntity.of(level, consort)) {
            Vec3 to = new Vec3(g.getX() - from.x, 0.0, g.getZ() - from.z);
            if (to.lengthSqr() < 1.0E-4 || to.normalize().dot(mid) < cos) continue;
            g.light(6);
            for (int side = -1; side <= 1; side += 2) draw(level, g.position(), to.normalize().yRot((float) Math.toRadians(LANCE_SPLIT * side)),
                    0.0, LANCE_SPLIT_LONG, false);
        }
    }

    /** One tick of the sweep: the beam along {@code dir}, and its halves off every gleamlet it crosses. */
    private void sweep(ServerLevel level, Vec3 from, Vec3 dir) {
        draw(level, from, dir, LANCE_NEAR, LANCE_FAR, true);
        hit(level, from, dir, LANCE_NEAR, LANCE_FAR);
        for (GleamletEntity g : GleamletEntity.of(level, consort)) {
            Vec3 to = new Vec3(g.getX() - from.x, 0.0, g.getZ() - from.z);
            double along = to.dot(dir), side = Math.abs(to.x * -dir.z + to.z * dir.x);
            if (along < LANCE_NEAR || along > LANCE_FAR || side > LANCE_WIDE / 2.0 + 0.5) continue;
            g.light(4);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 half = dir.yRot((float) Math.toRadians(LANCE_SPLIT * s));
                draw(level, g.position(), half, 0.0, LANCE_SPLIT_LONG, true);
                hit(level, g.position(), half, 0.5, LANCE_SPLIT_LONG);
            }
        }
    }

    private void draw(ServerLevel level, Vec3 from, Vec3 dir, double near, double far, boolean lit) {
        for (double d = near; d <= far; d += lit ? 0.75 : 1.5) {
            Vec3 p = from.add(dir.scale(d));
            double y = GroundTell.surface(level, p.x, from.y, p.z);
            if (lit) level.sendParticles(ConsortRig.fx(ConsortRig.P_STAR), p.x, y + 0.5, p.z, 2, 0.3, 0.3, 0.3, 0.0);
            else level.sendParticles(ParticleTypes.END_ROD, p.x, y + 0.2, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    private void hit(ServerLevel level, Vec3 from, Vec3 dir, double near, double far) {
        long now = now();
        for (Player p : consort.players(GleamConsortEntity.PRESENT)) {
            Vec3 to = new Vec3(p.getX() - from.x, 0.0, p.getZ() - from.z);
            double along = to.dot(dir), side = Math.abs(to.x * -dir.z + to.z * dir.x);
            if (along < near || along > far || side > LANCE_WIDE / 2.0 + p.getBbWidth() / 2.0) continue;
            if (p.getY() > GroundTell.surface(level, p.getX(), from.y, p.getZ()) + 2.5) continue; // it runs along the floor: wings clear it
            if (now - lanced.getOrDefault(p.getUUID(), Long.MIN_VALUE / 2) < LANCE_AGAIN) continue;
            if (consort.strike(p, Blow.LANCE, LANCE, 0.0)) lanced.put(p.getUUID(), now);
        }
    }
}
