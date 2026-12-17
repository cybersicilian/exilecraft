package com.cybersicilian.exile_command.squad;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * Squad artillery & war-engine crewing (#1913): lets Command squads ordered to {@code VOLLEY} from a Command Post
 * crew nearby Superb Warfare artillery pieces (such as {@code MortarEntity} / {@code ArtilleryEntity}) without adding
 * a hard compile dependency on Superb Warfare.
 *
 * <p>When a crewed gun is within {@link #CREW_REACH} blocks (or mounted by the soldier), {@link #tickVolley} lays it
 * on the Command Post's volley target and, once it bears and while it has rounds, fires its main gun
 * ({@code ArtilleryEntity.vehicleShoot(LivingEntity, String, Vec3)}, reflectively) every {@link #FIRE_INTERVAL} ticks. Headless tests can also register a {@link GunHandler} for a probe
 * entity via {@link #registerTestGun(UUID, GunHandler)} when Superb Warfare is absent from the dev classpath.
 */
public final class GunCrew {
    private static final Logger LOG = LogUtils.getLogger();
    /** How close a squad member must stand to crew an artillery piece. */
    public static final double CREW_REACH = 6.0;
    /** Ticks between crewed artillery salvos. */
    public static final int FIRE_INTERVAL = 80;
    private static final String SBW_ARTILLERY = "com.atsuishio.superbwarfare.entity.vehicle.base.ArtilleryEntity";
    private static final String SBW_MORTAR = "com.atsuishio.superbwarfare.entity.vehicle.MortarEntity";
    /** The name every one of its artillery pieces gives its gun. */
    private static final String MAIN = "Main";
    /** Ticks a gun is given to turn onto a new target, and how near its barrel must come (the cosine of about eight degrees). */
    private static final int LAY_TICKS = 60;
    private static final double BEARS = 0.99;
    private static final String LAID_ON_KEY = "exile_command.gun_laid_on", LAID_AT_KEY = "exile_command.gun_laid_at";
    private static final String NEXT_SHOT_KEY = "exile_command.gun_crew_next";

    /** Optional hook for firing a custom or test gun entity. */
    @FunctionalInterface
    public interface GunHandler {
        boolean fire(ServerLevel level, PathfinderMob crew, Entity gun, Vec3 target);
    }

    private static final Map<UUID, GunHandler> TEST_GUNS = new ConcurrentHashMap<>();

    private GunCrew() {}

    /** Registers a test artillery handler for {@code gunId} (used by {@code GunCrewGameTest} without SBW). */
    public static void registerTestGun(UUID gunId, GunHandler handler) {
        TEST_GUNS.put(gunId, handler);
    }

    public static void clearTestGun(UUID gunId) {
        TEST_GUNS.remove(gunId);
    }

    /** True when {@code entity} is a Superb Warfare artillery piece (not its trucks, boats or drones) or a registered test gun. */
    public static boolean isGun(Entity entity) {
        if (entity == null || !entity.isAlive()) return false;
        if (TEST_GUNS.containsKey(entity.getUUID())) return true;
        return hasSuperclass(entity.getClass(), SBW_ARTILLERY);
    }

    /** Nearest crewable artillery entity within {@code radius} blocks of {@code mob} (including its own mount). */
    public static Optional<Entity> nearestGun(ServerLevel level, PathfinderMob mob, double radius) {
        Entity mounted = mob.getVehicle();
        if (isGun(mounted)) return Optional.of(mounted);
        AABB box = mob.getBoundingBox().inflate(radius);
        List<Entity> candidates = level.getEntities(mob, box, GunCrew::isGun);
        Entity best = null;
        double bestDist = radius * radius;
        for (Entity e : candidates) {
            double d = mob.distanceToSqr(e);
            if (d <= bestDist) {
                bestDist = d;
                best = e;
            }
        }
        return Optional.ofNullable(best);
    }

    /** True when {@code mob} can accept a Command Post artillery {@code VOLLEY} order right now. */
    public static boolean canCrew(ServerLevel level, PathfinderMob mob) {
        return nearestGun(level, mob, CREW_REACH).isPresent();
    }

    /**
     * Carries out one tick of a {@code VOLLEY} order on a crewed gun. Returns true while the soldier is crewing a gun
     * (so {@code OrderGoal} keeps the VOLLEY order instead of falling back to bow archery); returns false if no gun is
     * within reach.
     */
    public static boolean tickVolley(PathfinderMob crew, BlockPos targetPos) {
        if (!(crew.level() instanceof ServerLevel level)) return false;
        Optional<Entity> found = nearestGun(level, crew, CREW_REACH);
        if (found.isEmpty()) return false;
        Entity gun = found.get();
        Vec3 target = Vec3.atCenterOf(targetPos);
        crew.getLookControl().setLookAt(target.x, target.y, target.z, 30F, 30F);
        if (crew.distanceToSqr(gun) > 6.25 && crew.getVehicle() != gun) {
            crew.getNavigation().moveTo(gun, 1.0);
            return true;
        }
        crew.getNavigation().stop();
        long now = level.getGameTime();
        long next = crew.getPersistentData().getLong(NEXT_SHOT_KEY);
        if (now < next) return true;
        if (fireGun(level, crew, gun, target)) {
            crew.getPersistentData().putLong(NEXT_SHOT_KEY, now + FIRE_INTERVAL);
        } else {
            crew.getPersistentData().putLong(NEXT_SHOT_KEY, now + 20L);
        }
        return true;
    }

    /** Lays {@code gun} on {@code target} and fires it when it is ready ({@link #fireSbw}), or asks the test handler. True when a round left. */
    public static boolean fireGun(ServerLevel level, PathfinderMob crew, Entity gun, Vec3 target) {
        GunHandler custom = TEST_GUNS.get(gun.getUUID());
        if (custom != null) {
            boolean fired = custom.fire(level, crew, gun, target);
            if (fired) boom(level, gun);
            return fired;
        }
        return fireSbw(level, crew, gun, target);
    }

    /**
     * One look at a Superb Warfare gun: laid on a new target first, then fired once it has had time to turn, bears on
     * the target and has a round in it. The round, its sound and its smoke are the gun's own. False while it is not
     * yet ready, is empty, or cannot bear.
     */
    private static boolean fireSbw(ServerLevel level, LivingEntity gunner, Entity gun, Vec3 target) {
        try {
            long now = level.getGameTime(), at = BlockPos.containing(target).asLong();
            var data = gun.getPersistentData();
            if (!data.contains(LAID_AT_KEY) || data.getLong(LAID_ON_KEY) != at) {
                call(gun, "setTargetPos", new Class<?>[] {BlockPos.class}, BlockPos.containing(target));
                call(gun, "setLockTurret", new Class<?>[] {boolean.class}, false);
                call(gun, "resetTarget", new Class<?>[] {String.class}, MAIN);
                data.putLong(LAID_ON_KEY, at);
                data.putLong(LAID_AT_KEY, now);
                return false;
            }
            if (now - data.getLong(LAID_AT_KEY) < LAY_TICKS || !loaded(gun)) return false;
            if (!bears(gun, target)) {   // knocked off its aim, or it cannot reach: lay it again
                data.remove(LAID_AT_KEY);
                return false;
            }
            call(gun, "vehicleShoot", new Class<?>[] {LivingEntity.class, String.class, Vec3.class}, gunner, MAIN, target);
            return true;
        } catch (ReflectiveOperationException ex) {
            LOG.warn("Could not fire crewed gun {}: {}", gun.getType(), ex.toString());
            return false;
        }
    }

    /** Whether a round is ready: a shell in a mortar's tube, or rounds in any other gun's magazine. */
    private static boolean loaded(Entity gun) throws ReflectiveOperationException {
        if (hasSuperclass(gun.getClass(), SBW_MORTAR)) {
            return call(gun, "getItems", new Class<?>[0]) instanceof List<?> items && !items.isEmpty()
                    && items.get(0) instanceof net.minecraft.world.item.ItemStack shell && !shell.isEmpty();
        }
        return call(gun, "getAmmoCount", new Class<?>[] {String.class}, MAIN) instanceof Integer rounds && rounds > 0;
    }

    /** Whether the barrel points the target's way, as seen from above (its rise is the gun's own reckoning). */
    private static boolean bears(Entity gun, Vec3 target) throws ReflectiveOperationException {
        Vec3 barrel = hasSuperclass(gun.getClass(), SBW_MORTAR) ? gun.getLookAngle()
                : call(gun, "getShootVec", new Class<?>[] {String.class, float.class}, MAIN, 1.0F) instanceof Vec3 v ? v : gun.getLookAngle();
        Vec3 way = target.subtract(gun.position()).multiply(1, 0, 1), flat = barrel.multiply(1, 0, 1);
        if (flat.lengthSqr() < 1.0E-6) return true;   // straight up: no way to read it
        return flat.normalize().dot(way.normalize()) > BEARS;
    }

    private static Object call(Entity gun, String name, Class<?>[] params, Object... args) throws ReflectiveOperationException {
        Method m = findMethod(gun.getClass(), name, params);
        if (m == null) throw new NoSuchMethodException(name);
        return m.invoke(gun, args);
    }

    private static void boom(ServerLevel level, Entity gun) {
        level.playSound(null, gun.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 2.0f, 0.9f);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, gun.getX(), gun.getY() + 1.2, gun.getZ(), 10, 0.3, 0.3, 0.3, 0.03);
    }

    private static boolean hasSuperclass(Class<?> cls, String name) {
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            if (c.getName().equals(name)) return true;
        }
        return false;
    }

    private static Method findMethod(Class<?> cls, String name, Class<?>... params) {
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, params);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
            }
        }
        return null;
    }
}
