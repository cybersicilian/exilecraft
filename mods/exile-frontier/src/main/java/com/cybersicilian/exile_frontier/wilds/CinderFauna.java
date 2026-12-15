package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Cinder court (docs/plans/mob-rosters.md, wave 4): the salamanders of the fire, four forms for Act 5 and the
 * Nether, each a {@link RingBeast} with one verb, held to the plan's "Mobs feel like Minecraft" rules. All four are
 * fire immune and are hurt by water as a vanilla blaze is.
 * <ul>
 *   <li><b>Emberling</b> ({@link EmberlingEntity}): sets alight whatever it dies on.</li>
 *   <li><b>Soot Chanter</b> ({@link SootChanterEntity}): its chant stokes the monsters near it.</li>
 *   <li><b>Scoria Back</b> ({@link ScoriaBackEntity}): turns its shell and vents a cone of heat that lingers.</li>
 *   <li><b>Fire Eater</b> ({@link FireEaterEntity}): the Nether's rare spawn; it eats the fires near it and heals.</li>
 * </ul>
 * They spawn by the biome modifier {@code exile_frontier:cinder_court_spawns}, in any light, as the Nether's own
 * monsters do. Written 2026-12-15, not compiled.
 */
public final class CinderFauna {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** Ground that takes an Emberling's fire though it does not burn itself: netherrack, magma, soul sand. */
    public static final TagKey<Block> EMBERLING_KINDLING = TagKey.create(Registries.BLOCK, ExileFrontier.id("emberling_kindling"));

    public static final DeferredHolder<EntityType<?>, EntityType<EmberlingEntity>> EMBERLING =
            monster("emberling", EmberlingEntity::new, 0.4F, 0.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<SootChanterEntity>> SOOT_CHANTER =
            monster("soot_chanter", SootChanterEntity::new, 0.7F, 0.6F);
    public static final DeferredHolder<EntityType<?>, EntityType<ScoriaBackEntity>> SCORIA_BACK =
            monster("scoria_back", ScoriaBackEntity::new, 1.3F, 1.4F);
    public static final DeferredHolder<EntityType<?>, EntityType<FireEaterEntity>> FIRE_EATER =
            monster("fire_eater", FireEaterEntity::new, 1.4F, 1.0F);

    private CinderFauna() {
    }

    private static <T extends Mob> DeferredHolder<EntityType<?>, EntityType<T>> monster(String id, EntityType.EntityFactory<T> factory,
            float width, float height) {
        return ENTITIES.register(id, () -> EntityType.Builder.of(factory, MobCategory.MONSTER)
                .sized(width, height).fireImmune().clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":" + id));
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(CinderFauna::attributes);
        modBus.addListener(CinderFauna::placements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(EMBERLING.get(), EmberlingEntity.emberling().build());
        event.put(SOOT_CHANTER.get(), SootChanterEntity.sootChanter().build());
        event.put(SCORIA_BACK.get(), ScoriaBackEntity.scoriaBack().build());
        event.put(FIRE_EATER.get(), FireEaterEntity.fireEater().build());
    }

    /** The Nether has no sky and no dark to wait for: the court comes on any ground, in any light. */
    private static void placements(RegisterSpawnPlacementsEvent event) {
        place(event, EMBERLING.get());
        place(event, SOOT_CHANTER.get());
        place(event, SCORIA_BACK.get());
        place(event, FIRE_EATER.get());
    }

    private static <T extends Monster> void place(RegisterSpawnPlacementsEvent event, EntityType<T> type) {
        SpawnPlacements.SpawnPredicate<T> rule = Monster::checkAnyLightMonsterSpawnRules;
        event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rule,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    /** Whether a blow was a cold one: a snowball, or a splash bottle of plain water. Both put a salamander's fire out. */
    static boolean cooled(DamageSource source) {
        Entity by = source.getDirectEntity();
        return by instanceof Snowball || by instanceof ThrownPotion potion
                && potion.getItem().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER);
    }
}
