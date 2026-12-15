package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The canopy fauna (docs/plans/mob-rosters.md, wave 3, Act 3): the Stranglers of the jungle and the Coppermites of
 * the wired town, three forms, each a {@link RingBeast} with one verb, held to "Mobs feel like Minecraft".
 * <ul>
 *   <li><b>Strangler</b> ({@link StranglerEntity}): hangs as a vine and hoists whoever walks beneath it.</li>
 *   <li><b>Thorn Piper</b> ({@link ThornPiperEntity}): each dart slows more; the third makes you drop what you hold.</li>
 *   <li><b>Coppermite</b> ({@link CoppermiteEntity}): chews live wire, pops it loose and dies of the short.</li>
 * </ul>
 * Spawns are the biome modifiers {@code exile_frontier:strangler_spawns} and {@code coppermite_spawns}. Written
 * 2026-12-15, not compiled.
 */
public final class CanopyFauna {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** Wiring a Coppermite gnaws: redstone dust and the pack's wire tiles. */
    public static final TagKey<Block> COPPERMITE_GNAWS = TagKey.create(Registries.BLOCK, ExileFrontier.id("coppermite_gnaws"));

    public static final DeferredHolder<EntityType<?>, EntityType<StranglerEntity>> STRANGLER =
            monster("strangler", StranglerEntity::new, 0.6F, 2.0F);
    public static final DeferredHolder<EntityType<?>, EntityType<ThornPiperEntity>> THORN_PIPER =
            monster("thorn_piper", ThornPiperEntity::new, 0.6F, 1.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<CoppermiteEntity>> COPPERMITE =
            monster("coppermite", CoppermiteEntity::new, 0.4F, 0.3F);

    private CanopyFauna() {
    }

    private static <T extends Mob> DeferredHolder<EntityType<?>, EntityType<T>> monster(String id, EntityType.EntityFactory<T> factory,
            float width, float height) {
        return ENTITIES.register(id, () -> EntityType.Builder.of(factory, MobCategory.MONSTER)
                .sized(width, height).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":" + id));
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(CanopyFauna::attributes);
        modBus.addListener(CanopyFauna::placements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(STRANGLER.get(), StranglerEntity.strangler().build());
        event.put(THORN_PIPER.get(), ThornPiperEntity.thornPiper().build());
        event.put(COPPERMITE.get(), CoppermiteEntity.coppermite().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        place(event, STRANGLER.get(), CanopyFauna::underBough);
        place(event, THORN_PIPER.get(), LandfallFauna::anyLight);
        place(event, COPPERMITE.get(), CanopyFauna::byWire);
    }

    /** A Strangler comes in any light where something to hang from is {@link StranglerEntity#GAP} blocks or more overhead. */
    static boolean underBough(EntityType<? extends Monster> type, ServerLevelAccessor level, MobSpawnType why, BlockPos pos,
            RandomSource random) {
        return Monster.checkAnyLightMonsterSpawnRules(type, level, why, pos, random) && StranglerEntity.bough(level, pos) != null;
    }

    /** Coppermites come in the dark, and only where there is wiring to chew within {@link CoppermiteEntity#SEEK} blocks. */
    static boolean byWire(EntityType<? extends Monster> type, ServerLevelAccessor level, MobSpawnType why, BlockPos pos,
            RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, why, pos, random)
                && BlockPos.findClosestMatch(pos, CoppermiteEntity.SEEK, 2, at -> level.getBlockState(at).is(COPPERMITE_GNAWS)).isPresent();
    }

    private static <T extends Monster> void place(RegisterSpawnPlacementsEvent event, EntityType<T> type,
            SpawnPlacements.SpawnPredicate<T> rule) {
        event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rule,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
