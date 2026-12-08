package com.cybersicilian.exile_core.motion;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.cybersicilian.exile.rules.wild.Herd;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Natural movement for every mob that walks by vanilla's controls (#2722, docs/natural-movement.md). The mixins in
 * {@code mixin/motion} ask here: whether a mob keeps its own gait, whether it is chasing, how far its path has left,
 * whether a stretch of path can be walked straight, where its herd is, whether it rests, and what frightened it.
 * The numbers are {@link com.cybersicilian.exile.rules.motion.Gait} and {@link Herd}.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class NaturalMotion {
    /** Mobs whose motion is their own (choreographed bosses, vehicles): vanilla's gait is left to them. */
    public static final TagKey<EntityType<?>> OWN_GAIT = tag("own_gait");
    /** Animals awake by night and resting by day. */
    public static final TagKey<EntityType<?>> NOCTURNAL = tag("nocturnal");
    /** Nodes ahead a path is straightened over, and how often (ticks). */
    public static final int AHEAD = 4, LOOK_EVERY = 5;
    /** Widest body whose path is straightened: wider ones keep vanilla's corner cutting, since one line misses their flanks. */
    static final double STRAIGHT_WIDTH = 1.0;

    private record Alarm(Vec3 from, long until) {}

    private static final Map<Mob, Alarm> ALARMS = Collections.synchronizedMap(new WeakHashMap<>());

    private NaturalMotion() {}

    public static boolean ownGait(Mob mob) {
        return mob.getType().is(OWN_GAIT) || mob.isVehicle();
    }

    /** A mob with a target, or angry: it turns fast and keeps its pace through turns. */
    public static boolean chasing(Mob mob) {
        return mob.getTarget() != null || mob.isAggressive();
    }

    /** Blocks left to the end of the mob's path, or {@code NaN} while chasing or with no path. */
    public static double remaining(Mob mob) {
        if (chasing(mob)) return Double.NaN;
        Path path = mob.getNavigation().getPath();
        if (path == null || path.isDone()) return Double.NaN;
        Node end = path.getEndNode();
        if (end == null) return Double.NaN;
        return Math.sqrt(mob.distanceToSqr(end.x + 0.5, end.y, end.z + 0.5));
    }

    /**
     * Whether the mob can walk straight from {@code from} to node {@code to} of its path, skipping the nodes between:
     * every node on the way on its own level and plain walking, and the ground under the line walkable all along.
     */
    public static boolean straight(Mob mob, Vec3 from, Path path, int next, int to) {
        if (mob.getBbWidth() > STRAIGHT_WIDTH || !mob.onGround()) return false;
        int level = Mth.floor(from.y + 0.01);
        for (int i = next; i <= to; i++) {
            Node node = path.getNode(i);
            if (node.y != level || node.type != PathType.WALKABLE) return false;
        }
        Vec3 end = path.getEntityPosAtNode(mob, to);
        double length = Math.sqrt(Mth.square(end.x - from.x) + Mth.square(end.z - from.z));
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (double d = 0.5; d < length; d += 0.5) {
            double t = d / length;
            at.set(Mth.floor(Mth.lerp(t, from.x, end.x)), level, Mth.floor(Mth.lerp(t, from.z, end.z)));
            PathType type = WalkNodeEvaluator.getPathTypeStatic(mob, at);
            if (type != PathType.WALKABLE || mob.getPathfindingMalus(type) != 0) return false;
        }
        return true;
    }

    /** The mob's kin (same kind, alive, within {@link Herd#KIN_RADIUS}), the mob not among them. */
    public static List<? extends Entity> kin(Mob mob) {
        return mob.level().getEntities(mob.getType(), mob.getBoundingBox().inflate(Herd.KIN_RADIUS),
                e -> e != mob && e.isAlive());
    }

    /** Whether this animal is one that keeps a herd and rests: wild animals, not pets. */
    public static boolean herds(PathfinderMob mob) {
        return mob instanceof Animal && !(mob instanceof TamableAnimal tame && tame.isTame()) && !mob.isLeashed()
                && !ownGait(mob);
    }

    /** Whether the animal is outside its waking hours, by its own local sun. */
    public static boolean resting(PathfinderMob mob) {
        if (!(mob.level() instanceof ServerLevel level)) return false;
        return Herd.resting(LocalSky.nightAt(level, mob.blockPosition()), mob.getType().is(NOCTURNAL));
    }

    /** What the mob runs from: whoever struck it, or what frightened its kin; {@code null} for nothing. */
    public static @Nullable Vec3 threat(Mob mob) {
        LivingEntity struck = mob.getLastHurtByMob();
        if (struck != null) return struck.position();
        Alarm alarm = alarm(mob);
        return alarm == null ? null : alarm.from();
    }

    /** Whether the mob's kin frightened it lately. */
    public static boolean alarmed(Mob mob) {
        return alarm(mob) != null;
    }

    private static @Nullable Alarm alarm(Mob mob) {
        Alarm alarm = ALARMS.get(mob);
        if (alarm == null) return null;
        if (mob.level().getGameTime() < alarm.until()) return alarm;
        ALARMS.remove(mob);
        return null;
    }

    /** A struck animal's fright spreads to its kin near by: they flee from what struck it, without turning on it. */
    @SubscribeEvent
    public static void onStruck(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof PathfinderMob struck) || !herds(struck) || e.getSource().getEntity() == null) return;
        Vec3 from = e.getSource().getEntity().position();
        long until = struck.level().getGameTime() + Herd.ALARM_TICKS;
        AABB near = struck.getBoundingBox().inflate(Herd.ALARM_RADIUS);
        for (Entity other : struck.level().getEntities(struck.getType(), near, o -> o != struck && o.isAlive())) {
            if (other instanceof PathfinderMob kin && herds(kin)) ALARMS.put(kin, new Alarm(from, until));
        }
    }

    private static TagKey<EntityType<?>> tag(String name) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name));
    }
}
