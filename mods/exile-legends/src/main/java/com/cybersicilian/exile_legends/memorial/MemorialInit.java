package com.cybersicilian.exile_legends.memorial;

import com.cybersicilian.exile_legends.ExileLegends;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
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
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Memorials (Living world tab, idea 1): the stone, the plaque, their block entity, the chisel, the carving component. */
public final class MemorialInit {
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileLegends.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileLegends.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileLegends.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Carving>> CARVING =
            COMPONENTS.registerComponentType("carving", b -> b.persistent(Carving.CODEC).networkSynchronized(Carving.STREAM));

    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0F, 6.0F)
                .sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion();
    }

    public static final DeferredBlock<MemorialBlock> MEMORIAL_STONE = BLOCKS.registerBlock("memorial_stone",
            p -> new MemorialBlock(false, p), stone());
    public static final DeferredBlock<MemorialBlock> MEMORIAL_PLAQUE = BLOCKS.registerBlock("memorial_plaque",
            p -> new MemorialBlock(true, p), stone().strength(1.5F, 6.0F));
    public static final Supplier<BlockEntityType<MemorialBlockEntity>> MEMORIAL_ENTITY =
            BLOCK_ENTITIES.register("memorial", () -> BlockEntityType.Builder.of(MemorialBlockEntity::new,
                    MEMORIAL_STONE.get(), MEMORIAL_PLAQUE.get()).build(null));

    public static final DeferredItem<BlockItem> MEMORIAL_STONE_ITEM = ITEMS.registerSimpleBlockItem(MEMORIAL_STONE);
    public static final DeferredItem<BlockItem> MEMORIAL_PLAQUE_ITEM = ITEMS.registerSimpleBlockItem(MEMORIAL_PLAQUE);
    public static final DeferredItem<CarvingChiselItem> CARVING_CHISEL = ITEMS.registerItem("carving_chisel",
            CarvingChiselItem::new, new Item.Properties().durability(64));

    private MemorialInit() {}

    public static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                e.accept(MEMORIAL_STONE_ITEM.get());
                e.accept(MEMORIAL_PLAQUE_ITEM.get());
            } else if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                e.accept(CARVING_CHISEL.get());
            }
        });
        if (FMLEnvironment.dist == Dist.CLIENT) {
            modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e) ->
                    e.registerBlockEntityRenderer(MEMORIAL_ENTITY.get(), com.cybersicilian.exile_legends.memorial.client.CarvedTextRenderer::new));
            NeoForge.EVENT_BUS.addListener((ItemTooltipEvent e) -> {
                Carving c = e.getItemStack().get(CARVING.get());
                if (c != null) {
                    e.getToolTip().add(Component.literal(c.text()).withStyle(ChatFormatting.GRAY));
                }
            });
        }
    }
}
