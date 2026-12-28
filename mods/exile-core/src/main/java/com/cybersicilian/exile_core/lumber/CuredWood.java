package com.cybersicilian.exile_core.lumber;

import static com.cybersicilian.exile_core.lumber.LumberRegistry.BLOCKS;
import static com.cybersicilian.exile_core.lumber.LumberRegistry.ITEMS;

import java.util.function.Supplier;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

/** A material, not a coating. Loot and the ordinary log-to-plank recipe keep the finish through rebuilding and sawing. */
public final class CuredWood {
    private CuredWood() {}

    public static final DeferredBlock<Block> LOG = piece("log", () -> new RotatedPillarBlock(copy(Blocks.STRIPPED_DARK_OAK_LOG)));
    public static final DeferredBlock<Block> PLANKS = piece("planks", () -> new Block(copy(Blocks.DARK_OAK_PLANKS)));
    public static final DeferredBlock<Block> STAIRS = piece("stairs",
            () -> new StairBlock(PLANKS.get().defaultBlockState(), copy(Blocks.DARK_OAK_STAIRS)));
    public static final DeferredBlock<Block> SLAB = piece("slab", () -> new SlabBlock(copy(Blocks.DARK_OAK_SLAB)));
    public static final DeferredBlock<Block> FENCE = piece("fence", () -> new FenceBlock(copy(Blocks.DARK_OAK_FENCE)));
    public static final DeferredBlock<Block> GATE = piece("fence_gate",
            () -> new FenceGateBlock(WoodType.DARK_OAK, copy(Blocks.DARK_OAK_FENCE_GATE)));
    public static final DeferredBlock<Block> DOOR = piece("door",
            () -> new DoorBlock(BlockSetType.DARK_OAK, copy(Blocks.DARK_OAK_DOOR)));
    public static final DeferredBlock<Block> HATCH = piece("trapdoor",
            () -> new TrapDoorBlock(BlockSetType.DARK_OAK, copy(Blocks.DARK_OAK_TRAPDOOR)));

    private static BlockBehaviour.Properties copy(Block base) { return BlockBehaviour.Properties.ofFullCopy(base); }

    private static DeferredBlock<Block> piece(String name, Supplier<Block> block) {
        DeferredBlock<Block> piece = BLOCKS.register("cured_" + name, block);
        ITEMS.registerSimpleBlockItem(piece);
        return piece;
    }

    static void init(IEventBus modBus) {
        // Curing prevents rot. Fire uses an identity table, so copying oak properties alone gives no burn odds.
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            FireBlock fire = (FireBlock) Blocks.FIRE;
            fire.setFlammable(LOG.get(), 5, 5);
            for (var piece : java.util.List.of(PLANKS, STAIRS, SLAB, FENCE, GATE, DOOR, HATCH)) {
                fire.setFlammable(piece.get(), 5, 20);
            }
        }));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.BUILDING_BLOCKS) return;
            for (var piece : java.util.List.of(LOG, PLANKS, STAIRS, SLAB, FENCE, GATE, DOOR, HATCH)) e.accept(piece.get());
        });
    }
}
