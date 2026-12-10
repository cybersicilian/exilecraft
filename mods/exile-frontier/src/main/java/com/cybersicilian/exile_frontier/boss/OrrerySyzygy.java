package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Syzygy, the Gale Orrery's great strike, from its second phase on (Ian, 2026-12-03: fights that don't feel flat).
 * It rises out of reach with its ring opening wider and wider and the storm drawn into its glass, and its loose
 * planets leave their orbit and line up in front of it on one bearing: the alignment is the tell, with a broad lane
 * marked on the ground down that bearing ({@link GroundLane}) through where its partner stood. At {@link #LANDS} (2.5 s,
 * the {@code syzygy} clip's discharge) the storm runs down the line: bolts fall all along the lane and everyone in it
 * is struck hard and thrown out of it. Then it comes back down and sags low and askew, its planets drifting back to
 * orbit ({@link OrreryCourse#settle}): the lull, when the planets don't shield it and every blow lands harder. With no
 * planet left the lane and its rise are the tell. Server side.
 */
final class OrrerySyzygy {
    /** The Orrery's own particles (boss_particles/gale_orrery.json). */
    private static final BossParticles.Set FX = BossParticles.of("gale_orrery");
    /** Ticks from the cue: the discharge (2.5 s), the clip's end (3.4 s) as it sags into the lull, and the lull. */
    static final int LANDS = 50;
    static final int LENGTH = 68;
    /** The lull: from the discharge through the settle clip's sag, till it gathers itself (its last half second). */
    private static final int LULL = LENGTH - LANDS + 60;
    /** How high it rises out of reach over its glide, and the lane's length, half width and bolts' spacing. */
    private static final double RISE = 4.5;
    static final double LONG = 22.0;
    static final double HALF = 2.0;
    private static final double SPACING = 4.5;
    private static final float SHARE = 1.4F;
    /** Ticks between great strikes, by phase (two on), and the first after the release. */
    private static final int EVERY = 420;
    private static final int EVERY_LATER = 320;
    private static final int FIRST = 240;

    private final GaleOrreryEntity orrery;
    private int t = -1;
    private int timer = EVERY - FIRST;
    private Vec3 from = Vec3.ZERO;
    private Vec3 dir = Vec3.ZERO;

    OrrerySyzygy(GaleOrreryEntity orrery) {
        this.orrery = orrery;
    }

    boolean busy() {
        return t >= 0;
    }

    /** True from its rise to the discharge: it hangs out of reach, its gusts hold off. */
    boolean charging() {
        return t >= 0 && t < LANDS;
    }

    void stop() {
        if (t >= 0) orrery.planets().release();
        t = -1;
        orrery.course().land();
    }

    /** Server, each tick it is free: whether the great strike is due (phase two on). */
    boolean due() {
        return orrery.phase() >= 2 && ++timer >= (orrery.phase() >= 3 ? EVERY_LATER : EVERY);
    }

    /** Rises and lines its planets up on {@code target}, marking the lane, unless the director has no room. */
    boolean start(ServerLevel level, LivingEntity target) {
        if (orrery.revealing()) return false;
        if (!orrery.director().admit(target.getUUID(), level.getGameTime(), LANDS)) return false;
        Vec3 ground = orrery.course().ground();
        Vec3 run = new Vec3(target.getX() - ground.x, 0.0, target.getZ() - ground.z);
        dir = run.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, orrery.getYRot()) : run.normalize();
        from = ground;
        timer = 0;
        t = 0;
        orrery.turnTo(target.position());
        orrery.course().rise(RISE);
        orrery.cue(GaleOrreryEntity.SYZYGY_CUE);
        level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 4.0F, 0.5F);
        Vec3 to = from.add(dir.scale(LONG));
        orrery.windup(LANDS, new GroundLane(from, to, HALF, FX.get("tell")), () -> discharge(level, to));
        return true;
    }

    /** Server, each tick of the fight: keeps the planets in line through the charge and lands the lull. */
    void tick(ServerLevel level) {
        if (t < 0) return;
        t++;
        if (t < LANDS) {
            Vec3 body = orrery.position().add(0.0, 1.0, 0.0);
            orrery.planets().align(body, dir);
            if (t % 10 == 0) { // the hum climbs as it gathers
                orrery.playSound(SoundEvents.BEACON_AMBIENT, 3.0F, 0.8F + t / (float) LANDS);
                level.sendParticles(FX.get("static"), body.x, body.y + 1.0, body.z, 6, 0.6, 0.6, 0.6, 0.2);
            }
        } else if (t == LENGTH) {
            orrery.cue(GaleOrreryEntity.SETTLE_CUE);
        } else if (t > LENGTH) {
            t = -1;
        }
    }

    /** The storm runs down the line: bolts all along the lane, everyone in it struck and thrown out. */
    private void discharge(ServerLevel level, Vec3 to) {
        orrery.planets().release();
        orrery.course().land();
        orrery.course().settle(LULL);
        for (double d = 2.0; d <= LONG + 1.0E-6; d += SPACING) OrreryStorm.flash(level, from.add(dir.scale(d)));
        float damage = (float) orrery.getAttributeValue(Attributes.ATTACK_DAMAGE) * SHARE;
        AABB box = new AABB(from, to).inflate(HALF, 0.0, HALF).expandTowards(0.0, 4.0, 0.0).move(0.0, -1.0, 0.0);
        Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, orrery::canStrike)) {
            Vec3 off = new Vec3(e.getX() - from.x, 0.0, e.getZ() - from.z);
            double along = off.dot(dir);
            // Only inside the lane it drew, from its ground to the far end, between its edges (#2165: the hit once
            // reached HALF past both ends of the marked lane).
            if (along < 0.0 || along > LONG || Math.abs(off.dot(side)) > HALF) continue;
            if (!e.hurt(BossDamage.blow(orrery, "gale_orrery_syzygy"), damage)) continue;
            double s = Math.signum(off.dot(side));
            Vec3 push = side.scale(s == 0.0 ? 1.0 : s).scale(1.2);
            e.push(push.x, 0.5, push.z);
            e.hurtMarked = true;
            orrery.drewBlood(e);
            BossImpact.hitStop(orrery, e, 5);
            level.sendParticles(FX.get("static"), e.getX(), e.getY() + 1.0, e.getZ(), 16, 0.3, 0.5, 0.3, 0.3);
        }
        BossSound.play(level, from, "entity.gale_orrery.syzygy_discharge", 4.0F, 0.7F);
        Vec3 mid = from.add(dir.scale(LONG / 2.0));
        BossImpact.shake(level, mid, 28.0, 0.7F, 18);
        BossImpact.hitStop(orrery, null, 4);
        level.sendParticles(FX.get("stormcloud"), mid.x, mid.y + 0.3, mid.z, 30, LONG * 0.25 * Math.abs(dir.x) + 0.5,
                0.1, LONG * 0.25 * Math.abs(dir.z) + 0.5, 0.05);
        orrery.playSound(SoundEvents.ANVIL_LAND, 1.5F, 0.45F); // it falls out of the charge, spent
    }
}
