package com.cybersicilian.terramity.entity;

import com.cybersicilian.terramity.Terramity;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The port's entity types, their attributes and spawn rules. tools/keep.json "entities" lists the same ids. */
public final class PortEntities {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Terramity.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<FairyEntity>> PINK_FAIRY = fairy(FairyEntity.Colour.pink);
    public static final DeferredHolder<EntityType<?>, EntityType<FairyEntity>> BLUE_FAIRY = fairy(FairyEntity.Colour.blue);
    public static final DeferredHolder<EntityType<?>, EntityType<FairyEntity>> GREEN_FAIRY = fairy(FairyEntity.Colour.green);

    public static final List<DeferredHolder<EntityType<?>, EntityType<FairyEntity>>> FAIRIES =
            List.of(PINK_FAIRY, BLUE_FAIRY, GREEN_FAIRY);

    private PortEntities() {
    }

    private static DeferredHolder<EntityType<?>, EntityType<FairyEntity>> fairy(FairyEntity.Colour colour) {
        String id = colour.name() + "_fairy";
        return TYPES.register(id, () -> EntityType.Builder.<FairyEntity>of((t, level) -> new FairyEntity(t, level, colour),
                        MobCategory.AMBIENT)
                .sized(0.6F, 0.6F).clientTrackingRange(4).updateInterval(3)
                .build(id));
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        modBus.addListener(PortEntities::attributes);
        modBus.addListener(PortEntities::spawnPlacements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        FAIRIES.forEach(t -> event.put(t.get(), FairyEntity.attributes().build()));
    }

    private static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        FAIRIES.forEach(t -> event.register(t.get(), SpawnPlacementTypes.NO_RESTRICTIONS,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, FairyEntity::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE));
    }
}
