package com.cybersicilian.exile_legends.storied;

import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.storied.client.StoriedClient;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Storied items (Living world tab, idea 2): the story component, the display case, the naming lists, the hooks. */
public final class StoriedInit {
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileLegends.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileLegends.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileLegends.MOD_ID);

    /** {@code exile_legends:story}: maker, made-day, notable kills, wielders, earned name. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Story>> STORY =
            COMPONENTS.registerComponentType("story",
                    b -> b.persistent(StoryCodecs.STORY).networkSynchronized(StoryCodecs.STREAM));

    public static final DeferredBlock<DisplayCaseBlock> DISPLAY_CASE = BLOCKS.registerBlock("display_case",
            DisplayCaseBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F)
                    .sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> DISPLAY_CASE_ITEM = ITEMS.registerSimpleBlockItem(DISPLAY_CASE);
    public static final Supplier<BlockEntityType<DisplayCaseBlockEntity>> DISPLAY_CASE_ENTITY =
            BLOCK_ENTITIES.register("display_case",
                    () -> BlockEntityType.Builder.of(DisplayCaseBlockEntity::new, DISPLAY_CASE.get()).build(null));

    private StoriedInit() {}

    public static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(DISPLAY_CASE_ITEM.get());
        });
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(StoriedNames.INSTANCE));
        NeoForge.EVENT_BUS.register(StoriedEvents.class);
        if (FMLEnvironment.dist == Dist.CLIENT) StoriedClient.init(modBus);
    }
}
