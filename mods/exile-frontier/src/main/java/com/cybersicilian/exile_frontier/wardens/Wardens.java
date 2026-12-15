package com.cybersicilian.exile_frontier.wardens;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Artificer automata (#3486, #2487; Ian, 2026-12-13: automata are a Systema kingdom of their own): the wardens
 * the old order left standing in its halls, genus {@code Vigilator}, four forms for Acts 7 and 8, each a
 * {@link WardenEntity} with one verb. Built in the wild fauna's pattern ({@code wilds/WildFauna}); their types and
 * attributes are kept here so the Frontier's main registry does not grow.
 *
 * <p>They have no spawn rule. A warden stands cold where it is put and wakes by {@link WardenWakes}: a charged
 * Resonance cell taken near it, power reaching the floor under it, a blow, or a Winder's key. {@link #stand} puts a
 * cluster down for whatever builds an Artificer hall.
 */
public final class Wardens {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<WardenEntity>> WINDER = warden("winder", 0.5F, 0.7F);
    public static final DeferredHolder<EntityType<?>, EntityType<WardenEntity>> WATCHLAMP = warden("watchlamp", 0.8F, 2.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<WardenEntity>> USHER = warden("usher", 0.9F, 2.0F);
    public static final DeferredHolder<EntityType<?>, EntityType<WardenEntity>> DOORWARD = warden("doorward", 1.4F, 2.2F);

    private Wardens() {
    }

    /** Brass and glass: fire does not harm them. */
    private static DeferredHolder<EntityType<?>, EntityType<WardenEntity>> warden(String id, float width, float height) {
        return ENTITIES.register(id, () -> EntityType.Builder.<WardenEntity>of(WardenEntity::new, MobCategory.MONSTER)
                .fireImmune().sized(width, height).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":" + id));
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(Wardens::attributes);
        WardenWakes.listen();
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(WINDER.get(), WardenEntity.winderAttributes().build());
        event.put(WATCHLAMP.get(), WardenEntity.watchlampAttributes().build());
        event.put(USHER.get(), WardenEntity.usherAttributes().build());
        event.put(DOORWARD.get(), WardenEntity.doorwardAttributes().build());
    }

    /**
     * Stands a cold cluster round {@code centre}: an Usher on the centre, a Watchlamp three blocks east of it and two
     * Winders three blocks west, and with {@code door} a Doorward five blocks south (the Act 8 form). Each stands
     * where it is put, so the caller chooses clear floor. The wardens made, all cold.
     */
    public static List<WardenEntity> stand(ServerLevel level, BlockPos centre, boolean door) {
        List<WardenEntity> made = new ArrayList<>();
        put(made, USHER.get(), level, centre);
        put(made, WATCHLAMP.get(), level, centre.east(3));
        put(made, WINDER.get(), level, centre.west(3));
        put(made, WINDER.get(), level, centre.west(3).north(1));
        if (door) put(made, DOORWARD.get(), level, centre.south(5));
        return made;
    }

    private static void put(List<WardenEntity> made, EntityType<WardenEntity> type, ServerLevel level, BlockPos at) {
        WardenEntity warden = type.spawn(level, at, MobSpawnType.STRUCTURE);
        if (warden != null) made.add(warden);
    }
}
