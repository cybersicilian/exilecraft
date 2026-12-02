package com.cybersicilian.exile_legends.dead;

import com.cybersicilian.exile_commons.town.MoodModifiers;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The dead matter (Living world, idea 4): coffins, headstones, shades, and the hooks that grieve and bury. */
public final class DeadInit {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileLegends.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileLegends.MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ExileLegends.MOD_ID);

    public static final DeferredBlock<CoffinBlock> COFFIN = BLOCKS.registerBlock("coffin", CoffinBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(2.0F, 6.0F).sound(SoundType.WOOD)
                    .noOcclusion().noLootTable());
    public static final DeferredBlock<HeadstoneBlock> HEADSTONE = BLOCKS.registerBlock("headstone", HeadstoneBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0F, 6.0F).sound(SoundType.STONE)
                    .requiresCorrectToolForDrops().noOcclusion());

    public static final DeferredItem<BlockItem> COFFIN_ITEM = ITEMS.registerSimpleBlockItem(COFFIN,
            new Item.Properties().stacksTo(16));
    public static final DeferredItem<BlockItem> HEADSTONE_ITEM = ITEMS.registerSimpleBlockItem(HEADSTONE);

    public static final Supplier<BlockEntityType<CoffinBlockEntity>> COFFIN_ENTITY = BLOCK_ENTITIES.register("coffin",
            () -> BlockEntityType.Builder.of(CoffinBlockEntity::new, COFFIN.get()).build(null));
    public static final Supplier<BlockEntityType<HeadstoneBlockEntity>> HEADSTONE_ENTITY = BLOCK_ENTITIES.register("headstone",
            () -> BlockEntityType.Builder.of(HeadstoneBlockEntity::new, HEADSTONE.get()).build(null));

    public static final DeferredHolder<EntityType<?>, EntityType<ShadeEntity>> SHADE = ENTITIES.register("shade",
            () -> EntityType.Builder.<ShadeEntity>of(ShadeEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build(ExileLegends.MOD_ID + ":shade"));

    private DeadInit() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(SHADE.get(), ShadeEntity.createAttributes().build()));
        modBus.addListener(DeadInit::creativeTab);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            modBus.addListener(com.cybersicilian.exile_legends.dead.client.ShadeRenderer::register);
            modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e) ->
                    e.registerBlockEntityRenderer(HEADSTONE_ENTITY.get(), com.cybersicilian.exile_legends.memorial.client.CarvedTextRenderer::new));
        }

        TownEvents.register(DeadHooks.INSTANCE);
        com.cybersicilian.exile_commons.world.Risen.listen(DeadHooks.INSTANCE);
        MoodModifiers.register(DeadHooks::moodOffset);
        NeoForge.EVENT_BUS.addListener(DeadHooks::onServerTick);
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            e.accept(COFFIN_ITEM.get());
            e.accept(HEADSTONE_ITEM.get());
        }
    }
}
