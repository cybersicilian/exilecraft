package com.cybersicilian.exile_legends.seep;

import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Wet ground (Living world idea 11): {@code exile_legends:wet_stone}, placed in a band by the ore data pack
 * (datapacks/exile-ores, row "wet_stone" in gen_ores.py), and {@code exile_legends:seep}, what wet stone becomes when
 * the block beside it is broken.
 */
public final class SeepInit {
    private SeepInit() {}

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileLegends.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileLegends.MOD_ID);

    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(1.5F, 6.0F).sound(SoundType.TUFF);
    }

    public static final DeferredBlock<Block> WET_STONE = BLOCKS.registerBlock("wet_stone", Block::new, stone());
    public static final DeferredBlock<SeepBlock> SEEP = BLOCKS.registerBlock("seep", SeepBlock::new, stone().randomTicks());
    public static final DeferredItem<BlockItem> WET_STONE_ITEM = ITEMS.registerSimpleBlockItem(WET_STONE);

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) e.accept(WET_STONE_ITEM.get());
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent e) -> broken(e));
    }

    /** Breaking any block beside wet stone opens it: that wet stone becomes a seep. Mining wet stone opens its wet neighbors. */
    private static void broken(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof Level level) || level.isClientSide) return;
        BlockPos pos = event.getPos();
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (level.getBlockState(n).is(WET_STONE.get())) {
                level.setBlock(n, SEEP.get().defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }
}
