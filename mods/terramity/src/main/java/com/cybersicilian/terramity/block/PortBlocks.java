package com.cybersicilian.terramity.block;

import com.cybersicilian.terramity.Terramity;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Every block and block item of the port: the table's plain blocks, then the Java blocks of each slice. */
public final class PortBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Terramity.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Terramity.MOD_ID);

    /** Insertion order is creative-tab order. */
    public static final Map<String, DeferredItem<BlockItem>> BLOCK_ITEMS = new LinkedHashMap<>();
    private static final Map<String, DeferredBlock<Block>> BY_ID = new LinkedHashMap<>();

    private static final Map<String, SoundType> SOUNDS = Map.of(
            "stone", SoundType.STONE, "deepslate", SoundType.DEEPSLATE,
            "deepslate_bricks", SoundType.DEEPSLATE_BRICKS, "deepslate_tiles", SoundType.DEEPSLATE_TILES,
            "polished_deepslate", SoundType.POLISHED_DEEPSLATE, "moss", SoundType.MOSS, "glass", SoundType.GLASS,
            "metal", SoundType.METAL, "amethyst", SoundType.AMETHYST);

    private PortBlocks() {}

    public static void register(IEventBus modBus) {
        BlockTable.Table table = BlockTable.load();
        for (BlockTable.Row row : table.blocks()) {
            BlockTable.Preset preset = table.presetOf(row);
            block(row.id(), () -> build(row, properties(preset), preset));
        }
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
    }

    /** Registers a block and its item; slices call this for their Java blocks. */
    public static DeferredBlock<Block> block(String id, Supplier<? extends Block> factory) {
        DeferredBlock<Block> block = BLOCKS.register(id, factory);
        BY_ID.put(id, block);
        BLOCK_ITEMS.put(id, ITEMS.registerSimpleBlockItem(id, block, new Item.Properties()));
        return block;
    }

    public static DeferredBlock<Block> get(String id) {
        DeferredBlock<Block> block = BY_ID.get(id);
        if (block == null) throw new IllegalArgumentException("no port block " + id);
        return block;
    }

    static BlockBehaviour.Properties properties(BlockTable.Preset p) {
        SoundType sound = SOUNDS.get(p.sound());
        if (sound == null) throw new IllegalStateException("unknown sound " + p.sound());
        BlockBehaviour.Properties props = BlockBehaviour.Properties.of()
                .strength(p.strength(), p.resistance())
                .sound(sound)
                .instrument(NoteBlockInstrument.BASEDRUM);
        if (p.tool()) props.requiresCorrectToolForDrops();
        if (p.light() > 0) props.lightLevel(s -> p.light());
        if (p.see_through()) props.noOcclusion().isViewBlocking((s, l, pos) -> false).isSuffocating((s, l, pos) -> false);
        if (p.no_collision()) props.noCollission();
        if (p.strength() < 0) props.pushReaction(PushReaction.BLOCK);
        return props;
    }

    static Block build(BlockTable.Row row, BlockBehaviour.Properties props, BlockTable.Preset preset) {
        return switch (row.shapeOrCube()) {
            case cube -> new Block(props);
            case slab -> new SlabBlock(props);
            case stairs -> new StairBlock(get(row.base()).get().defaultBlockState(), props);
            case wall -> new WallBlock(props.forceSolidOn());
            case pillar -> new RotatedPillarBlock(props);
            case button -> new ButtonBlock(BlockSetType.STONE, 20, props.noCollission());
            case pressure_plate -> new PressurePlateBlock(BlockSetType.STONE, props.noCollission());
            case directional -> FacingShapeBlock.directional(props, row.waterlog(), row.boxes());
            case horizontal -> FacingShapeBlock.horizontal(props, row.waterlog(), row.boxes());
        };
    }
}
