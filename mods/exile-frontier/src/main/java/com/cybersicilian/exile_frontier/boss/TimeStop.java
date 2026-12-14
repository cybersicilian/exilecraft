package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Stopped time in a sphere (the Escapement's lock, docs/bosses/16-escapement.md § The Lock; #3144): while a stop holds,
 * every entity inside it skips its tick except players, what players ride or carry, and the stop's owner (which runs
 * its own lock). A skipped tick keeps the entity's motion, so a stopped arrow or tooth hangs where it was and flies on
 * at release with the speed it had. Every few ticks each moving thing in the stop draws its next 20 ticks of travel as
 * a trace, so every hanging threat shows where it will go.
 *
 * <p>General: any boss or device can stop time with {@link #stop} and let go with {@link #release}. A stop whose owner
 * has left the level is dropped the first time it would hold something. Server side only;
 * clients see stopped entities hold still because the server stops sending them on. Not saved: a stop dies with a
 * restart, and its owner's lock with it.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class TimeStop {
    /** Ticks of travel a hanging thing's trace shows, and how often it is drawn. */
    public static final int TRACE_TICKS = 20, TRACE_EVERY = 4;

    /**
     * One stop: whose, where, how wide, until when (game time), the trace particle (null, none), and the part of the
     * sphere it holds (null, all of it: the Split Second stops one half of the dial).
     */
    private record Zone(ResourceKey<Level> dimension, UUID owner, Vec3 centre, double radius, long until,
            @Nullable ParticleOptions trace, @Nullable Predicate<Vec3> where) {
        boolean holds(Entity e) {
            return e.level().dimension() == dimension && e.position().distanceToSqr(centre) <= radius * radius
                    && (where == null || where.test(e.position()));
        }
    }

    private static final Map<UUID, Zone> ZONES = new ConcurrentHashMap<>();

    private TimeStop() {
    }

    /** Stops time within {@code radius} of {@code centre} for {@code ticks}, until {@link #release} or the time runs out. */
    public static void stop(ServerLevel level, Entity owner, Vec3 centre, double radius, int ticks,
            @Nullable ParticleOptions trace) {
        stop(level, owner, centre, radius, ticks, trace, null);
    }

    /**
     * {@link #stop(ServerLevel, Entity, Vec3, double, int, ParticleOptions) Stops time} only where {@code where} holds
     * inside the sphere (the Escapement's Split Second: one half of the dial). What flies into that part hangs there.
     */
    public static void stop(ServerLevel level, Entity owner, Vec3 centre, double radius, int ticks,
            @Nullable ParticleOptions trace, @Nullable Predicate<Vec3> where) {
        ZONES.put(owner.getUUID(), new Zone(level.dimension(), owner.getUUID(), centre, radius,
                level.getGameTime() + ticks, trace, where));
    }

    /** Lets go of {@code owner}'s stop, if it has one. */
    public static void release(Entity owner) {
        ZONES.remove(owner.getUUID());
    }

    public static boolean stopping(Entity owner) {
        return ZONES.containsKey(owner.getUUID());
    }

    /** Whether time stands still for {@code e} now. */
    public static boolean stopped(Entity e) {
        if (ZONES.isEmpty() || exempt(e)) return false;
        long now = e.level().getGameTime();
        for (Zone z : ZONES.values()) {
            if (z.until() <= now || !z.holds(e) || e.getUUID().equals(z.owner())) continue;
            if (orphaned(z, e.level())) {
                ZONES.remove(z.owner(), z); // a stop dies with its owner: nobody is left to release it
                continue;
            }
            return true;
        }
        return false;
    }

    /**
     * Whether a stop's owner is gone from its level (dead and removed, discarded, unloaded). Its lock can't run then,
     * and nothing would release the stop before its time ran out: everything near would hang for nobody. Asked only
     * for an entity the stop would hold, in the stop's own level.
     */
    private static boolean orphaned(Zone z, Level level) {
        if (!(level instanceof ServerLevel server)) return false;
        Entity owner = server.getEntity(z.owner());
        return owner == null || owner.isRemoved();
    }

    private static boolean exempt(Entity e) {
        if (e instanceof Player) return true;
        if (e.getRootVehicle() instanceof Player || e.hasPassenger(p -> p instanceof Player)) return true;
        return e.getVehicle() != null && e.getRootVehicle().hasPassenger(p -> p instanceof Player); // riding with a player
    }

    @SubscribeEvent
    public static void tick(EntityTickEvent.Pre event) {
        Entity e = event.getEntity();
        if (e.level().isClientSide || !stopped(e)) return;
        event.setCanceled(true);
    }

    /** Server, from the owner's tick: drops spent stops and draws the traces of {@code owner}'s. */
    public static void tickOwner(ServerLevel level, Entity owner) {
        long now = level.getGameTime();
        ZONES.values().removeIf(z -> z.until() <= now);
        Zone z = ZONES.get(owner.getUUID());
        if (z == null || z.trace() == null || now % TRACE_EVERY != 0) return;
        AABB box = new AABB(z.centre(), z.centre()).inflate(z.radius());
        List<Entity> inside = level.getEntities(owner, box, e -> !exempt(e) && z.holds(e));
        for (Entity e : inside) {
            Vec3 v = e.getDeltaMovement();
            if (v.lengthSqr() < 1.0E-3) continue;
            Vec3 at = e.position().add(0.0, e.getBbHeight() / 2.0, 0.0);
            for (int t = 2; t <= TRACE_TICKS; t += 2) {
                Vec3 p = at.add(v.scale(t));
                level.sendParticles(z.trace(), p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }
}
