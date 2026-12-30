package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Iterator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import com.cybersicilian.exile_core.character.Characters;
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

    private static final String HEIGHT = "exile_burst_height", ARTIST = "exile_pyrotechnician";
    public static final String TARGET = "exile_burst_y";

    @FunctionalInterface public interface Audience {
        void watch(FireworkRocketEntity rocket, ServerPlayer artist, boolean finale);
    }
    private static Audience audience = (r, p, last) -> {};
    public static void audience(Audience listener) { audience = listener; }

    static int setHeight(ItemStack stack, float pitch) {
        int blocks = Math.clamp(1 + Math.round((90 - pitch) * 63 / 180), 1, 64);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(HEIGHT, blocks));
        return blocks;
    }

    static int height(ItemStack stack) {
        return Math.clamp(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(HEIGHT), 0, 64);
    }

    /** Only real bursts count. A saved rocket retains the identity of the character who launched it. */
    public static void burst(FireworkRocketEntity rocket) {
        if (rocket.isRemoved() || rocket.level().isClientSide()) return;
        var data = rocket.getPersistentData();
        if (!data.hasUUID(ARTIST)) return;
        var p = launcher(rocket);
        if (p == null || !Characters.is(p,data.getUUID(ARTIST)) || p.level() != rocket.level()) return;
        data.remove(ARTIST);
        boolean finale = TrickPerks.finale(p, rocket);
        if (finale || ExileSkills.has(p, OddJobsWaveThreePerks.CROWD_PLEASER)) audience.watch(rocket, p, finale);
    }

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
                ) return;
        ServerPlayer p = launcher(rocket);
        if (p == null) return;
        if (!rocket.isShotAtAngle()) {
            if (p.isFallFlying()) return;
            if (ExileSkills.has(p, OddJobsWaveThreePerks.CROWD_PLEASER) || ExileSkills.has(p, TrickPerks.FINALE))
                rocket.getPersistentData().putUUID(ARTIST, Characters.id(p));
            int blocks = height(rocket.getItem());
            if (blocks > 0 && ExileSkills.has(p, OddJobsWaveThreePerks.FUSE_TIMING))
                rocket.getPersistentData().putDouble(TARGET, rocket.getY() + blocks);
            return;
        }
        if (!ExileSkills.has(p, HOMING)) return;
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
