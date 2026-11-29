package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The reeve's asks (Living world, idea 9): the Notice Board and the daily reeve and asks. */
public final class ReeveInit {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileLegends.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);

    public static final DeferredBlock<NoticeBoardBlock> NOTICE_BOARD = BLOCKS.registerBlock("notice_board",
            NoticeBoardBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F)
                    .sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredItem<BlockItem> NOTICE_BOARD_ITEM = ITEMS.registerSimpleBlockItem(NOTICE_BOARD);

    private ReeveInit() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(ReeveInit::creativeTab);
        TownEvents.register(ReeveHooks.INSTANCE);
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(NOTICE_BOARD_ITEM.get());
    }
}
