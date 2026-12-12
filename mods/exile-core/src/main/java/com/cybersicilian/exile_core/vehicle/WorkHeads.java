package com.cybersicilian.exile_core.vehicle;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Industrial vehicle work heads (#3071, #381 route B: block-built vehicles on Create Aeronautics / Simulated):
 * <ul>
 *   <li><b>Loader Bucket</b> ({@code exile_core:loader_bucket}, Act 4, Engineering 22): skid steer bucket that scoops
 *   loose blocks and ore in a 3-wide sweep into its hold via the block-break XP path and unloads into a dump bed or
 *   stockpile.</li>
 *   <li><b>Excavator Bucket</b> ({@code exile_core:excavator_bucket}, Act 4, Engineering 22): excavator digging head
 *   that digs stone, ore and earth along a 3-block forward/down arc via the block-break XP path.</li>
 *   <li><b>Dump Truck Bed</b> ({@code exile_core:dump_bed}, Act 5, Engineering 30): bulk tipping cargo bed that holds
 *   up to 16 stacks of blocks and tips them into nearby stockpiles via {@code StockpileAccess}.</li>
 * </ul>
 */
public final class WorkHeads {
    public enum Kind {
        LOADER(256, 80, true),
        EXCAVATOR(384, 120, true),
        DUMP_BED(1024, 0, false);

        public final int maxItems;
        public final int fuelPerStroke;
        public final boolean burnsFuel;

        Kind(int maxItems, int fuelPerStroke, boolean burnsFuel) {
            this.maxItems = maxItems;
            this.fuelPerStroke = fuelPerStroke;
            this.burnsFuel = burnsFuel;
        }
    }

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<WorkHeadBlock> LOADER_BUCKET = BLOCKS.register("loader_bucket",
            () -> new WorkHeadBlock(Kind.LOADER, steel()));
    public static final DeferredBlock<WorkHeadBlock> EXCAVATOR_BUCKET = BLOCKS.register("excavator_bucket",
            () -> new WorkHeadBlock(Kind.EXCAVATOR, steel()));
    public static final DeferredBlock<WorkHeadBlock> DUMP_BED = BLOCKS.register("dump_bed",
            () -> new WorkHeadBlock(Kind.DUMP_BED, steel()));

    public static final DeferredItem<BlockItem> LOADER_BUCKET_ITEM = ITEMS.registerSimpleBlockItem(LOADER_BUCKET);
    public static final DeferredItem<BlockItem> EXCAVATOR_BUCKET_ITEM = ITEMS.registerSimpleBlockItem(EXCAVATOR_BUCKET);
    public static final DeferredItem<BlockItem> DUMP_BED_ITEM = ITEMS.registerSimpleBlockItem(DUMP_BED);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WorkHeadBlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register("vehicle_work_head", () -> BlockEntityType.Builder.of(
                    WorkHeadBlockEntity::new,
                    LOADER_BUCKET.get(),
                    EXCAVATOR_BUCKET.get(),
                    DUMP_BED.get()).build(null));

    private WorkHeads() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }

    private static BlockBehaviour.Properties steel() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(4.5f, 6.0f)
                .requiresCorrectToolForDrops()
                .sound(SoundType.METAL)
                .noOcclusion();
    }
}
