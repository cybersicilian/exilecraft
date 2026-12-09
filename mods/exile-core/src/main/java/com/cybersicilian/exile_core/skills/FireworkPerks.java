package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Pyrotechnics' perks on your rockets (#2421):
 * <ul>
 *   <li><b>Scatter</b>: a rocket of yours that bursts among hostiles (within 6 blocks) scatters them; each runs from
 *       the burst. Bosses stand.</li>
 *   <li><b>Homing Rocket</b>: a rocket you loose from a crossbow curves after the creature you were looking at (within
 *       48 blocks, in line of sight).</li>
 * </ul>
 */
public final class FireworkPerks {
    public static final String SCATTER = "pyrotechnics.scatter", HOMING = "pyrotechnics.homing_rocket";
    static final double SCATTER_REACH = 6, SIGHT = 48, AIM_DOT = 0.97, TURN = 0.15;

    /** Homing Rocket: each steered rocket and what it chases. */
    private static final Map<FireworkRocketEntity, LivingEntity> CHASING = new WeakHashMap<>();

    private FireworkPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(FireworkPerks::onJoin);
        NeoForge.EVENT_BUS.addListener(FireworkPerks::onLeave);
        NeoForge.EVENT_BUS.addListener(FireworkPerks::onServerTick);
    }

    private static ServerPlayer launcher(FireworkRocketEntity rocket) {
        return rocket.getOwner() instanceof ServerPlayer p && NicheActs.real(p) ? p : null;
    }

    /** Homing Rocket: pick the mark as the rocket leaves the crossbow. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof FireworkRocketEntity rocket)
                || !rocket.isShotAtAngle()) return;
        ServerPlayer p = launcher(rocket);
        if (p == null || !ExileSkills.has(p, HOMING)) return;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        LivingEntity best = null;
        double bestDot = AIM_DOT;
        for (LivingEntity o : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SIGHT), o -> o != p && o.isAlive())) {
            Vec3 to = o.getEyePosition().subtract(eye);
            if (to.lengthSqr() > SIGHT * SIGHT) continue;
            double dot = to.normalize().dot(look);
            if (dot > bestDot && p.hasLineOfSight(o)) {
                bestDot = dot;
                best = o;
            }
        }
        if (best != null) CHASING.put(rocket, best);
    }

    private static void onServerTick(ServerTickEvent.Post e) {
        if (CHASING.isEmpty()) return;
        for (Iterator<Map.Entry<FireworkRocketEntity, LivingEntity>> it = CHASING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<FireworkRocketEntity, LivingEntity> chase = it.next();
            FireworkRocketEntity rocket = chase.getKey();
            LivingEntity mark = chase.getValue();
            if (rocket.isRemoved() || !mark.isAlive() || mark.level() != rocket.level()) {
                it.remove();
                continue;
            }
            Vec3 v = rocket.getDeltaMovement();
            double speed = v.length();
            if (speed < 1e-3) continue;
            Vec3 want = mark.getEyePosition().subtract(rocket.position()).normalize().scale(speed);
            rocket.setDeltaMovement(v.lerp(want, TURN));
            rocket.hasImpulse = true;
        }
    }

    /** Scatter: the rocket's burst (a rocket leaves the world discarded when it bursts). */
    private static void onLeave(EntityLeaveLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof FireworkRocketEntity rocket)
                || rocket.getRemovalReason() != Entity.RemovalReason.DISCARDED) return;
        CHASING.remove(rocket);
        ServerPlayer p = launcher(rocket);
        if (p == null || !ExileSkills.has(p, SCATTER)) return;
        for (Mob m : rocket.level().getEntitiesOfClass(Mob.class, rocket.getBoundingBox().inflate(SCATTER_REACH),
                m -> m instanceof Enemy && m instanceof PathfinderMob && m.isAlive() && !m.getType().is(Tags.EntityTypes.BOSSES))) {
            m.setTarget(null);
            Vec3 away = DefaultRandomPos.getPosAway((PathfinderMob) m, 12, 4, rocket.position());
            if (away != null) m.getNavigation().moveTo(away.x, away.y, away.z, 1.4);
        }
    }
}
