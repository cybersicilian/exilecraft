package com.cybersicilian.exile_core.homecraft;

import com.cybersicilian.exile_core.lumber.LumberRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public final class Homecraft {
    private Homecraft() {}
    private static final List<DeferredItem<BlockItem>> ITEMS = new ArrayList<>();
    private static final List<DeferredBlock<ServingBlock>> STORES = new ArrayList<>();

    private static BlockBehaviour.Properties wood() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS).noOcclusion();
    }

    private static <B extends Block> DeferredBlock<B> piece(String name, java.util.function.Supplier<B> block) {
        var entry = LumberRegistry.BLOCKS.register(name, block);
        ITEMS.add(LumberRegistry.ITEMS.registerSimpleBlockItem(entry));
        return entry;
    }

    public static final DeferredBlock<Block> STRAW = piece("straw_mat",
            () -> new FloorMat(BlockBehaviour.Properties.ofFullCopy(Blocks.BROWN_CARPET)));
    public static final DeferredBlock<Block> BOUND = piece("drying_mat",
            () -> new FloorMat(BlockBehaviour.Properties.ofFullCopy(Blocks.RED_CARPET)));

    public static void addStores(List<Block> valid) {
        STORES.forEach(entry -> valid.add(entry.get()));
    }

    public static void init(IEventBus bus) {
        piece("wattle_window", () -> new AirWindow(false, wood()));
        piece("casement_window", () -> new AirWindow(true, wood()));
        piece("washstand", () -> new WashBlock(false, wood()));
        piece("plumbed_basin", () -> new WashBlock(true, wood()));
        for (ServingBlock.Kind kind : ServingBlock.Kind.values())
            STORES.add(piece(kind.getSerializedName(), () -> new ServingBlock(kind, wood())));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEMS.forEach(i -> e.accept(i.get()));
        });
    }

    private static final class FloorMat extends net.minecraft.world.level.block.CarpetBlock {
        FloorMat(Properties props) { super(props); }
    }

    public static int drying(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos at, boolean fire) {
        var state = level.getBlockState(at);
        if ((state.is(STRAW.get()) || state.is(BOUND.get())) && !level.canSeeSky(at))
            return state.is(BOUND.get()) ? 5 : (fire ? 3 : 2);
        return fire ? 3 : 1;
    }
}
