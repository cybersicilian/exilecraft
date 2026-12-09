package com.cybersicilian.exile_frontier.galerider;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Gale-riders (#2702, docs/sky-life.md "Sky mobs", docs/invasions-and-defense.md Storm Night): the harpy role,
 * one mob with two homes. Its type, attributes and parts are kept here so the Frontier's main registry does not grow.
 * It has no biome spawn: {@link GaleRiderSpawns} brings it in thunderstorms near floating ground, and the Storm Night
 * invasion ({@code exile_legends:legends/invasions/storm_night.json}) brings it to towns.
 */
public final class GaleRiders {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<GaleRiderEntity>> GALE_RIDER = ENTITIES.register("gale_rider",
            () -> EntityType.Builder.<GaleRiderEntity>of(GaleRiderEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 0.8F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":gale_rider"));

    /** Its parts: the {@code body} never breaks; the {@code wings} break, and it can no longer climb high or stoop hard. */
    public static final String BODY = "body", WINGS = "wings";
    public static final BossParts.Spec PARTS = new BossParts.Spec(ExileFrontier.id("gale_rider"), 1.0F,
            List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(WINGS)),
            List.of(BossParts.Zone.breaks(BODY, 1.0F, 0.0F, 1.0F), BossParts.Zone.breaks(WINGS, 1.25F, 0.3F, 1.0F)),
            Blocks.LIGHT_GRAY_WOOL.defaultBlockState(), SoundEvents.WOOL_HIT, SoundEvents.WOOL_BREAK);

    private GaleRiders() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(GALE_RIDER.get(), GaleRiderEntity.attributes().build()));
        NeoForge.EVENT_BUS.addListener(GaleRiderSpawns::onServerTick);
    }
}
