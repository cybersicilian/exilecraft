package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Slag Regent's accordion fist (Ian, 2026-12-03: "The slag regent should be able to 'accordion pummel' its fist and
 * extend it to do a ranged bonk"). Lazy tongs in its forearm ({@code boss_drafts/slag_regent_arm.py}) shoot the maul
 * down a lane: two quick jabs half out, then a bonk all the way out, about 8 blocks, that throws whoever it meets.
 * It is the Regent's answer to anyone keeping just past the slam's reach.
 *
 * <p>Every blow is wound up and lands where the model draws it. It turns so the fist's line runs through the target, then
 * holds that facing; the lane is marked on the ground from the cue, its bar meeting the far end as the bonk lands. Each
 * blow hits whoever the fist's run (from the housing to where the clip carries the maul, {@link
 * com.cybersicilian.exile_frontier.boss.parts.BossParts#boneAt}) passes through, and stops at the first wall, so a step
 * out of the lane or anything solid in it is a way out. The fist is the maul's part hitbox, so it can be struck while it
 * is out, and once the maul is broken the Regent has no fist to throw.
 */
final class RegentPummel {
    /** The Regent's own particles (boss_particles/slag_regent.json). */
    private static final BossParticles.Set FX = BossParticles.of("slag_regent");
    static final String CLIP = "pummel";
    /** Ticks from the cue (the clip's frames at 20 a second): aimed, the jabs and the bonk land, the fist is home. */
    static final int AIMED = 18;
    static final int JAB_1 = 20;
    static final int JAB_2 = 28;
    static final int BONK = 40;
    static final int HOME = 55;
    /** The clip's length: the Regent's other moves wait this long. */
    static final int LENGTH = 64;
    /** Ticks between pummels. */
    private static final int PERIOD = 120;
    /** Nearer than this it slams instead. */
    static final double MIN_RANGE = 4.5;
    /** How far either side of the fist's line it hits (the maul is a block across). */
    private static final double HALF_WIDTH = 0.6;
    private static final float JAB_SHARE = 0.35F;
    private static final float BONK_SHARE = 0.85F;

    private final SlagRegentEntity regent;
    private int timer;
    private long startedAt = Long.MIN_VALUE / 2;

    RegentPummel(SlagRegentEntity regent) {
        this.regent = regent;
    }

    /** Whether a pummel is playing (the waves and globs hold off, so no other clip cuts it short). */
    boolean busy(long now) {
        return now - startedAt < LENGTH;
    }

    /** Server, each tick of the fight: once it is due, it pummels as soon as the target stands in the fist's reach. */
    void tick(ServerLevel level, LivingEntity target) {
        if (busy(level.getGameTime()) || ++timer < PERIOD) return;
        timer = PERIOD;
        if (inReach(target) && start(level, target)) timer = 0;
    }

    /** Makes the next pummel due now, for its GameTest: the Regent's own tick throws it once the target is in reach. */
    void due() {
        timer = PERIOD;
    }

    /** How far from the Regent the bonk carries the fist, seen from above; 0 before its hitboxes are built. */
    double reach() {
        Vec3 out = regent.parts().boneAt(CLIP, BONK, "maul");
        return out == null ? 0.0 : Math.hypot(out.x - regent.getX(), out.z - regent.getZ());
    }

    private boolean inReach(LivingEntity target) {
        double d = Math.hypot(target.getX() - regent.getX(), target.getZ() - regent.getZ());
        return d >= MIN_RANGE && d <= reach() - 0.5 && Math.abs(target.getY() - regent.getY()) < 3.0
                && regent.hasLineOfSight(target);
    }

    /**
     * Turns the fist's line onto {@code target} and winds up the pummel, unless the Regent is busy, guttering or has no
     * maul, or the attack director has no room for the tell. Package-private for its GameTest.
     */
    boolean start(ServerLevel level, LivingEntity target) {
        if (regent.windingUp() || regent.revealing() || regent.stands() || regent.parts().broken("maul")) return false;
        Vec3 home = regent.position();
        Vec3 aimed = regent.parts().boneAt(CLIP, AIMED, "maul");
        Vec3 out = regent.parts().boneAt(CLIP, BONK, "maul");
        if (aimed == null || out == null) return false;
        if (!regent.director.admit(target.getUUID(), level.getGameTime(), BONK)) return false;
        // The fist runs down a line off to the Regent's right; turn so that line passes through the target.
        double toTarget = Math.hypot(target.getX() - home.x, target.getZ() - home.z);
        Vec3 meets = atDistance(aimed.subtract(home), out.subtract(home), toTarget);
        float turn = Mth.wrapDegrees((float) (bearing(target.position().subtract(home)) - bearing(meets)));
        float yaw = regent.yBodyRot + turn;
        regent.setYRot(yaw);
        regent.setYBodyRot(yaw);
        regent.setYHeadRot(yaw);
        Vec3 from = home.add(turned(aimed.subtract(home), turn));
        Vec3 to = stop(level, from, home.add(turned(out.subtract(home), turn)));
        startedAt = level.getGameTime();
        regent.cue(SlagRegentEntity.PUMMEL_CUE);
        regent.windup(JAB_1, () -> strike(level, JAB_1, JAB_SHARE, 0.5, 0.15));
        regent.windup(JAB_2, () -> strike(level, JAB_2, JAB_SHARE, 0.5, 0.15));
        regent.windup(BONK, new GroundLane(new Vec3(from.x, home.y, from.z), new Vec3(to.x, home.y, to.z), HALF_WIDTH + 0.3,
                FX.get("slagfire")), () -> strike(level, BONK, BONK_SHARE, 1.6, 0.5));
        regent.windup(HOME, () -> {}); // it stays planted until the fist is back in its housing
        return true;
    }

