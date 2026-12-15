package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Landfall fauna (docs/plans/mob-rosters.md, wave 1; #3469): the Act 0 mobs of our own that the wild fauna
 * ({@link WildFauna}) left owed, seven forms in five families, each a {@link WildBeast} with one verb.
 * <ul>
 *   <li><b>Tide scuttlers</b> ({@link ScuttlerEntity}): the Shellpicker snatches goods left lying and runs for the
 *   sea; the Mudback lies buried and heaves up underfoot.</li>
 *   <li><b>Ember moths</b> ({@link MothEntity}): the Cindermoth beats out a fire; the Duskwing dives only at someone
 *   standing in the dark.</li>
 *   <li><b>Knocker</b> ({@link KnockerEntity}): raps three times, then a loose stone drops from the cave roof.</li>
 *   <li><b>Gleaner</b> ({@link GleanerEntity}): a daytime flock that comes for ripening crops, not for you.</li>
 *   <li><b>Gloamhound</b> ({@link GloamhoundEntity}): the Wake's rare spawn; it stalks at the edge of the light and
 *   charges whoever runs or turns their back.</li>
 * </ul>
 * They spawn by the biome modifiers {@code exile_frontier:tide_scuttler_spawns}, {@code ember_moth_spawns},
 * {@code knocker_spawns}, {@code gleaner_spawns} and {@code gloamhound_spawns}. Written 2026-12-15, not compiled.
 */
public final class LandfallFauna {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** Ground a Mudback can lie under: sand, clay, mud and gravel. */
    public static final TagKey<Block> MUDBACK_GROUND = TagKey.create(Registries.BLOCK, ExileFrontier.id("mudback_ground"));
    /** Fires a Cindermoth beats out: a lit block here goes dark, a block with no lit state is knocked loose. */
    public static final TagKey<Block> MOTH_FIRES = TagKey.create(Registries.BLOCK, ExileFrontier.id("moth_fires"));
    /** Blocks that keep Gleaners off the crops within {@link GleanerGlean#SCARE} blocks. */
    public static final TagKey<Block> SCARES_GLEANERS = TagKey.create(Registries.BLOCK, ExileFrontier.id("scares_gleaners"));

    public static final DeferredHolder<EntityType<?>, EntityType<ScuttlerEntity>> SHELLPICKER =
            monster("shellpicker", ScuttlerEntity::new, 0.5F, 0.4F);
    public static final DeferredHolder<EntityType<?>, EntityType<ScuttlerEntity>> MUDBACK =
            monster("mudback", ScuttlerEntity::new, 1.4F, 0.8F);
    public static final DeferredHolder<EntityType<?>, EntityType<MothEntity>> CINDERMOTH =
            monster("cindermoth", MothEntity::new, 0.4F, 0.4F);
    public static final DeferredHolder<EntityType<?>, EntityType<MothEntity>> DUSKWING =
            monster("duskwing", MothEntity::new, 1.0F, 0.6F);
    public static final DeferredHolder<EntityType<?>, EntityType<KnockerEntity>> KNOCKER =
            monster("knocker", KnockerEntity::new, 0.6F, 1.2F);
    public static final DeferredHolder<EntityType<?>, EntityType<GleanerEntity>> GLEANER =
            monster("gleaner", GleanerEntity::new, 0.5F, 0.5F);
    public static final DeferredHolder<EntityType<?>, EntityType<GloamhoundEntity>> GLOAMHOUND =
            monster("gloamhound", GloamhoundEntity::new, 1.2F, 1.3F);

    private LandfallFauna() {
    }

    private static <T extends Mob> DeferredHolder<EntityType<?>, EntityType<T>> monster(String id, EntityType.EntityFactory<T> factory,
            float width, float height) {
        return ENTITIES.register(id, () -> EntityType.Builder.of(factory, MobCategory.MONSTER)
                .sized(width, height).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":" + id));
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(LandfallFauna::attributes);
        modBus.addListener(LandfallFauna::placements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(SHELLPICKER.get(), ScuttlerEntity.shellpicker().build());
        event.put(MUDBACK.get(), ScuttlerEntity.mudback().build());
        event.put(CINDERMOTH.get(), MothEntity.cindermoth().build());
        event.put(DUSKWING.get(), MothEntity.duskwing().build());
        event.put(KNOCKER.get(), KnockerEntity.knocker().build());
        event.put(GLEANER.get(), GleanerEntity.gleaner().build());
        event.put(GLOAMHOUND.get(), GloamhoundEntity.gloamhound().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        place(event, SHELLPICKER.get(), LandfallFauna::anyLight);
        place(event, MUDBACK.get(), LandfallFauna::onSoftGround);
        place(event, CINDERMOTH.get(), Monster::checkMonsterSpawnRules);
        place(event, DUSKWING.get(), Monster::checkMonsterSpawnRules);
        place(event, KNOCKER.get(), LandfallFauna::underStone);
        place(event, GLEANER.get(), LandfallFauna::byDay);
        place(event, GLOAMHOUND.get(), LandfallFauna::openNight);
    }

    /** Shellpickers work the shore by day and night alike. */
    static boolean anyLight(EntityType<? extends Monster> type, ServerLevelAccessor level, MobSpawnType why, BlockPos pos,
            RandomSource random) {
        return Monster.checkAnyLightMonsterSpawnRules(type, level, why, pos, random);
    }

    /** A Mudback comes only where it can lie under: sand, clay, mud or gravel, in any light. */
    static boolean onSoftGround(EntityType<? extends Monster> type, ServerLevelAccessor level, MobSpawnType why, BlockPos pos,
            RandomSource random) {
        return level.getBlockState(pos.below()).is(MUDBACK_GROUND)
                && Monster.checkAnyLightMonsterSpawnRules(type, level, why, pos, random);
    }

    /** A Knocker keeps to caves: in the dark, on stone, with no sky over it. */
    static boolean underStone(EntityType<? extends Monster> type, ServerLevelAccessor level, MobSpawnType why, BlockPos pos,
            RandomSource random) {
        return !level.canSeeSky(pos) && level.getBlockState(pos.below()).is(BlockTags.BASE_STONE_OVERWORLD)
                && Monster.checkMonsterSpawnRules(type, level, why, pos, random);
    }

    /** Gleaners come by day, in the open. */
    static boolean byDay(EntityType<? extends Monster> type, ServerLevelAccessor level, MobSpawnType why, BlockPos pos,
            RandomSource random) {
        return level.canSeeSky(pos) && level.getBrightness(LightLayer.SKY, pos) > 11 && level.getLevel().isDay()
                && Monster.checkAnyLightMonsterSpawnRules(type, level, why, pos, random);
    }

    /** The Gloamhound walks the open ground at night, never under a roof. */
    static boolean openNight(EntityType<? extends Monster> type, ServerLevelAccessor level, MobSpawnType why, BlockPos pos,
            RandomSource random) {
        return level.canSeeSky(pos) && Monster.checkMonsterSpawnRules(type, level, why, pos, random);
    }

    private static <T extends Monster> void place(RegisterSpawnPlacementsEvent event, EntityType<T> type,
            SpawnPlacements.SpawnPredicate<T> rule) {
        event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rule,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
