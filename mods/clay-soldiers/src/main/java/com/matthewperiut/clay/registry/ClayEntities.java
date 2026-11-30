package com.matthewperiut.clay.registry;

import com.matthewperiut.clay.ClayMod;
import com.matthewperiut.clay.entity.horse.HorseDollEntity;
import com.matthewperiut.clay.entity.horse.HorseKind;
import com.matthewperiut.clay.entity.soldier.SoldierColour;
import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The soldier and horse entity types, one per colour and kind, with upstream's ids and sizes. */
public final class ClayEntities {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, ClayMod.MOD_ID);
    private static final float SOLDIER_WIDTH = 0.25F;
    private static final float SOLDIER_HEIGHT = 0.5F;
    private static final float HORSE_SIZE = 0.3F;

    public static final Map<SoldierColour, DeferredHolder<EntityType<?>, EntityType<SoldierDollEntity>>> SOLDIERS;
    public static final Map<HorseKind, DeferredHolder<EntityType<?>, EntityType<HorseDollEntity>>> HORSES;

    static {
        Map<SoldierColour, DeferredHolder<EntityType<?>, EntityType<SoldierDollEntity>>> soldiers = new EnumMap<>(SoldierColour.class);
        for (SoldierColour colour : SoldierColour.values()) {
            String path = colour.registryPath();
            soldiers.put(colour, TYPES.register(path, () -> EntityType.Builder.<SoldierDollEntity>of(
                            (type, level) -> new SoldierDollEntity(type, level, colour), MobCategory.CREATURE)
                    .sized(SOLDIER_WIDTH, SOLDIER_HEIGHT).build(ClayMod.id(path).toString())));
        }
        SOLDIERS = Collections.unmodifiableMap(soldiers);

        Map<HorseKind, DeferredHolder<EntityType<?>, EntityType<HorseDollEntity>>> horses = new EnumMap<>(HorseKind.class);
        for (HorseKind kind : HorseKind.values()) {
            String path = kind.registryPath();
            horses.put(kind, TYPES.register(path, () -> EntityType.Builder.<HorseDollEntity>of(HorseDollEntity::new, MobCategory.CREATURE)
                    .sized(HORSE_SIZE, HORSE_SIZE).build(ClayMod.id(path).toString())));
        }
        HORSES = Collections.unmodifiableMap(horses);
    }

    private ClayEntities() {
    }

    public static EntityType<SoldierDollEntity> soldier(SoldierColour colour) {
        return SOLDIERS.get(colour).get();
    }

    public static EntityType<HorseDollEntity> horse(HorseKind kind) {
        return HORSES.get(kind).get();
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        modBus.addListener(ClayEntities::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        SOLDIERS.values().forEach(type -> event.put(type.get(), SoldierDollEntity.createAttributes().build()));
        HORSES.values().forEach(type -> event.put(type.get(), HorseDollEntity.createAttributes().build()));
    }
}
