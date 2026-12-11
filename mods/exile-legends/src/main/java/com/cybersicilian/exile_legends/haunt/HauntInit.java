package com.cybersicilian.exile_legends.haunt;

import com.cybersicilian.exile_legends.ExileLegends;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registration for Haunts (#3240): the Haunt Lantern, its block entity, state component, omens and reload table. */
public final class HauntInit {
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileLegends.MOD_ID);
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileLegends.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileLegends.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LanternState>> LANTERN_STATE =
            COMPONENTS.registerComponentType("lantern_state",
                    b -> b.persistent(LanternState.CODEC).networkSynchronized(LanternState.STREAM));

    public static final DeferredBlock<HauntLanternBlock> HAUNT_LANTERN = BLOCKS.registerBlock("haunt_lantern",
            HauntLanternBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5F, 6.0F)
                    .sound(SoundType.LANTERN).requiresCorrectToolForDrops().noOcclusion()
                    .lightLevel(s -> s.getValue(HauntLanternBlock.LIT) ? 12 : 4));

    public static final Supplier<BlockEntityType<HauntLanternBlockEntity>> HAUNT_LANTERN_ENTITY =
            BLOCK_ENTITIES.register("haunt_lantern", () -> BlockEntityType.Builder.of(
                    HauntLanternBlockEntity::new, HAUNT_LANTERN.get()).build(null));

    public static final DeferredItem<BlockItem> HAUNT_LANTERN_ITEM =
            ITEMS.registerSimpleBlockItem(HAUNT_LANTERN, new Item.Properties().stacksTo(1));

    public static final DeferredItem<OmenItem> OMEN =
            ITEMS.registerItem("omen", OmenItem::new, new Item.Properties().stacksTo(16));

    private HauntInit() {}

    public static void init(IEventBus modBus) {
        COMPONENTS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);

        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                e.accept(HAUNT_LANTERN_ITEM.get());
            } else if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                e.accept(OMEN.get());
                for (OmenTable.OmenDef def : OmenTable.all()) {
                    e.accept(OmenItem.of(def));
                }
            }
        });

        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(OmenTable.INSTANCE));
        Haunts.init();

        if (FMLEnvironment.dist == Dist.CLIENT) {
            NeoForge.EVENT_BUS.addListener((ItemTooltipEvent e) -> {
                LanternState state = e.getItemStack().get(LANTERN_STATE.get());
                if (state == null || state.isEmpty()) return;
                if (state.depth() > 0) {
                    e.getToolTip().add(Component.translatable("tooltip.exile_legends.haunt_lantern.depth", state.depth())
                            .withStyle(ChatFormatting.AQUA));
                }
                for (String raw : state.omens()) {
                    ResourceLocation id = ResourceLocation.tryParse(raw);
                    if (id != null) {
                        e.getToolTip().add(Component.translatable("omen." + id.getNamespace() + "." + id.getPath())
                                .withStyle(ChatFormatting.GRAY));
                    }
                }
            });
        }
    }
}
