package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Stray;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Reaches' mob rosters (#3299, #2654, #3300, #3301, #3302; docs/progression/acts/act-10-reaches.md):
 * creatures, hunters, raiders, and Strikefields' Arc Hounds & Coilgnaw built cleanly on existing rigs.
 */
public final class ReachFauna {
    static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    // Strikefields (#3299, #2654)
    public static final DeferredHolder<EntityType<?>, EntityType<CoilGrazer>> COIL_GRAZER =
            ENTITIES.register("coil_grazer", () -> EntityType.Builder.of(CoilGrazer::new, MobCategory.CREATURE)
                    .sized(0.9F, 1.3F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":coil_grazer"));

    public static final DeferredHolder<EntityType<?>, EntityType<ArcStalker>> ARC_STALKER =
            ENTITIES.register("arc_stalker", () -> EntityType.Builder.of(ArcStalker::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.77F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":arc_stalker"));

    public static final DeferredHolder<EntityType<?>, EntityType<SpireRaider>> SPIRE_RAIDER =
            ENTITIES.register("spire_raider", () -> EntityType.Builder.of(SpireRaider::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":spire_raider"));

    public static final DeferredHolder<EntityType<?>, EntityType<Sparkcur>> SPARKCUR =
            ENTITIES.register("sparkcur", () -> EntityType.Builder.of(Sparkcur::new, MobCategory.MONSTER)
                    .sized(0.75F, 0.85F).clientTrackingRange(8).build(ExileFrontier.MOD_ID + ":sparkcur"));

    public static final DeferredHolder<EntityType<?>, EntityType<Stormhound>> STORMHOUND =
            ENTITIES.register("stormhound", () -> EntityType.Builder.of(Stormhound::new, MobCategory.MONSTER)
                    .sized(0.85F, 0.95F).clientTrackingRange(8).build(ExileFrontier.MOD_ID + ":stormhound"));

    public static final DeferredHolder<EntityType<?>, EntityType<Coilgnaw>> COILGNAW =
            ENTITIES.register("coilgnaw", () -> EntityType.Builder.of(Coilgnaw::new, MobCategory.MONSTER)
                    .sized(0.9F, 0.9F).clientTrackingRange(8).build(ExileFrontier.MOD_ID + ":coilgnaw"));

    // Long Noon (#3300)
    public static final DeferredHolder<EntityType<?>, EntityType<PrismGrazer>> PRISM_GRAZER =
            ENTITIES.register("prism_grazer", () -> EntityType.Builder.of(PrismGrazer::new, MobCategory.CREATURE)
                    .sized(0.9F, 1.3F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":prism_grazer"));

    public static final DeferredHolder<EntityType<?>, EntityType<GlintHunter>> GLINT_HUNTER =
            ENTITIES.register("glint_hunter", () -> EntityType.Builder.of(GlintHunter::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.99F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":glint_hunter"));

    public static final DeferredHolder<EntityType<?>, EntityType<MirrorRaider>> MIRROR_RAIDER =
            ENTITIES.register("mirror_raider", () -> EntityType.Builder.of(MirrorRaider::new, MobCategory.MONSTER)
                    .sized(0.4F, 0.8F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":mirror_raider"));

    // Glassmelt (#3301)
    public static final DeferredHolder<EntityType<?>, EntityType<Slagshell>> SLAGSHELL =
            ENTITIES.register("slagshell", () -> EntityType.Builder.of(Slagshell::new, MobCategory.CREATURE)
                    .fireImmune().sized(0.9F, 1.7F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":slagshell"));

    public static final DeferredHolder<EntityType<?>, EntityType<KilnStalker>> KILN_STALKER =
            ENTITIES.register("kiln_stalker", () -> EntityType.Builder.of(KilnStalker::new, MobCategory.MONSTER)
                    .fireImmune().sized(1.0F, 1.0F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":kiln_stalker"));

    public static final DeferredHolder<EntityType<?>, EntityType<SlagRaider>> SLAG_RAIDER =
            ENTITIES.register("slag_raider", () -> EntityType.Builder.of(SlagRaider::new, MobCategory.MONSTER)
                    .fireImmune().sized(0.7F, 2.4F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":slag_raider"));

