package com.cybersicilian.exile_core.power;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The laser grid's two gem parts (#1516; docs/gemstones.md and material roles: ruby is the gain medium, sapphire the
 * beam window).
 *
 * <ul>
 *   <li>The <b>ruby rod</b>: every laser emitter's recipe takes one (the Enderic Laser's, between its silver mirrors).
 *       Cut from red corundum, found (Act 2) or grown on the superheated mixer (Act 7, #1527); the saw stands in for
 *       the lapidary wheel until #683 builds it.</li>
 *   <li><b>Sapphire glass</b> and its pane: blue or white corundum pressed hot into a window. They are the only glass
 *       in {@code #oritech:laser_passthrough} (the exile-progression datapack replaces the tag), so a beam crosses them
 *       unburnt into a sealed room and cuts ordinary glass. Everything else they stop as glass does; harder than
 *       glass (corundum is 9 on Mohs), and they drop themselves when broken.</li>
 * </ul>
 */
public final class LaserOptics {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    public static final DeferredBlock<TransparentBlock> SAPPHIRE_GLASS = BLOCKS.registerBlock("sapphire_glass",
            TransparentBlock::new, window(BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS)));
    public static final DeferredBlock<IronBarsBlock> SAPPHIRE_GLASS_PANE = BLOCKS.registerBlock("sapphire_glass_pane",
            IronBarsBlock::new, window(BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS_PANE)));
    public static final DeferredItem<BlockItem> SAPPHIRE_GLASS_ITEM = ITEMS.registerSimpleBlockItem(SAPPHIRE_GLASS);
    public static final DeferredItem<BlockItem> SAPPHIRE_GLASS_PANE_ITEM = ITEMS.registerSimpleBlockItem(SAPPHIRE_GLASS_PANE);
    public static final DeferredItem<Item> RUBY_ROD = ITEMS.registerSimpleItem("ruby_rod");

    private LaserOptics() {}

    /** Glass's own behaviour (see-through, no spawns, no suffocation), tougher: a sealed room's window holds. */
    private static BlockBehaviour.Properties window(BlockBehaviour.Properties glass) {
        return glass.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.0f, 9.0f);
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.COLORED_BLOCKS) {
                e.accept(SAPPHIRE_GLASS_ITEM);
                e.accept(SAPPHIRE_GLASS_PANE_ITEM);
            } else if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                e.accept(RUBY_ROD);
            }
        });
    }
}
