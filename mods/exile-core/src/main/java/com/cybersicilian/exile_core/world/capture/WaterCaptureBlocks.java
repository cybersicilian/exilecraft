package com.cybersicilian.exile_core.world.capture;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The water-capture blocks (#475 step 2, docs/irrigation-and-water.md): rain cistern, dew cairn and well. One block
 * class and one block entity serve all three; {@link CaptureKind} says which source each draws on, and exile-rules
 * {@code WaterCapture} sets the rates. Each exposes a fluid handler, so a bucket, a Create pipe or (step 3) a ditch
 * head takes from it.
 */
public final class WaterCaptureBlocks {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final Map<CaptureKind, DeferredBlock<CaptureBlock>> BLOCK = new EnumMap<>(CaptureKind.class);
    public static final Map<CaptureKind, DeferredItem<BlockItem>> ITEM = new EnumMap<>(CaptureKind.class);

    static {
        add(CaptureKind.CISTERN, MapColor.STONE, SoundType.STONE, Block.box(1, 0, 1, 15, 14, 15));
        add(CaptureKind.DEW_CAIRN, MapColor.STONE, SoundType.GRAVEL, Block.box(3, 0, 3, 13, 9, 13));
        add(CaptureKind.WELL, MapColor.STONE, SoundType.STONE, Block.box(0, 0, 0, 16, 12, 16));
    }

    public static final Supplier<BlockEntityType<CaptureBlockEntity>> BE = BLOCK_ENTITIES.register("water_capture",
            () -> BlockEntityType.Builder.of(CaptureBlockEntity::new,
                    BLOCK.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    private WaterCaptureBlocks() {}

    private static void add(CaptureKind kind, MapColor color, SoundType sound, VoxelShape shape) {
        DeferredBlock<CaptureBlock> b = BLOCKS.registerBlock(kind.id,
                p -> new CaptureBlock(p, kind, shape),
                BlockBehaviour.Properties.of().mapColor(color).strength(2.0f, 6.0f).sound(sound).requiresCorrectToolForDrops().noOcclusion());
        BLOCK.put(kind, b);
        ITEM.put(kind, ITEMS.registerSimpleBlockItem(b));
    }

    /** Called once from {@code FiniteWorld.init}. */
    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BE.get(),
                (be, side) -> be.handler()));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.FARMING) ITEM.values().forEach(e::accept);
        });
    }
}