    // Stillwork (#3302)
    public static final DeferredHolder<EntityType<?>, EntityType<BrassDrone>> BRASS_DRONE =
            ENTITIES.register("brass_drone", () -> EntityType.Builder.of(BrassDrone::new, MobCategory.CREATURE)
                    .sized(0.7F, 0.6F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":brass_drone"));

    public static final DeferredHolder<EntityType<?>, EntityType<PendulumStalker>> PENDULUM_STALKER =
            ENTITIES.register("pendulum_stalker", () -> EntityType.Builder.of(PendulumStalker::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":pendulum_stalker"));

    public static final DeferredHolder<EntityType<?>, EntityType<GearRaider>> GEAR_RAIDER =
            ENTITIES.register("gear_raider", () -> EntityType.Builder.of(GearRaider::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":gear_raider"));

    private ReachFauna() {}

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(ReachFauna::attributes);
        modBus.addListener(ReachFauna::placements);
    }

    private static void attributes(EntityAttributeCreationEvent e) {
        e.put(COIL_GRAZER.get(), CoilGrazer.createStrikefieldsAttributes().build());
        e.put(ARC_STALKER.get(), ArcStalker.createStrikefieldsAttributes().build());
        e.put(SPIRE_RAIDER.get(), SpireRaider.createStrikefieldsAttributes().build());
        e.put(SPARKCUR.get(), Sparkcur.createAttributes().build());
        e.put(STORMHOUND.get(), Stormhound.createAttributes().build());
        e.put(COILGNAW.get(), Coilgnaw.createAttributes().build());
        e.put(PRISM_GRAZER.get(), PrismGrazer.createLongNoonAttributes().build());
        e.put(GLINT_HUNTER.get(), GlintHunter.createLongNoonAttributes().build());
        e.put(MIRROR_RAIDER.get(), MirrorRaider.createLongNoonAttributes().build());
        e.put(SLAGSHELL.get(), Slagshell.createGlassmeltAttributes().build());
        e.put(KILN_STALKER.get(), KilnStalker.createGlassmeltAttributes().build());
        e.put(SLAG_RAIDER.get(), SlagRaider.createGlassmeltAttributes().build());
        e.put(BRASS_DRONE.get(), BrassDrone.createStillworkAttributes().build());
        e.put(PENDULUM_STALKER.get(), PendulumStalker.createStillworkAttributes().build());
        e.put(GEAR_RAIDER.get(), GearRaider.createStillworkAttributes().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent e) {
        e.register(COIL_GRAZER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, rng) -> level.getBlockState(pos.below()).isSolid(),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(ARC_STALKER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(SPIRE_RAIDER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(SPARKCUR.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(STORMHOUND.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(COILGNAW.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(PRISM_GRAZER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, rng) -> level.getBlockState(pos.below()).isSolid(),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(GLINT_HUNTER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(MIRROR_RAIDER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(SLAGSHELL.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, rng) -> level.getBlockState(pos.below()).isSolid(),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(KILN_STALKER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, rng) -> level.getBlockState(pos.below()).isSolid(),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(SLAG_RAIDER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(BRASS_DRONE.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, rng) -> level.getBlockState(pos.below()).isSolid(),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(PENDULUM_STALKER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(GEAR_RAIDER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    /** Farmable copper-fleeced storm grazer: immune to sky bolts; sheds Raw Fulgurium when hunted. */
    public static class CoilGrazer extends Sheep {
        public CoilGrazer(EntityType<? extends Sheep> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createStrikefieldsAttributes() {
            return Sheep.createAttributes().add(Attributes.MAX_HEALTH, 28.0).add(Attributes.ARMOR, 4.0);
        }

        @Override
        public void thunderHit(ServerLevel level, LightningBolt bolt) {
            heal(4.0F);
        }

        @Override
        public boolean hurt(DamageSource source, float amount) {
            if (source.is(DamageTypes.LIGHTNING_BOLT)) return false;
            return super.hurt(source, amount);
        }
    }

    /** Storm hunter of the Strikefields: fast leaping predator immune to lightning. */
    public static class ArcStalker extends Breeze {
        public ArcStalker(EntityType<? extends Breeze> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createStrikefieldsAttributes() {
            return Breeze.createAttributes()
                    .add(Attributes.MAX_HEALTH, 60.0)
                    .add(Attributes.MOVEMENT_SPEED, 0.65)
                    .add(Attributes.ATTACK_DAMAGE, 8.0)
                    .add(Attributes.ARMOR, 6.0);
        }

        @Override
        public void thunderHit(ServerLevel level, LightningBolt bolt) {
            heal(6.0F);
        }

        @Override
        public boolean hurt(DamageSource source, float amount) {
            if (source.is(DamageTypes.LIGHTNING_BOLT)) return false;
            return super.hurt(source, amount);
        }
    }

    /** Base raider of the Strikefields: drawn to storm bases and lightning rods. */
    public static class SpireRaider extends Blaze {
        public SpireRaider(EntityType<? extends Blaze> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createStrikefieldsAttributes() {
            return Blaze.createAttributes()
                    .add(Attributes.MAX_HEALTH, 50.0)
                    .add(Attributes.ATTACK_DAMAGE, 9.0)
                    .add(Attributes.FOLLOW_RANGE, 48.0)
                    .add(Attributes.ARMOR, 5.0);
        }

        @Override
        public void thunderHit(ServerLevel level, LightningBolt bolt) {
            heal(5.0F);
        }

        @Override
        public boolean hurt(DamageSource source, float amount) {
            if (source.is(DamageTypes.LIGHTNING_BOLT)) return false;
            return super.hurt(source, amount);
        }
    }

    /** Strikefields swarm hunter (#2654): pack-hunting arc hound whose bite chains to the nearest other target within 4 blocks. */
    public static class Sparkcur extends Monster {
        public Sparkcur(EntityType<? extends Monster> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createAttributes() {
            return Monster.createMonsterAttributes()
                    .add(Attributes.MAX_HEALTH, 26.0)
                    .add(Attributes.MOVEMENT_SPEED, 0.34)
                    .add(Attributes.ATTACK_DAMAGE, 6.0)
                    .add(Attributes.FOLLOW_RANGE, 28.0);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, true));
            goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
            goalSelector.addGoal(7, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override
        public boolean doHurtTarget(Entity target) {
            boolean hit = super.doHurtTarget(target);
            if (!hit || !(level() instanceof ServerLevel sl)) return hit;
            LivingEntity arc = sl.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(4.0),
                    e -> e != this && e != target && e.isAlive() && !e.isSpectator()
                            && !(e instanceof Sparkcur || e instanceof Stormhound || e instanceof Coilgnaw
                            || e instanceof ArcStalker || e instanceof SpireRaider))
                    .stream()
                    .min(Comparator.<LivingEntity>comparingInt(e -> e instanceof Player ? 0 : 1)
                            .thenComparingDouble(e -> e.distanceToSqr(target)))
                    .orElse(null);
            if (arc != null) {
                arc.hurt(damageSources().lightningBolt(), 3.0F);
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, arc.getX(), arc.getY() + 0.6, arc.getZ(),
                        12, 0.3, 0.3, 0.3, 0.08);
                sl.playSound(null, arc.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 0.4F, 1.6F);
            }
            return true;
        }

        @Override
        public void thunderHit(ServerLevel level, LightningBolt bolt) {
            heal(4.0F);
        }

        @Override
        public boolean hurt(DamageSource source, float amount) {
            if (source.is(DamageTypes.LIGHTNING_BOLT)) return false;
            return super.hurt(source, amount);
        }
    }

    /** Strikefields skirmisher (#2654): vanishes and arrives where a lightning strike lands within 24 blocks. */
    public static class Stormhound extends Monster {
        public Stormhound(EntityType<? extends Monster> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createAttributes() {
            return Monster.createMonsterAttributes()
                    .add(Attributes.MAX_HEALTH, 36.0)
                    .add(Attributes.MOVEMENT_SPEED, 0.36)
                    .add(Attributes.ATTACK_DAMAGE, 8.0)
                    .add(Attributes.FOLLOW_RANGE, 32.0);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.3, true));
            goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
            goalSelector.addGoal(7, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level() instanceof ServerLevel sl && tickCount % 5 == 0) {
                LightningBolt bolt = sl.getEntitiesOfClass(LightningBolt.class, getBoundingBox().inflate(24.0),
                        b -> b.distanceToSqr(this) > 4.0)
                        .stream()
                        .min(Comparator.comparingDouble(b -> b.distanceToSqr(this)))
                        .orElse(null);
                if (bolt != null) {
                    rideStrike(bolt.position());
                }
            }
        }

        /** Teleports to a lightning strike's landing spot with electric sparks. */
        public void rideStrike(Vec3 strikePos) {
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.6, getZ(), 14, 0.3, 0.4, 0.3, 0.1);
                teleportTo(strikePos.x, strikePos.y, strikePos.z);
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, strikePos.x, strikePos.y + 0.6, strikePos.z,
                        18, 0.3, 0.4, 0.3, 0.1);
                sl.playSound(null, blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 0.5F, 1.3F);
            }
        }

        @Override
        public void thunderHit(ServerLevel level, LightningBolt bolt) {
            heal(5.0F);
        }

        @Override
        public boolean hurt(DamageSource source, float amount) {
            if (source.is(DamageTypes.LIGHTNING_BOLT)) return false;
            return super.hurt(source, amount);
        }
    }

    /** Strikefields bruiser (#2654): seeks bases and gnaws away lightning rods and copper grounding blocks. */
    public static class Coilgnaw extends Monster {
        public Coilgnaw(EntityType<? extends Monster> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createAttributes() {
            return Monster.createMonsterAttributes()
                    .add(Attributes.MAX_HEALTH, 48.0)
                    .add(Attributes.MOVEMENT_SPEED, 0.27)
                    .add(Attributes.ATTACK_DAMAGE, 9.0)
                    .add(Attributes.ARMOR, 6.0)
                    .add(Attributes.FOLLOW_RANGE, 24.0);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.05, true));
            goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.9));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
            goalSelector.addGoal(7, new RandomLookAroundGoal(this));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (!level().isClientSide && tickCount % 20 == 0 && level() instanceof ServerLevel sl) {
                gnawNearestRod(sl);
            }
        }

        public static boolean isGroundingBlock(BlockState state) {
            return state.is(Blocks.LIGHTNING_ROD) || state.is(Blocks.COPPER_BLOCK)
                    || state.is(Blocks.WAXED_COPPER_BLOCK) || state.is(Blocks.EXPOSED_COPPER)
                    || state.is(Blocks.WEATHERED_COPPER) || state.is(Blocks.OXIDIZED_COPPER)
                    || state.is(Blocks.CUT_COPPER) || state.is(Blocks.OXIDIZED_CUT_COPPER);
        }

        /** Gnaws down a nearby lightning rod or copper grounding block, or navigates toward the nearest one. */
        public BlockPos gnawNearestRod(ServerLevel sl) {
            BlockPos center = blockPosition();
            BlockPos nearest = null;
            int nearestPriority = Integer.MAX_VALUE;
            double nearestDist = Double.MAX_VALUE;
            for (BlockPos p : BlockPos.betweenClosed(center.offset(-12, -3, -12), center.offset(12, 4, 12))) {
                BlockState st = sl.getBlockState(p);
                if (!isGroundingBlock(st)) continue;
                int priority = st.is(Blocks.LIGHTNING_ROD) ? 0 : 1;
                double d = p.distSqr(center);
                if (priority < nearestPriority || (priority == nearestPriority && d < nearestDist)) {
                    nearestPriority = priority;
                    nearestDist = d;
                    nearest = p.immutable();
                }
            }
            if (nearest == null) return null;
            if (nearestDist <= 6.25) {
                sl.destroyBlock(nearest, true, this);
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, nearest.getX() + 0.5, nearest.getY() + 0.5,
                        nearest.getZ() + 0.5, 10, 0.25, 0.25, 0.25, 0.05);
                sl.playSound(null, nearest, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 0.5F, 1.2F);
                return nearest;
            }
            getNavigation().moveTo(nearest.getX() + 0.5, nearest.getY(), nearest.getZ() + 0.5, 1.15);
            return null;
        }
    }

    /** Farmable salt-and-crystal grazer of the Long Noon: yields Raw Prismium and Prismium Dust. */
    public static class PrismGrazer extends Goat {
        public PrismGrazer(EntityType<? extends Goat> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createLongNoonAttributes() {
            return Goat.createAttributes().add(Attributes.MAX_HEALTH, 30.0).add(Attributes.ARMOR, 4.0);
        }
    }

    /** Sun-blind refraction hunter of the Long Noon: does not burn in perpetual noon sunlight. */
    public static class GlintHunter extends Stray {
        public GlintHunter(EntityType<? extends Stray> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createLongNoonAttributes() {
            return Stray.createAttributes()
                    .add(Attributes.MAX_HEALTH, 56.0)
                    .add(Attributes.MOVEMENT_SPEED, 0.30)
                    .add(Attributes.ATTACK_DAMAGE, 8.0)
                    .add(Attributes.ARMOR, 6.0);
        }

        @Override
        protected boolean isSunBurnTick() {
            return false;
        }
    }

    /** Base raider of the Long Noon: drawn to mirrors and beam sinks in solar bases. */
    public static class MirrorRaider extends Vex {
        public MirrorRaider(EntityType<? extends Vex> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createLongNoonAttributes() {
            return Vex.createAttributes()
                    .add(Attributes.MAX_HEALTH, 44.0)
                    .add(Attributes.ATTACK_DAMAGE, 8.0)
                    .add(Attributes.FOLLOW_RANGE, 48.0)
                    .add(Attributes.ARMOR, 4.0);
        }
    }

    /** Farmable lava-walking slag grazer of the Glassmelt: fire-immune, yields Pyrrhium Dust. */
    public static class Slagshell extends Strider {
        public Slagshell(EntityType<? extends Strider> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createGlassmeltAttributes() {
            return Strider.createAttributes()
                    .add(Attributes.MAX_HEALTH, 36.0)
                    .add(Attributes.ARMOR, 6.0);
        }
    }

    /** Molten leaping hunter of the Glassmelt: thrives in kiln basins and drops Pyrrhium Dust. */
    public static class KilnStalker extends MagmaCube {
        public KilnStalker(EntityType<? extends MagmaCube> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createGlassmeltAttributes() {
            return MagmaCube.createAttributes()
                    .add(Attributes.MAX_HEALTH, 56.0)
                    .add(Attributes.ATTACK_DAMAGE, 8.0)
                    .add(Attributes.ARMOR, 6.0);
        }
    }

    /** Base raider of the Glassmelt: drawn to cooled alcoves and water pipes in kiln bases. */
    public static class SlagRaider extends WitherSkeleton {
        public SlagRaider(EntityType<? extends WitherSkeleton> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createGlassmeltAttributes() {
            return Monster.createMonsterAttributes()
                    .add(Attributes.MAX_HEALTH, 62.0)
                    .add(Attributes.MOVEMENT_SPEED, 0.28)
                    .add(Attributes.ATTACK_DAMAGE, 9.0)
                    .add(Attributes.FOLLOW_RANGE, 48.0)
                    .add(Attributes.ARMOR, 8.0);
        }
    }

    /** Farmable clockwork pollinator of the Stillwork: yields Raw Tensium and Tensium Dust. */
    public static class BrassDrone extends Bee {
        public BrassDrone(EntityType<? extends Bee> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createStillworkAttributes() {
            return Bee.createAttributes()
                    .add(Attributes.MAX_HEALTH, 28.0)
                    .add(Attributes.ARMOR, 6.0);
        }
    }

    /** Rhythmic melee hunter of the Stillwork: pursues intruders at metronome pace. */
    public static class PendulumStalker extends Vindicator {
        public PendulumStalker(EntityType<? extends Vindicator> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createStillworkAttributes() {
            return Vindicator.createAttributes()
                    .add(Attributes.MAX_HEALTH, 58.0)
                    .add(Attributes.MOVEMENT_SPEED, 0.36)
                    .add(Attributes.ATTACK_DAMAGE, 9.0)
                    .add(Attributes.ARMOR, 6.0);
        }
    }

    /** Base raider of the Stillwork: drawn to spinning shafts and clockwork lines. */
    public static class GearRaider extends Pillager {
        public GearRaider(EntityType<? extends Pillager> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createStillworkAttributes() {
            return Pillager.createAttributes()
                    .add(Attributes.MAX_HEALTH, 52.0)
                    .add(Attributes.ATTACK_DAMAGE, 8.0)
                    .add(Attributes.FOLLOW_RANGE, 48.0)
                    .add(Attributes.ARMOR, 6.0);
        }
    }
}
