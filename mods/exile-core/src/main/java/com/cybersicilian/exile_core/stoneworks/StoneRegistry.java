package com.cybersicilian.exile_core.stoneworks;

import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The stone ladder's own pieces (docs/progression/processing-ladders.md § Stone, #2335): the chisel on the mason table
 * (no block of its own: {@link MasonTable}) and the crank stone saw. The rung after them is Create's mechanical saw on
 * the stonecutting recipes; the Act 4 stoneworks yard is {@link StoneYard}. ExileCore calls {@link #init}.
 */
public final class StoneRegistry {
    private StoneRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<CrankStoneSawBlock> CRANK_STONE_SAW = BLOCKS.registerBlock("crank_stone_saw",
            CrankStoneSawBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.5f)
                    .sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> CRANK_STONE_SAW_ITEM = ITEMS.registerSimpleBlockItem(CRANK_STONE_SAW);

    /**
     * A plain stone altar, the act-0 altar every faith can raise (#3211): before it only Goety's pedestals, the dark
     * altar and Alex's Caves' abyssal altar counted as altars, so no early chapel, shrine, mandir or kami shrine could
     * be built. Furniture category {@code altar}; no use of its own.
     */
    public static final DeferredBlock<net.minecraft.world.level.block.Block> SHRINE_ALTAR = BLOCKS.registerSimpleBlock("shrine_altar",
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0f, 6.0f).requiresCorrectToolForDrops()
                    .sound(SoundType.STONE).noOcclusion());
    public static final DeferredItem<BlockItem> SHRINE_ALTAR_ITEM = ITEMS.registerSimpleBlockItem(SHRINE_ALTAR);

    public static final Supplier<BlockEntityType<CrankStoneSawBlockEntity>> CRANK_STONE_SAW_BE = BLOCK_ENTITIES.register(
            "crank_stone_saw", () -> BlockEntityType.Builder.of(CrankStoneSawBlockEntity::new, CRANK_STONE_SAW.get()).build(null));

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MasonTable.init();
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
                CRANK_STONE_SAW_BE.get(), (saw, side) -> saw.access()));
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
                CRANK_STONE_SAW_BE.get(), (saw, side) -> saw.trough()));   // pipes fill the trough (#2681)
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(CRANK_STONE_SAW_ITEM);
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(SHRINE_ALTAR_ITEM);
        });
    }
}
