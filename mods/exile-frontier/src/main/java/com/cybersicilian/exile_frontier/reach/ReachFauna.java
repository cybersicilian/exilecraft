package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Stray;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Reaches' three-mob rosters (#3299, #3300; docs/progression/acts/act-10-reaches.md § The lean card):
 * one creature worth catching/farming, one hunter, and one base raider per Reach, built cleanly on existing rigs.
 */
public final class ReachFauna {
    static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    // Strikefields (#3299)
    public static final DeferredHolder<EntityType<?>, EntityType<CoilGrazer>> COIL_GRAZER =
            ENTITIES.register("coil_grazer", () -> EntityType.Builder.of(CoilGrazer::new, MobCategory.CREATURE)
                    .sized(0.9F, 1.3F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":coil_grazer"));

    public static final DeferredHolder<EntityType<?>, EntityType<ArcStalker>> ARC_STALKER =
            ENTITIES.register("arc_stalker", () -> EntityType.Builder.of(ArcStalker::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.77F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":arc_stalker"));

    public static final DeferredHolder<EntityType<?>, EntityType<SpireRaider>> SPIRE_RAIDER =
            ENTITIES.register("spire_raider", () -> EntityType.Builder.of(SpireRaider::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":spire_raider"));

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
        e.put(PRISM_GRAZER.get(), PrismGrazer.createLongNoonAttributes().build());
        e.put(GLINT_HUNTER.get(), GlintHunter.createLongNoonAttributes().build());
        e.put(MIRROR_RAIDER.get(), MirrorRaider.createLongNoonAttributes().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent e) {
        e.register(COIL_GRAZER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, rng) -> level.getBlockState(pos.below()).isSolid(),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(ARC_STALKER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(SPIRE_RAIDER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(PRISM_GRAZER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, rng) -> level.getBlockState(pos.below()).isSolid(),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(GLINT_HUNTER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(MIRROR_RAIDER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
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
}
