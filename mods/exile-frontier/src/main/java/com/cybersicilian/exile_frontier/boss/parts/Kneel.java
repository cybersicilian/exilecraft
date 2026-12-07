package com.cybersicilian.exile_frontier.boss.parts;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * A biped on its knees (Ian, 2026-12-04, #2093: "legs break and the boss kneels and drags itself"). A biped that
 * {@link Limbs.Builder#kneels kneels} and has lost a shin is drawn and posed on its knees whatever it does:
 * <ul>
 *   <li>its {@code kneel} loop, or {@code drag} while it moves, plays on a controller after its moves
 *   ({@link #controller}), keying only its legs and its root's height, so every move it still makes comes from the
 *   ground; its hitboxes take the same loop on the server ({@link BossParts});</li>
 *   <li>its lost legs slow it ({@link Limbs}), and the moves only a standing body makes are gone;</li>
 *   <li>its blow is the {@code kneel_strike}: arms up, then down into the floor before its knees, {@link #TELL} ticks
 *   after its cue, through a ring marked there ({@link Strike}). Each boss swings it where it swung its standing
 *   blow.</li>
 * </ul>
 * The clips are {@code tools/textures/kneel.py}'s, the same three for every biped.
 */
public final class Kneel {
    private Kneel() {
    }

    public static final String KNEEL = "kneel", DRAG = "drag", STRIKE = "kneel_strike";
    /** Ticks from the kneel strike's cue to its blow: its clip's impact frame (kneel.py {@code LANDS}, 1.0 s). */
    public static final int TELL = 20;
    /** Ticks the controller takes to bring the body down onto its knees, or back up should its legs regrow. */
    private static final int COLLAPSE = 10;
    private static final Map<String, RawAnimation[]> LOOPS = new ConcurrentHashMap<>();

    /**
     * A boss's blow from its knees: it lands {@code reach} blocks before it, everyone within {@code radius} of that
     * spot is hit for {@code weight} of its attack damage and thrown back.
     */
    public record Strike(double reach, double radius, float weight) {
        /** Where it lands, before the boss's body. */
        public Vec3 at(Mob boss) {
            return boss.position().add(Vec3.directionFromRotation(0.0F, boss.yBodyRot).scale(reach));
        }

        /** Whether {@code target} stands where the strike would reach it. */
        public boolean reaches(Mob boss, Entity target) {
            double far = reach + radius;
            return Mth.square(target.getX() - boss.getX()) + Mth.square(target.getZ() - boss.getZ()) <= far * far;
        }
    }

    /** Whether {@code mob} is on its knees. */
    public static boolean kneeling(Parted mob) {
        return mob.limbs().kneeling(mob.parts());
    }

    /** Server: turns {@code boss} to face {@code target}, body and head, before it winds up a strike there. */
    public static void face(Mob boss, Entity target) {
        float yaw = (float) (Mth.atan2(target.getZ() - boss.getZ(), target.getX() - boss.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
    }

    /**
     * Server: the strike lands at {@code at}: everyone in its ring is hit and thrown back from the boss, the ground
     * shakes, and {@code dust} (the boss's own) bursts from the floor.
     */
    public static void lands(Mob boss, Strike strike, Vec3 at, ParticleOptions dust) {
        if (!(boss.level() instanceof ServerLevel level) || !boss.isAlive()) return;
        double r = strike.radius();
        float damage = (float) boss.getAttributeValue(Attributes.ATTACK_DAMAGE) * strike.weight();
        AABB box = new AABB(at, at).inflate(r, 2.0, r);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != boss && e.isAlive()
                && !(e instanceof BossPartEntity) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))
                && Mth.square(e.getX() - at.x) + Mth.square(e.getZ() - at.z) <= r * r)) {
            if (e.hurt(boss.damageSources().mobAttack(boss), damage)) {
                Vec3 push = new Vec3(e.getX() - boss.getX(), 0.0, e.getZ() - boss.getZ()).normalize().scale(0.7);
                e.push(push.x, 0.3, push.z);
                e.hurtMarked = true;
            }
        }
        BossImpact.shake(level, at, 14.0, 0.3F, 10);
        level.sendParticles(dust, at.x, at.y + 0.2, at.z, 30, r * 0.4, 0.1, r * 0.4, 0.1);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, boss.getSoundSource(), 1.6F, 0.6F);
    }

    /**
     * Client: the controller that holds {@code mob} on its knees, added after its moves' so its legs win: the drag
     * while it moves, else the kneel, on the world clock as its hitboxes take them; nothing while it stands.
     */
    public static <T extends Entity & GeoAnimatable & Parted> AnimationController<T> controller(T mob, String model) {
        RawAnimation[] loops = LOOPS.computeIfAbsent(model, m -> new RawAnimation[]{
                RawAnimation.begin().thenLoop("animation." + m + "." + KNEEL),
                RawAnimation.begin().thenLoop("animation." + m + "." + DRAG)});
        return new WorldClockController<>(mob, "kneel", COLLAPSE, state -> kneeling(mob)
                ? state.setAndContinue(state.isMoving() ? loops[1] : loops[0]) : PlayState.STOP);
    }
}
