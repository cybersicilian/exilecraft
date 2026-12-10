package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Gale Orrery's two close blows, its answer to whoever stands near it or under it (Ian, 2026-12-03: fights that
 * don't feel flat):
 * <ul>
 *   <li><b>The sweep</b>, quick: it turns on its partner, coils back with its gale ring spread, and pitches forward
 *   and round so the ring scythes low through the arc in front of it ({@link GroundArc}, its edges and closing bars
 *   marked from the cue). Whoever is in the band is struck and thrown round the way the ring swung.</li>
 *   <li><b>The downdraft</b>, heavy: it hunkers with the bob wound up into its cage and the ring spread wide, a ring
 *   marked on the ground round under it ({@link GroundMark}), then slams down two blocks: everyone in the ring is struck
 *   and blown out of it. It stays down after, settled low (its lull, {@link OrreryCourse#settle}).</li>
 * </ul>
 * Each holds its ground and facing through its clip, lands on the clip's frame ({@code sweep}, {@code downdraft}) and
 * goes through the attack director. Server side.
 */
final class OrreryBlows {
    /** The Orrery's own particles (boss_particles/gale_orrery.json). */
    private static final BossParticles.Set FX = BossParticles.of("gale_orrery");
    /** The sweep: ticks from the cue to the ring's pass (0.8 s) and to the clip's end. */
    static final int SWEEP_LANDS = 16;
    static final int SWEEP_LENGTH = 30;
    /** The sweep's band in front of it: from just under it out past the ring's reach, either side of its facing. */
    static final double SWEEP_INNER = 1.0;
    static final double SWEEP_OUTER = 6.5;
    private static final double SWEEP_HALF = 75.0;
    private static final float SWEEP_SHARE = 0.7F;
    /** The downdraft: ticks from the cue to the slam (1.3 s), the clip's end, and the lull after it. */
    static final int DOWN_LANDS = 26;
    static final int DOWN_LENGTH = 48;
    /** The lull runs from the slam through the settle clip's sag (cued 6 ticks before the downdraft's end). */
    private static final int DOWN_SETTLE = DOWN_LENGTH - 6 - DOWN_LANDS + 54;
    /** How far from under it the slam reaches, seen from above. */
    static final double DOWN_RADIUS = 4.5;
    private static final float DOWN_SHARE = 0.9F;
    /** Ticks its body takes to drop at the slam. */
    private static final int DROP = 3;

    private final GaleOrreryEntity orrery;
    private long startedAt = Long.MIN_VALUE / 2;
    private int length;
    /** The downdraft under way: where it slams, or -1 with none. */
    private long downAt = -1;
    private double fromY;

    OrreryBlows(GaleOrreryEntity orrery) {
        this.orrery = orrery;
    }

    /** Whether a sweep or a downdraft is playing: it holds its ground until the clip is done. */
    boolean busy(long now) {
        return now - startedAt < length;
    }

    void stop() {
        length = 0;
        downAt = -1;
    }

    /** Turns on {@code target} and sweeps the arc in front of it, unless the director has no room. */
    boolean sweep(ServerLevel level, LivingEntity target) {
        long now = level.getGameTime();
        if (orrery.revealing() || !orrery.director().admit(target.getUUID(), now, SWEEP_LANDS)) return false;
        float yaw = orrery.turnTo(target.position());
        Vec3 ground = orrery.course().ground();
        GroundArc arc = new GroundArc(ground, yaw, SWEEP_INNER, SWEEP_OUTER, SWEEP_HALF, FX.get("tell"));
        startedAt = now;
        length = SWEEP_LENGTH;
        orrery.cue(GaleOrreryEntity.SWEEP_CUE);
        orrery.windup(SWEEP_LANDS, arc, () -> sweepLands(level, arc, yaw));
        return true;
    }

    /** The ring's pass: everyone in the band is struck and thrown round the way it swung, and out. */
    private void sweepLands(ServerLevel level, GroundArc arc, float yaw) {
        Vec3 c = arc.centre();
        float damage = (float) orrery.getAttributeValue(Attributes.ATTACK_DAMAGE) * SWEEP_SHARE;
        boolean hit = false;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
                new AABB(c, c).inflate(SWEEP_OUTER, 4.0, SWEEP_OUTER).move(0.0, 1.5, 0.0), orrery::canStrike)) {
            if (!arc.contains(e.position()) || Math.abs(e.getY() - c.y) > 3.5) continue;
            if (!e.hurt(BossDamage.blow(orrery, "gale_orrery_sweep"), damage)) continue;
            Vec3 out = new Vec3(e.getX() - c.x, 0.0, e.getZ() - c.z);
            out = out.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, yaw) : out.normalize();
            Vec3 round = new Vec3(-out.z, 0.0, out.x); // the ring swings from its coiled side, round to the other
            Vec3 push = round.scale(0.9).add(out.scale(0.6));
            e.push(push.x, 0.35, push.z);
            e.hurtMarked = true;
            orrery.drewBlood(e);
            BossImpact.hitStop(orrery, e, 3);
            hit = true;
        }
        Vec3 ahead = Vec3.directionFromRotation(0.0F, yaw);
        for (int i = -4; i <= 4; i++) { // the wind of its pass, streaming round the arc
            Vec3 at = c.add(ahead.yRot(i * 0.3F).scale(3.5)).add(0.0, 1.0, 0.0);
            Vec3 by = ahead.yRot(i * 0.3F + Mth.HALF_PI);
            level.sendParticles(FX.get("gale"), at.x, at.y, at.z, 0, by.x, 0.05, by.z, 0.7);
        }
        BossImpact.shake(level, c, 14.0, hit ? 0.35F : 0.25F, 8);
    }

    /** Hunkers over {@code target} (who stands under it) and slams down, unless the director has no room. */
    boolean downdraft(ServerLevel level, LivingEntity target) {
        long now = level.getGameTime();
        if (orrery.revealing() || !orrery.director().admit(target.getUUID(), now, DOWN_LANDS)) return false;
        orrery.turnTo(target.position());
        Vec3 ground = orrery.course().ground();
        startedAt = now;
        length = DOWN_LENGTH;
        downAt = now + DOWN_LANDS;
        orrery.cue(GaleOrreryEntity.DOWNDRAFT_CUE);
        level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.PHANTOM_FLAP, SoundSource.HOSTILE, 2.5F, 0.5F);
        orrery.windup(DOWN_LANDS, new GroundMark(ground, DOWN_RADIUS, FX.get("tell")), () -> slam(level, ground));
        // The rings go slack as the clip's low hold ends: the lull's own clip.
        orrery.windup(DOWN_LENGTH - 6, () -> orrery.cue(GaleOrreryEntity.SETTLE_CUE));
        return true;
    }

    /** Server, each tick of the fight: carries its body down for the slam. True while it does. */
    boolean tick(ServerLevel level) {
        if (downAt < 0) return false;
        long t = level.getGameTime() - (downAt - DROP);
        if (t < 0) return false;
        if (t == 0) fromY = orrery.getY(); // from wherever its hunker left it
        double low = orrery.course().groundY() + OrreryCourse.LOW;
        double u = Math.min(1.0, (t + 1) / (double) DROP);
        orrery.carryTo(new Vec3(orrery.getX(), Mth.lerp(u * u, fromY, low), orrery.getZ()));
        if (t >= DROP) downAt = -1;
        return true;
    }

    /** The slam: everyone in the ring is struck and blown out of it, and it settles low. */
    private void slam(ServerLevel level, Vec3 ground) {
        orrery.course().settle(DOWN_SETTLE);
        float damage = (float) orrery.getAttributeValue(Attributes.ATTACK_DAMAGE) * DOWN_SHARE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
                new AABB(ground, ground).inflate(DOWN_RADIUS, 0.0, DOWN_RADIUS).expandTowards(0.0, 4.0, 0.0)
                        .move(0.0, -1.0, 0.0), orrery::canStrike)) {
            if (Mth.square(e.getX() - ground.x) + Mth.square(e.getZ() - ground.z) > DOWN_RADIUS * DOWN_RADIUS) continue;
            if (!e.hurt(BossDamage.blow(orrery, "gale_orrery_slam"), damage)) continue;
            Vec3 out = new Vec3(e.getX() - ground.x, 0.0, e.getZ() - ground.z);
            out = out.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, orrery.getYRot()) : out.normalize();
            e.push(out.x * 1.3, 0.45, out.z * 1.3);
            e.hurtMarked = true;
            orrery.drewBlood(e);
            BossImpact.hitStop(orrery, e, 4);
        }
        int points = 24;
        for (int i = 0; i < points; i++) { // the downdraft blowing out over the ground
            double a = i * Mth.TWO_PI / points;
            double x = Math.cos(a);
            double z = Math.sin(a);
            level.sendParticles(FX.get("gale"), ground.x + x * 1.5, ground.y + 0.3, ground.z + z * 1.5, 0, x, 0.02, z, 0.8);
            level.sendParticles(FX.get("stormcloud"), ground.x + x * DOWN_RADIUS, ground.y + 0.2, ground.z + z * DOWN_RADIUS,
                    1, 0.1, 0.05, 0.1, 0.02);
        }
        level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.HOSTILE,
                3.0F, 0.5F);
        level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.5F, 0.5F);
        BossImpact.shake(level, ground, 20.0, 0.6F, 14);
        BossImpact.hitStop(orrery, null, 3);
    }
}
