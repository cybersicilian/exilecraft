package io.github.stainlessstasis.manifold.registry;

import io.github.stainlessstasis.manifold.Manifold;
import io.github.stainlessstasis.manifold.factory_component.power_producer.PowerProducerBlock;
import io.github.stainlessstasis.manifold.factory_power.grid_interface.GridInterfaceBlock;
import io.github.stainlessstasis.manifold.multiblock.MultiblockFillerBlock;
import io.github.stainlessstasis.manifold.factory_component.consumer.ConsumerBlock;
import io.github.stainlessstasis.manifold.factory_component.consumer.LabBlock;
import io.github.stainlessstasis.manifold.factory_component.container.ContainerBlock;
import io.github.stainlessstasis.manifold.factory_component.machine.MachineBlock;
import io.github.stainlessstasis.manifold.factory_component.merger.MergerBlock;
import io.github.stainlessstasis.manifold.factory_component.producer.ProducerBlock;
import io.github.stainlessstasis.manifold.factory_component.splitter.SplitterBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ManifoldBlocks {
    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(Manifold.MODID);

    public static final DeferredBlock<ProducerBlock> PRODUCER = BLOCKS.registerBlock("producer",
            properties -> new ProducerBlock(properties, 1L),
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f).requiresCorrectToolForDrops());

    public static final DeferredBlock<PowerProducerBlock> POWER_PRODUCER = BLOCKS.registerBlock("power_producer",
            properties -> new PowerProducerBlock(properties, PowerProducerBlock.DEFAULT_SUPPLY_RATE),
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f).requiresCorrectToolForDrops());

    public static final DeferredBlock<GridInterfaceBlock> GRID_INTERFACE = BLOCKS.registerBlock("grid_interface",
            GridInterfaceBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f).requiresCorrectToolForDrops());

    public static final DeferredBlock<ConsumerBlock> CONSUMER = BLOCKS.registerBlock("consumer",
            ConsumerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f).requiresCorrectToolForDrops());

    public static final DeferredBlock<LabBlock> LAB = BLOCKS.registerBlock("lab",
            LabBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f).requiresCorrectToolForDrops());

    public static final DeferredBlock<MachineBlock> MACHINE = BLOCKS.registerBlock("machine",
            MachineBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f).requiresCorrectToolForDrops());

    public static final DeferredBlock<ContainerBlock> CONTAINER = BLOCKS.registerBlock("container",
            ContainerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f).requiresCorrectToolForDrops());

    public static final DeferredBlock<SplitterBlock> SPLITTER = BLOCKS.registerBlock("splitter",
            SplitterBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f).requiresCorrectToolForDrops());

    public static final DeferredBlock<MergerBlock> MERGER = BLOCKS.registerBlock("merger",
            MergerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f).requiresCorrectToolForDrops());

    public static final DeferredBlock<MultiblockFillerBlock> MULTIBLOCK_FILLER = BLOCKS.registerBlock(
            "multiblock_filler",
            MultiblockFillerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).
                    strength(2f)
                    .noOcclusion()
                    .isViewBlocking((unused1, unused2, unused3) -> false)
                    .noLootTable()
    );
}
