package com.cybersicilian.exile_frontier.ampeel;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registry, attributes, ocean spawn placement, and GameTest registration for {@code exile_frontier:amp_eel} (#3377).
 */
public final class AmpEels {
    static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<AmpEelEntity>> AMP_EEL = ENTITIES.register("amp_eel",
            () -> EntityType.Builder.of(AmpEelEntity::new, MobCategory.WATER_CREATURE)
                    .sized(0.9F, 0.5F).clientTrackingRange(8).build(ExileFrontier.MOD_ID + ":amp_eel"));

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    public static final DeferredItem<Item> ORGAN = ITEMS.registerSimpleItem("amp_eel_organ", new Item.Properties());

    private AmpEels() {}

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(AMP_EEL.get(), AmpEelEntity.attributes().build()));
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(AMP_EEL.get(),
                SpawnPlacementTypes.IN_WATER, Heightmap.Types.OCEAN_FLOOR, AmpEels::canSpawn,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(AmpEelGameTest.class));
    }

    public static boolean canSpawn(EntityType<AmpEelEntity> type, ServerLevelAccessor level, MobSpawnType reason,
                                   BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && level.getFluidState(pos).is(FluidTags.WATER);
    }
}
