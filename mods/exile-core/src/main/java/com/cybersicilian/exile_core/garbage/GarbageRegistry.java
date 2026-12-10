package com.cybersicilian.exile_core.garbage;

import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Garbage and tailings as placeable heaps (a placeable block never goes in a chest, and the room scanner can see it),
 * and the landfills that take them (design bible: Garbage), up to the Act 10 Nullium bin that unmakes them (#1077).
 * {@code PollutionRegistry.init} calls {@link #init}.
 */
public final class GarbageRegistry {
    private GarbageRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    /** Heaps rats go for and rooms lose score over; Exile Legends' own {@code #exile_legends:garbage} includes it. */
    public static final TagKey<Block> GARBAGE_TAG = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "garbage"));
    /** Tailings heaps: the hook for the soil system (they will poison the ground around them). */
    public static final TagKey<Block> TAILINGS_TAG = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tailings"));
    /** Items a landfill takes: garbage heaps and rot. */
    public static final TagKey<Item> GARBAGE_ITEMS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "garbage"));
    /** Items only a lined landfill takes. */
    public static final TagKey<Item> TAILINGS_ITEMS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tailings"));

    private static BlockBehaviour.Properties heap(MapColor color, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(0.4f).sound(sound).noCollission().noOcclusion()
                .pushReaction(PushReaction.DESTROY);
    }

    private static BlockBehaviour.Properties pit() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(1.0f).sound(SoundType.GRAVEL).noOcclusion();
    }

    public static final DeferredBlock<HeapBlock> GARBAGE = BLOCKS.registerBlock("garbage", HeapBlock::new, heap(MapColor.COLOR_BROWN, SoundType.SLIME_BLOCK));
    public static final DeferredItem<BlockItem> GARBAGE_ITEM = ITEMS.registerSimpleBlockItem(GARBAGE);
    public static final DeferredBlock<HeapBlock> TAILINGS = BLOCKS.registerBlock("tailings", HeapBlock::new, heap(MapColor.STONE, SoundType.GRAVEL));
    public static final DeferredItem<BlockItem> TAILINGS_ITEM = ITEMS.registerSimpleBlockItem(TAILINGS);
    public static final DeferredBlock<LandfillBlock> LANDFILL = BLOCKS.registerBlock("landfill", LandfillBlock::new, pit());
    public static final DeferredItem<BlockItem> LANDFILL_ITEM = ITEMS.registerSimpleBlockItem(LANDFILL);
    public static final DeferredBlock<LandfillBlock> LINED_LANDFILL = BLOCKS.registerBlock("lined_landfill", LandfillBlock::new,
            pit().mapColor(MapColor.TERRACOTTA_BLACK).sound(SoundType.STONE));
    public static final DeferredItem<BlockItem> LINED_LANDFILL_ITEM = ITEMS.registerSimpleBlockItem(LINED_LANDFILL);
    /** Act 10's sink (#1077): a lined landfill bound in Nullium; its sink row unmakes what it takes, so it never fills. */
    public static final DeferredBlock<LandfillBlock> NULLIUM_BIN = BLOCKS.registerBlock("nullium_bin", LandfillBlock::new,
            pit().mapColor(MapColor.COLOR_BLACK).strength(3.0f).sound(SoundType.NETHERITE_BLOCK));
    public static final DeferredItem<BlockItem> NULLIUM_BIN_ITEM = ITEMS.registerSimpleBlockItem(NULLIUM_BIN);

    public static final Supplier<BlockEntityType<LandfillBlockEntity>> LANDFILL_BE = BLOCK_ENTITIES.register("landfill",
            () -> BlockEntityType.Builder.of(LandfillBlockEntity::new, LANDFILL.get(), LINED_LANDFILL.get(),
                    NULLIUM_BIN.get()).build(null));

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent e) ->
                e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, LANDFILL_BE.get(), (be, side) -> be.handler()));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                e.accept(LANDFILL_ITEM);
                e.accept(LINED_LANDFILL_ITEM);
                e.accept(NULLIUM_BIN_ITEM);
            }
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                e.accept(GARBAGE_ITEM);
                e.accept(TAILINGS_ITEM);
            }
        });
        NeoForge.EVENT_BUS.register(new GarbageEvents());
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(GarbageTable.INSTANCE));
    }
}
