package com.cybersicilian.exile_core.smelting;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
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
 * Smelting after the furnace (docs/progression/vanilla-rework.md, sections 1 and 2): the Blast Furnace hearth, and
 * the retired vanilla furnaces ({@link #RETIRED}, handled by {@code world.RetiredStations}). The kiln lives with pottery. ExileCore calls {@link #init}.
 */
public final class SmeltingRegistry {
    private SmeltingRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    /** What a blast furnace's shaft is walled with. */
    public static final TagKey<Block> BLAST_WALLS = blockTag("blast_furnace_walls");
    /** Vanilla furnaces that never light again: placed ones are decor and job sites. */
    public static final TagKey<Block> RETIRED = blockTag("retired_furnaces");
    /** What burns in a blast furnace (coke). */
    public static final TagKey<Item> BLAST_FUELS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "blast_furnace/fuels"));

    public static final DeferredBlock<BlastFurnaceBlock> BLAST_FURNACE = BLOCKS.registerBlock("blast_furnace",
            BlastFurnaceBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(3.5f)
                    .requiresCorrectToolForDrops().sound(SoundType.NETHER_BRICKS)
                    .lightLevel(s -> s.getValue(BlastFurnaceBlock.HEAT) * 4));
    public static final DeferredItem<BlockItem> BLAST_FURNACE_ITEM = ITEMS.registerSimpleBlockItem(BLAST_FURNACE);

    public static final Supplier<BlockEntityType<BlastFurnaceBlockEntity>> BLAST_FURNACE_BE = BLOCK_ENTITIES.register("blast_furnace",
            () -> BlockEntityType.Builder.of(BlastFurnaceBlockEntity::new, BLAST_FURNACE.get()).build(null));

    private static TagKey<Block> blockTag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    public static void init(IEventBus modBus) {
        ThermalRecipe.init(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent e) ->
                e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BLAST_FURNACE_BE.get(), (be, side) -> KeptStores.exposed(be,be.handler())));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.WORKSHOPS) e.accept(BLAST_FURNACE_ITEM);
        });
    }
}
