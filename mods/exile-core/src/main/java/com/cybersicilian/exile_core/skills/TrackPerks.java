package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.world.entity.Entity;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

/**
 * Trail and cover perks (#2421):
 * <ul>
 *   <li><b>Hunting's Spoor</b>: wild game within 32 blocks leaves tracks on any ground, its last eight steps a few
 *       seconds apart, seen by you alone.</li>
 *   <li><b>Archery's Smoke Arrows</b>: an arrow loosed while crouched bursts where it lands into a cloud of smoke,
 *       3 blocks round, that blinds whoever stands in it for six seconds.</li>
 * </ul>
 */
public final class TrackPerks {
    public static final String SPOOR = "hunting.spoor", SMOKE = "archery.smoke_arrows";
    static final double GAME_REACH = 32;
    static final int STEPS = 8, STEP_EVERY = 60, SMOKE_TICKS = 120;
    static final float SMOKE_RADIUS = 3F;
    private static final String SMOKE_TAG = "exile_smoke_arrow";
    private static final DustParticleOptions PRINT = new DustParticleOptions(new Vector3f(0.35F, 0.25F, 0.12F), 1F);

    /** Spoor: each watched animal's last steps. */
    private static final Map<Animal, Deque<Vec3>> STEPS_OF = new WeakHashMap<>();

    private TrackPerks() {}

    // Only real, loaded clouds interrupt sight. Test the segment, including two eyes outside the smoke.
    private static final Map<AreaEffectCloud, Boolean> COVER = new WeakHashMap<>();
    private static final String COVER_TAG = "exile_smoke_cover";

    public static boolean obscured(Entity observer, Entity subject) {
        if (observer.level().isClientSide() || COVER.isEmpty()) return false;
        if (observer instanceof ServerPlayer player && ExileSkills.has(player,AffinityPerks.SMOKE_SIGHT)) return false;
        return smoky(observer.level(),observer.getEyePosition(),subject.getEyePosition());
    }

    static boolean smoky(net.minecraft.world.level.Level level,Vec3 from,Vec3 to) {
        Vec3 delta=to.subtract(from);
        double length=delta.lengthSqr();
        for (var cloud : COVER.keySet()) {
            if (cloud.level() != level || cloud.isRemoved()) continue;
            Vec3 toward = cloud.position().subtract(from);
            double along = length==0 ? 0 : Math.clamp(toward.dot(delta) / length, 0, 1);
            if (toward.distanceToSqr(delta.scale(along)) <= cloud.getRadius() * cloud.getRadius()) return true;
        }
        return false;
    }

    /** A swing or a breath may enter smoke itself, but cannot travel through solid terrain. */
    static boolean clearPath(ServerPlayer p, Entity end) {
        var ray=new net.minecraft.world.level.ClipContext(p.getEyePosition(),end.getEyePosition(),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p);
        return p.level().clip(ray).getType()==net.minecraft.world.phys.HitResult.Type.MISS;
    }

    public static boolean clearSight(ServerPlayer p,Entity from,MobEffectInstance effect) {
        return from instanceof AreaEffectCloud cloud && cloud.getTags().contains(COVER_TAG)
                && effect.getEffect()==MobEffects.BLINDNESS && ExileSkills.has(p,AffinityPerks.SMOKE_SIGHT);
    }

    public static void init() {
        com.cybersicilian.exile_core.character.CharacterVerbs.sight(p -> {
            if (COVER.isEmpty() || !ExileSkills.has(p,AffinityPerks.SMOKE_SIGHT)) return java.util.List.of();
            return PerkAction.near(p,net.minecraft.world.entity.Mob.class,24).stream()
                    .filter(m -> m instanceof net.minecraft.world.entity.monster.Enemy && !p.isAlliedTo(m)
                            && smoky(p.level(),p.getEyePosition(),m.getEyePosition()) && p.hasLineOfSight(m)).toList();
        });
        NeoForge.EVENT_BUS.addListener(TrackPerks::onTick);
        NeoForge.EVENT_BUS.addListener(TrackPerks::onJoin);
        NeoForge.EVENT_BUS.addListener(TrackPerks::onImpact);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e) -> {
            if (e.getEntity() instanceof AreaEffectCloud cloud && !e.getLevel().isClientSide()) COVER.remove(cloud);
        });
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !NicheActs.real(p) || !ExileSkills.has(p, SPOOR)) return;
        boolean step = p.tickCount % STEP_EVERY == 0;
        for (Animal a : p.level().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(GAME_REACH),
                a -> a.isAlive() && QuarrySigns.game(a))) {
            Deque<Vec3> steps = STEPS_OF.computeIfAbsent(a, k -> new ArrayDeque<>());
            if (step && (steps.isEmpty() || steps.peekLast().distanceToSqr(a.position()) > 1)) {
                steps.addLast(a.position());
                while (steps.size() > STEPS) steps.removeFirst();
            }
            for (Vec3 at : steps) p.serverLevel().sendParticles(p, PRINT, true, at.x, at.y + 0.05, at.z, 2, 0.15, 0, 0.15, 0);
        }
    }

    /** Smoke Arrows: a crouched archer's arrow is marked as it leaves the bow. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof AreaEffectCloud cloud && !e.getLevel().isClientSide() && cloud.getTags().contains(COVER_TAG))
            COVER.put(cloud, true);
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof AbstractArrow arrow)
                || !(arrow.getOwner() instanceof ServerPlayer p) || !p.isShiftKeyDown() || !NicheActs.real(p)
                || CombatEvents.shotSkill(arrow, p) != Skill.ARCHERY || !ExileSkills.has(p, SMOKE)) return;
        arrow.addTag(SMOKE_TAG);
    }

    private static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof AbstractArrow arrow) || !arrow.getTags().contains(SMOKE_TAG) || arrow.level().isClientSide()) return;
        arrow.removeTag(SMOKE_TAG);
        Vec3 at = e.getRayTraceResult().getLocation();
        AreaEffectCloud cloud = new AreaEffectCloud(arrow.level(), at.x, at.y, at.z);
        cloud.addTag(COVER_TAG);
        cloud.setWaitTime(0);
        cloud.setRadius(SMOKE_RADIUS);
        cloud.setDuration(SMOKE_TICKS);
        cloud.setRadiusPerTick(0);
        cloud.setParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE);
        cloud.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, SMOKE_TICKS, 0));
        if (arrow.getOwner() instanceof ServerPlayer p) cloud.setOwner(p);
        arrow.level().addFreshEntity(cloud);
    }
}
