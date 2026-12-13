package com.cybersicilian.exile_frontier.boss.archon;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Archon's own registers (docs/bosses/22-archon.md § Drops, § Adds; #3223, #3112, #3454): the key and the
 * Wakesteel he drops and his Spent Iterations. His entity and its pattern stay in the Frontier's main registry, where slice 1 put them;
 * {@code ExileFrontier} calls {@link #register}.
 */
public final class ArchonRegistry {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);

    /** The Archon's Key, one per world, on his first fall: used on a Wake Hall pod it sets the pods to the Recurrence. */
    public static final DeferredItem<ArchonKeyItem> ARCHON_KEY = ITEMS.registerItem("archon_key", ArchonKeyItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    /** Wakesteel, the metal of the twelfth pod's shell: 6 on his first fall, 3 after. Exile Tinkers makes it a head
     * material ({@code exile_tinkers:wakesteel}, the Put Back trait) (#3454). */
    public static final DeferredItem<Item> WAKESTEEL_INGOT = ITEMS.registerSimpleItem("wakesteel_ingot",
            new Item.Properties().rarity(Rarity.RARE).fireResistant());

    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    /** A Spent Iteration: the frost shape a wall pod lets out when its vent ends (phases 2 and 3). */
    public static final DeferredHolder<EntityType<?>, EntityType<SpentIterationEntity>> SPENT_ITERATION =
            ENTITIES.register("spent_iteration", () -> EntityType.Builder.<SpentIterationEntity>of(
                    SpentIterationEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 2.1F).fireImmune().clientTrackingRange(10)
                    .build(ExileFrontier.MOD_ID + ":spent_iteration"));

    private ArchonRegistry() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(ArchonRegistry::tab);
        modBus.addListener(ArchonRegistry::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(SPENT_ITERATION.get(), SpentIterationEntity.createAttributes().build());
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(ARCHON_KEY.get());
        event.accept(WAKESTEEL_INGOT.get());
    }
}
