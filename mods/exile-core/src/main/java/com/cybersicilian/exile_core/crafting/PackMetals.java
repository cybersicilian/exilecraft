package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The pack's own metals that no boss mod or tech mod makes, registered by Exile Core beside its materials table
 * ({@code exile_core/exile/materials/materials.json}; Ian on #934). Each is registered under {@code #c:ingots/<id>},
 * {@code #c:nuggets/<id>}, and {@code #c:storage_blocks/<id>} (#3364): its recipe is data, and Exile Tinkers turns it into a Tinkers material.
 */
public final class PackMetals {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    /**
     * Verdigris alloy (Act 3): copper mixed with verdigris in a heated Create mixer, the verdigris scraped off the
     * Mossback Engine or crushed from the Verdigris Wilds' patina copper. Its Tinkers trait is Sunfed.
     */
    public static final DeferredItem<Item> VERDIGRIS_ALLOY_INGOT = ITEMS.registerSimpleItem("verdigris_alloy_ingot");
    public static final DeferredItem<Item> VERDIGRIS_ALLOY_NUGGET = ITEMS.registerSimpleItem("verdigris_alloy_nugget");
    public static final DeferredBlock<Block> VERDIGRIS_ALLOY_BLOCK = BLOCKS.registerSimpleBlock("verdigris_alloy_block",
            BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK));
    public static final DeferredItem<BlockItem> VERDIGRIS_ALLOY_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(VERDIGRIS_ALLOY_BLOCK);

    /** Starsteel storage block (Act 7, #3364): compacted from nine starsteel ingots or basin-cast from 810 mB. */
    public static final DeferredBlock<Block> STARSTEEL_BLOCK = BLOCKS.registerSimpleBlock("starsteel_block",
            BlockBehaviour.Properties.ofFullCopy(Blocks.NETHERITE_BLOCK));
    public static final DeferredItem<BlockItem> STARSTEEL_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(STARSTEEL_BLOCK);

    private PackMetals() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                for (DeferredItem<Item> item : List.of(VERDIGRIS_ALLOY_INGOT, VERDIGRIS_ALLOY_NUGGET)) e.accept(item.get());
            } else if (e.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
                for (DeferredItem<BlockItem> block : List.of(VERDIGRIS_ALLOY_BLOCK_ITEM, STARSTEEL_BLOCK_ITEM)) e.accept(block.get());
            }
        });
    }
}
