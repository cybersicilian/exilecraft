package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Weather, water, wolves and wreckage (#2421):
 * <ul>
 *   <li><b>Storm Chasing's Eye of the Storm</b>: lightning nobody called never lands within 8 blocks of you.</li>
 *   <li><b>Storm Chasing's Static</b>: in a thunderstorm under the sky, your blows stagger (slowed, shoved back).</li>
 *   <li><b>Swimming's Gills</b>: a drink of water lets you breathe underwater for a minute.</li>
 *   <li><b>Werewolf's Wolf Kin</b>: wild wolves never turn on you.</li>
 *   <li><b>Werewolf's Hamstring</b>: a bite from behind leaves a foe limping for five seconds.</li>
 *   <li><b>Vandalism's Bull in a China Shop</b>: sprinting, every pot and pane you run into breaks, and each heals you
 *       a little.</li>
 *   <li><b>Intimidation's Warning Shot</b>: an arrow that lands beside a hostile (within 2 blocks, missing it) makes it
 *       back down from its mark.</li>
 * </ul>
 */
public final class WildPerks {
    public static final String EYE_OF_STORM = "storm_chasing.eye_of_the_storm", STATIC = "storm_chasing.static",
            GILLS = "swimming.gills", WOLF_KIN = "werewolf.wolf_kin", HAMSTRING = "werewolf.hamstring",
            BULL = "vandalism.bull_in_a_china_shop", WARNING_SHOT = "intimidation.warning_shot";
    static final double CALM = 8, NEAR_MISS = 2;
    static final float SHARD_HEAL = 1.0F;

    private WildPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(WildPerks::onJoin);
        NeoForge.EVENT_BUS.addListener(WildPerks::onHit);
        NeoForge.EVENT_BUS.addListener(WildPerks::onDrink);
        NeoForge.EVENT_BUS.addListener(WildPerks::onTarget);
        ServerPerkTicks.add(WildPerks::onTick);
        NeoForge.EVENT_BUS.addListener(WildPerks::onImpact);
    }

    /** Eye of the Storm: a natural bolt near a perk holder never lands. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getEntity() instanceof LightningBolt bolt) || bolt.getCause() != null
                || !(e.getLevel() instanceof ServerLevel level)) return;
        Vec3 at = bolt.position();
        boolean calm = level.players().stream().anyMatch(p -> p instanceof ServerPlayer sp && sp.distanceToSqr(at) < CALM * CALM
                && ExileSkills.has(sp, EYE_OF_STORM));
        if (calm) e.setCanceled(true);
    }

    private static void onHit(LivingDamageEvent.Post e) {
        if (!(e.getSource().getDirectEntity() instanceof ServerPlayer p) || e.getEntity() == p || !NicheActs.real(p)) return;
        LivingEntity foe = e.getEntity();
        if (foe.getType().is(Tags.EntityTypes.BOSSES)) return;
        if (ExileSkills.has(p, STATIC) && p.level().canSeeSky(p.blockPosition()) && Sky.thunderingNear(p.level(), p.blockPosition())) {
            CombatBalance.stagger(foe, 30, 2, 0);
            foe.knockback(0.6, p.getX() - foe.getX(), p.getZ() - foe.getZ());
            p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, foe.getX(), foe.getY(0.6), foe.getZ(), 8, 0.3, 0.3, 0.3, 0.1);
        }
        Vec3 facing = foe.getLookAngle().multiply(1, 0, 1);
        if (ExileSkills.has(p, HAMSTRING) && p.position().subtract(foe.position()).dot(facing) < 0
                && WerewolfPerks.bite(p, e.getSource())) {
            foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1));
        }
    }

    /** Gills: a bottle of water. */
    private static void onDrink(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        PotionContents drink = e.getItem().get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
        if (drink != null && drink.is(Potions.WATER) && ExileSkills.has(p, GILLS)) {
            p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 1200, 0));
        }
    }

    /** Wolf Kin: a wild wolf won't take you as its mark. */
    private static void onTarget(LivingChangeTargetEvent e) {
        if (e.getEntity() instanceof Wolf w && !w.isTame() && e.getNewAboutToBeSetTarget() instanceof ServerPlayer p
                && WolfKin.knows(w, p)) e.setNewAboutToBeSetTarget(null);
    }

    /** Bull in a China Shop: what a sprinting player runs into. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isSprinting() || p.tickCount % 2 != 0 || !NicheActs.real(p)) return;
        if (!ExileSkills.has(p, BULL)) return;
        ServerLevel level = p.serverLevel();
        AABB box = p.getBoundingBox().inflate(0.3);
        for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = level.getBlockState(at);
            if (!(state.getBlock() instanceof FlowerPotBlock || state.getBlock() instanceof DecoratedPotBlock
                    || state.is(Tags.Blocks.GLASS_PANES))) continue;
            level.destroyBlock(at.immutable(), true, p);
            p.heal(SHARD_HEAL);
        }
    }

    /** Warning Shot: an arrow into the ground beside a hostile. */
    private static void onImpact(ProjectileImpactEvent e) {
        if (!(e.getRayTraceResult() instanceof BlockHitResult hit) || !(e.getProjectile() instanceof AbstractArrow arrow)
                || !(arrow.getOwner() instanceof ServerPlayer p) || !ExileSkills.has(p, WARNING_SHOT)) return;
        Vec3 at = hit.getLocation();
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(NEAR_MISS),
                m -> m instanceof Enemy && m.getTarget() != null && !m.getType().is(Tags.EntityTypes.BOSSES))) {
            m.setTarget(null);
            Vec3 away = m.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(6);
            m.getNavigation().moveTo(m.getX() + away.x, m.getY(), m.getZ() + away.z, 1.1);
            p.level().playSound(null, m.blockPosition(), SoundEvents.ARROW_HIT, SoundSource.HOSTILE, 0.6F, 0.6F);
        }
    }
}
