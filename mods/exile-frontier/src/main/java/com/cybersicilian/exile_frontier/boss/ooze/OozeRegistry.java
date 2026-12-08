package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Ooze Regent's slice-2 pieces (#2579), on registers of their own so the Frontier's main registry stays as it is:
 * its glob ({@link GelGlobProjectile}), its gel corks ({@link GelCorkEntity}), its film ({@link GelFilmBlock}) and the
 * Sounding Weight that raises it ({@link SoundingWeightItem}); and slice 3's Seep gel ({@link GelFillBlock}, #2650).
 * The Regent itself and its spawn egg stay in {@link FrontierRegistries}.
 */
public final class OozeRegistry {
    private OozeRegistry() {
    }

    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<GelGlobProjectile>> GEL_GLOB = ENTITIES.register("gel_glob",
            () -> EntityType.Builder.<GelGlobProjectile>of(GelGlobProjectile::new, MobCategory.MISC)
                    .sized(0.625F, 0.625F).clientTrackingRange(8).updateInterval(5).build(ExileFrontier.MOD_ID + ":gel_glob"));
    public static final DeferredHolder<EntityType<?>, EntityType<GelCorkEntity>> GEL_CORK = ENTITIES.register("gel_cork",
            () -> EntityType.Builder.<GelCorkEntity>of(GelCorkEntity::new, MobCategory.MONSTER)
                    .sized(0.75F, 0.5F).clientTrackingRange(8).build(ExileFrontier.MOD_ID + ":gel_cork"));

    /** The film: no collision, half speed, no drops; replaced by anything placed on it. */
    public static final DeferredBlock<GelFilmBlock> GEL_FILM = BLOCKS.registerBlock("regent_gel", GelFilmBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).noCollission().noOcclusion()
                    .speedFactor(GelFilmBlock.KEPT).instabreak().noLootTable().replaceable()
                    .sound(SoundType.HONEY_BLOCK).pushReaction(PushReaction.DESTROY));

    /** The Seep's gel (#2650): swum through as thick as honey, climbed out of; no collision, no drops. */
    public static final DeferredBlock<GelFillBlock> GEL_FILL = BLOCKS.registerBlock("regent_gel_fill", GelFillBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).noCollission().noOcclusion()
                    .strength(0.6F).noLootTable().sound(SoundType.HONEY_BLOCK).pushReaction(PushReaction.DESTROY)
                    .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false));

    public static final DeferredItem<SoundingWeightItem> SOUNDING_WEIGHT = ITEMS.registerItem("sounding_weight",
            SoundingWeightItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    /** A slime binding cured in the Regent's pool (#2732): set in a Tinkers tool, one more upgrade slot (cured_binding). */
    public static final DeferredItem<Item> CURED_BINDING = ITEMS.registerSimpleItem("cured_slime_binding",
            new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

    /** Its Dissonant drop (#2732): set in a melee weapon it gives Gummed (exile_tinkers:gummed), the pinning verb. */
    public static final DeferredItem<Item> CLOTTED_GEL = ITEMS.registerSimpleItem("clotted_gel",
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE));

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(OozeRegistry::attributes);
        modBus.addListener(OozeRegistry::tab);
        NeoForge.EVENT_BUS.addListener(OozeGround::onPlace);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(GEL_CORK.get(), GelCorkEntity.createAttributes().build());
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(SOUNDING_WEIGHT.get());
        event.accept(CURED_BINDING.get());
        event.accept(CLOTTED_GEL.get());
    }
}
