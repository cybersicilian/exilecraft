package com.cybersicilian.exile_tinkers.artefact.summon;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Phantom;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Separate registered types carry the appearance over spawn packets, reloads and late tracking. */
public final class Summons {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileTinkers.MODID);
    public static final DeferredHolder<EntityType<?>, EntityType<Phantom>> WYRMLING = TYPES.register("wyrmling",
            () -> EntityType.Builder.of(Phantom::new, MobCategory.MONSTER).sized(0.9F, 0.5F)
                    .clientTrackingRange(8).build("wyrmling"));
    public static final DeferredHolder<EntityType<?>, EntityType<Endermite>> BEAD_SERPENT = TYPES.register("bead_serpent",
            () -> EntityType.Builder.of(Endermite::new, MobCategory.MONSTER).sized(0.4F, 0.3F)
                    .clientTrackingRange(8).build("bead_serpent"));

    private Summons() {}

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener(Summons::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(WYRMLING.get(), Monster.createMonsterAttributes().build());
        event.put(BEAD_SERPENT.get(), Endermite.createAttributes().build());
    }
}
