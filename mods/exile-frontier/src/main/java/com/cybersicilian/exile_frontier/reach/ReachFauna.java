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
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Reaches' three-mob rosters (#3299; docs/progression/acts/act-10-reaches.md § The lean card):
 * one creature worth catching/farming, one hunter, and one base raider per Reach, built cleanly on existing rigs.
 *
 * <p>Strikefields roster:
 * <ul>
 *   <li>{@link CoilGrazer} ({@code exile_frontier:coil_grazer}): farmable copper-fleeced storm grazer.</li>
 *   <li>{@link ArcStalker} ({@code exile_frontier:arc_stalker}): swift storm hunter on the Breeze rig.</li>
 *   <li>{@link SpireRaider} ({@code exile_frontier:spire_raider}): capacitor/spire raider on the Blaze rig.</li>
 * </ul>
 */
public final class ReachFauna {
    static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<CoilGrazer>> COIL_GRAZER =
            ENTITIES.register("coil_grazer", () -> EntityType.Builder.of(CoilGrazer::new, MobCategory.CREATURE)
                    .sized(0.9F, 1.3F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":coil_grazer"));

    public static final DeferredHolder<EntityType<?>, EntityType<ArcStalker>> ARC_STALKER =
            ENTITIES.register("arc_stalker", () -> EntityType.Builder.of(ArcStalker::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.77F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":arc_stalker"));

    public static final DeferredHolder<EntityType<?>, EntityType<SpireRaider>> SPIRE_RAIDER =
            ENTITIES.register("spire_raider", () -> EntityType.Builder.of(SpireRaider::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":spire_raider"));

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
    }

    private static void placements(RegisterSpawnPlacementsEvent e) {
        e.register(COIL_GRAZER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, rng) -> level.getBlockState(pos.below()).isSolid(),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(ARC_STALKER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        e.register(SPIRE_RAIDER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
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
            // Insulated copper fleece absorbs sky bolts harmlessly and heals slightly.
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
}