    /**
     * A blow down the lane: the fist runs from its housing to where the clip has it at {@code tick}, stopping at the
     * first wall, and everyone it passes through is hit and shoved down the lane.
     */
    private void strike(ServerLevel level, int tick, float share, double push, double lift) {
        if (regent.stands() || regent.parts().broken("maul")) return; // guttering, or its fist was knocked off
        Vec3 from = regent.parts().boneAt(CLIP, AIMED, "maul");
        Vec3 out = regent.parts().boneAt(CLIP, tick, "maul");
        if (from == null || out == null) return;
        BlockHitResult wall = level.clip(new ClipContext(from, out, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, regent));
        Vec3 to = wall.getType() == HitResult.Type.MISS ? out : wall.getLocation();
        Vec3 shove = new Vec3(to.x - from.x, 0.0, to.z - from.z).normalize().scale(push);
        float damage = (float) regent.getAttributeValue(Attributes.ATTACK_DAMAGE) * share;
        boolean bonk = tick == BONK;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(HALF_WIDTH + 1.0),
                e -> e != regent && e.isAlive() && !(e instanceof BossPartEntity)
                        && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
            AABB body = e.getBoundingBox().inflate(HALF_WIDTH);
            if (!body.contains(from) && body.clip(from, to).isEmpty()) continue;
            if (e.hurt(BossDamage.blow(regent, "slag_regent_pummel"), damage)) {
                e.push(shove.x, lift, shove.z);
                e.hurtMarked = true;
                BossImpact.hitStop(regent, e, bonk ? 4 : 2); // the jabs catch, the bonk lands heavy
            }
        }
        BossImpact.shake(level, to, bonk ? 14.0 : 8.0, bonk ? 0.3F : 0.1F, bonk ? 10 : 5);
        level.sendParticles(FX.get("clinker"),
                to.x, to.y, to.z, bonk ? 24 : 10, 0.4, 0.4, 0.4, 0.15);
        level.sendParticles(FX.get(bonk ? "blast" : "spark"), to.x, to.y, to.z, bonk ? 1 : 8, 0.3, 0.3, 0.3, 0.1);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, bonk ? 2.0F : 1.2F,
                bonk ? 1.3F : 1.7F);
        // The fist stops at the first wall, and the bonk breaks it if it is soft enough: a wall saves you once.
        if (bonk && wall.getType() == HitResult.Type.BLOCK) regent.wrecker().breach(level, wall.getBlockPos());
    }

    /** Where the fist stops between {@code from} and {@code to}: short of the first block in its way. */
    private Vec3 stop(ServerLevel level, Vec3 from, Vec3 to) {
        HitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, regent));
        return wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
    }

    /** Compass bearing of {@code v} seen from above, in the sense Minecraft's yaw turns (degrees). */
    private static double bearing(Vec3 v) {
        return Math.toDegrees(Math.atan2(v.z, v.x));
    }

    /** {@code v} turned {@code degrees} about the upright, as adding that to an entity's yaw turns it. */
    private static Vec3 turned(Vec3 v, float degrees) {
        double r = Math.toRadians(degrees);
        double c = Math.cos(r);
        double s = Math.sin(r);
        return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
    }

    /**
     * Seen from above, the point on the line from {@code a} through {@code b} (both from the Regent) that lies
     * {@code distance} from the Regent, beyond {@code a}; {@code b} itself when the line never comes that far.
     */
    private static Vec3 atDistance(Vec3 a, Vec3 b, double distance) {
        double dx = b.x - a.x;
        double dz = b.z - a.z;
        double qa = dx * dx + dz * dz;
        double qb = 2.0 * (a.x * dx + a.z * dz);
        double qc = a.x * a.x + a.z * a.z - distance * distance;
        double disc = qb * qb - 4.0 * qa * qc;
        if (qa < 1.0E-6 || disc < 0.0) return b;
        double t = (-qb + Math.sqrt(disc)) / (2.0 * qa);
        return t < 0.0 ? b : new Vec3(a.x + dx * t, 0.0, a.z + dz * t);
    }
}
