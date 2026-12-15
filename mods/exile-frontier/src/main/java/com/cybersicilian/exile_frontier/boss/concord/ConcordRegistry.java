package com.cybersicilian.exile_frontier.boss.concord;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.omen.BossOmenBlock;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Concord Engine's own registers (docs/bosses/25-concord-engine.md, #2074): the Concord (the coupling hardware
 * and the one bar; its three engines are the Leviathan's, the Foreman's and the Harrier's own types), the muster dais
 * that calls it and its spawn egg (its trophy is Exile Tinkers', {@code trophies/concord_engine}). {@code ExileFrontier} calls {@link #register};
 * {@code client/ConcordClient} draws it.
 */
public final class ConcordRegistry {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);

    /** Its box is the bedplate on the worm's collar; the reins and the perch are its part hitboxes ({@link ConcordRig#PARTS}). */
    public static final DeferredHolder<EntityType<?>, EntityType<ConcordEngineEntity>> CONCORD_ENGINE =
            ENTITIES.register("concord_engine", () -> EntityType.Builder.<ConcordEngineEntity>of(
                    ConcordEngineEntity::new, MobCategory.MONSTER)
                    .sized(4.0F, 1.5F).fireImmune().clientTrackingRange(20).build(ExileFrontier.MOD_ID + ":concord_engine"));

    /** The Muster Yard's dais: yard stone's rules, it never breaks or burns. It takes the three couplings. */
    public static final DeferredBlock<MusterDaisBlock> MUSTER_DAIS = BLOCKS.registerBlock("muster_dais",
            MusterDaisBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(-1.0F, 3600000.0F).sound(SoundType.NETHERITE_BLOCK).noLootTable());
    public static final DeferredItem<BlockItem> MUSTER_DAIS_ITEM = ITEMS.registerSimpleBlockItem(MUSTER_DAIS);

    public static final DeferredItem<Item> CONCORD_ENGINE_SPAWN_EGG = ITEMS.registerItem("concord_engine_spawn_egg",
            p -> new DeferredSpawnEggItem(CONCORD_ENGINE, 0x2a2f38, 0xd8dde6, p), new Item.Properties());

    private ConcordRegistry() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) ->
                e.put(CONCORD_ENGINE.get(), ConcordEngineEntity.createAttributes().build()));
        modBus.addListener(ConcordRegistry::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(CONCORD_ENGINE_SPAWN_EGG.get());
        event.accept(MUSTER_DAIS_ITEM.get());
        event.accept(BossOmenBlock.stack(CONCORD_ENGINE.get()));
    }
}
