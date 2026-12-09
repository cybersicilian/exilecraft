package com.cybersicilian.exile_core.explosive;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * What outlasts a burst, on the server: smoke clouds that hide what is behind or inside them (from mobs and from
 * {@code WorldSight}, so Stealth reads them), magma splashes cooling to stone, and beenade bees that leave when their
 * time is up. All held in memory; a stopping server cools its magma at once, and a bee whose time passed while its
 * chunk was unloaded is turned away when it loads.
 */
public final class Lingering {
    private record Cloud(ResourceKey<Level> dim, Vec3 at, double radius, long until) {}

    private record Cooling(ResourceKey<Level> dim, BlockPos pos, long at) {}

    private record Swarm(ResourceKey<Level> dim, UUID bee, long until) {}

    /** Persistent data on a beenade bee: the game time it leaves at. */
    private static final String SWARM_UNTIL = "exile_core:swarm_until";
    /** A mob this close still finds you in smoke. */
    private static final double SMOKE_TOUCH = 2.5;
    private static final List<Cloud> CLOUDS = new ArrayList<>();
    private static final List<Cooling> COOLING = new ArrayList<>();
    private static final List<Swarm> SWARMS = new ArrayList<>();

    private Lingering() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(Lingering::tick);
        NeoForge.EVENT_BUS.addListener(Lingering::joined);
        NeoForge.EVENT_BUS.addListener(Lingering::retarget);
        NeoForge.EVENT_BUS.addListener(Lingering::stopping);
    }

    static void smoke(ServerLevel level, Vec3 at, double radius, long until) {
        CLOUDS.add(new Cloud(level.dimension(), at, radius, until));
    }

    static void cool(ServerLevel level, BlockPos pos, long at) {
        COOLING.add(new Cooling(level.dimension(), pos.immutable(), at));
    }

    /** Marks a bee as a beenade's; it joins the swarm list when it enters the world. */
    static void swarm(Entity bee, long until) {
        bee.getPersistentData().putLong(SWARM_UNTIL, until);
    }

    /** Whether smoke stands between {@code from} and {@code to}, or round either end. Server side only. */
    public static boolean hides(Level level, Vec3 from, Vec3 to) {
        if (CLOUDS.isEmpty() || level.isClientSide) return false;
        for (Cloud c : CLOUDS) {
            if (c.dim == level.dimension() && distanceToSegment(c.at, from, to) <= c.radius) return true;
        }
        return false;
    }

    private static double distanceToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double len = ab.lengthSqr();
        double t = len < 1.0E-9 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dot(ab) / len));
        return p.distanceTo(a.add(ab.scale(t)));
    }

    private static boolean lost(Mob mob, LivingEntity target) {
        return mob.distanceTo(target) > SMOKE_TOUCH && hides(mob.level(), mob.getEyePosition(), target.getEyePosition());
    }

    private static void tick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        ResourceKey<Level> dim = level.dimension();
        CLOUDS.removeIf(c -> c.dim == dim && now >= c.until);
        for (Cloud c : CLOUDS) {
            if (c.dim != dim) continue;
            if (now % 4 == 0) level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, c.at.x, c.at.y, c.at.z, 6,
                    c.radius / 2, c.radius / 3, c.radius / 2, 0.005);
            if (now % 10 == 0) blind(level, c);
        }
        COOLING.removeIf(c -> c.dim == dim && now >= c.at && cool(level, c.pos));
        if (now % 20 == 0) SWARMS.removeIf(s -> s.dim == dim && now >= s.until && leave(level, s.bee));
    }

    /** Mobs near a cloud whose target it hides lose that target. */
    private static void blind(ServerLevel level, Cloud c) {
        AABB near = AABB.ofSize(c.at, c.radius * 2 + 32, c.radius * 2 + 16, c.radius * 2 + 32);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, near, m -> m.getTarget() != null)) {
            if (!lost(mob, mob.getTarget())) continue;
            mob.setTarget(null);
            mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        }
    }

    /** A mob can't take a new target it can't see through smoke. */
    private static void retarget(LivingChangeTargetEvent e) {
        if (CLOUDS.isEmpty() || !(e.getEntity() instanceof Mob mob)) return;
        LivingEntity target = e.getNewAboutToBeSetTarget();
        if (target != null && lost(mob, target)) e.setCanceled(true);
    }

    private static boolean cool(ServerLevel level, BlockPos pos) {
        if (level.isLoaded(pos) && level.getBlockState(pos).is(Blocks.LAVA)) level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        return true;
    }

    private static boolean leave(ServerLevel level, UUID bee) {
        Entity e = level.getEntity(bee);
        if (e != null) e.discard();
        return true;
    }

    private static void joined(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !e.getEntity().getPersistentData().contains(SWARM_UNTIL)) return;
        long until = e.getEntity().getPersistentData().getLong(SWARM_UNTIL);
        if (e.getLevel().getGameTime() >= until) e.setCanceled(true);
        else SWARMS.add(new Swarm(e.getLevel().dimension(), e.getEntity().getUUID(), until));
    }

    private static void stopping(ServerStoppingEvent e) {
        MinecraftServer server = e.getServer();
        for (Cooling c : COOLING) {
            ServerLevel level = server.getLevel(c.dim);
            if (level != null) cool(level, c.pos);
        }
        for (Swarm s : SWARMS) {
            ServerLevel level = server.getLevel(s.dim);
            if (level != null) leave(level, s.bee);
        }
        COOLING.clear();
        SWARMS.clear();
        CLOUDS.clear();
    }
}
