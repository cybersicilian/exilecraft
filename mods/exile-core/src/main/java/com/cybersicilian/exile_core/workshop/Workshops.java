package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile_core.ExileCore;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;

/**
 * Workshops (docs/workshops.md): every craft's Cooking-for-Blockheads room. This registers the one table block entity,
 * each workshop's table and the appliances only Core makes; appliances from other mods join by tag. A new workshop is
 * one {@link #table} line, a {@code exile/workshops/<domain>.json}, its appliance tags and its recipes.
 */
public final class Workshops {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    /** Every workshop table, by domain. */
    public static final Map<String, DeferredBlock<WorkshopTableBlock>> TABLES = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<BlockItem>> TABLE_ITEMS = new LinkedHashMap<>();
    /** Declared before the appliances below: they fill it during static init. */
    private static final Map<String, DeferredItem<BlockItem>> APPLIANCE_ITEMS = new LinkedHashMap<>();

    // ---- The Chemist's lab (docs/progression/chemistry-early.md, #1120) ------------------------------------
    public static final DeferredBlock<WorkshopTableBlock> CHEMISTS_BENCH = table("lab", "chemists_bench", MapColor.WOOD, SoundType.WOOD);
    /** Soak and drain: ash to potash, pyrite to green vitriol, lime to slaked lime. */
    public static final DeferredBlock<ApplianceBlock> LEACHING_TUB = appliance("leaching_tub", MapColor.WOOD, SoundType.WOOD,
            Block.box(1, 0, 1, 15, 10, 15));
    /** Roast over the room's fire: limestone to quicklime, bones to bone ash, pyrite to sulfur. */
    public static final DeferredBlock<ApplianceBlock> ROASTING_HEARTH = appliance("roasting_hearth", MapColor.STONE, SoundType.STONE,
            Block.box(0, 0, 0, 16, 8, 16));
    /** Distil and sublime: cinnabar to quicksilver, bone ash to phosphorus. */
    public static final DeferredBlock<ApplianceBlock> RETORT = appliance("retort", MapColor.COLOR_LIGHT_GRAY, SoundType.GLASS,
            Block.box(3, 0, 3, 13, 14, 13));
    /** Cupel: lead on bone ash gives silver. */
    public static final DeferredBlock<ApplianceBlock> CUPEL_HEARTH = appliance("cupel_hearth", MapColor.TERRACOTTA_WHITE, SoundType.STONE,
            Block.box(1, 0, 1, 15, 9, 15));

    /** Bark strips soaked in the lab's tub: the tannin iron-gall ink is made from (chemistry-early.md §3). */
    public static final DeferredItem<Item> TANNIN = ITEMS.registerSimpleItem("tannin");

    public static final Supplier<BlockEntityType<WorkshopTableBlockEntity>> TABLE_BE = BLOCK_ENTITIES.register("workshop_table",
            () -> BlockEntityType.Builder.of(WorkshopTableBlockEntity::new,
                    TABLES.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    private Workshops() {}

    /** A workshop's table: the block is {@code name}, its workshop {@code domain}. */
    static DeferredBlock<WorkshopTableBlock> table(String domain, String name, MapColor color, SoundType sound) {
        DeferredBlock<WorkshopTableBlock> b = BLOCKS.register(name, () -> new WorkshopTableBlock(domain,
                BlockBehaviour.Properties.of().mapColor(color).strength(2.0f).sound(sound).noOcclusion()));
        TABLES.put(domain, b);
        TABLE_ITEMS.put(domain, ITEMS.registerSimpleBlockItem(b));
        return b;
    }

    static DeferredBlock<ApplianceBlock> appliance(String name, MapColor color, SoundType sound, VoxelShape shape) {
        DeferredBlock<ApplianceBlock> b = BLOCKS.register(name, () -> new ApplianceBlock(shape,
                BlockBehaviour.Properties.of().mapColor(color).strength(1.5f).sound(sound).noOcclusion()));
        APPLIANCE_ITEMS.put(name, ITEMS.registerSimpleBlockItem(b));
        return b;
    }

    /** A workshop appliance Core makes: it does nothing on its own; the table reads it by its tags. */
    public static final class ApplianceBlock extends Block {
        private final VoxelShape shape;

        public ApplianceBlock(VoxelShape shape, Properties props) {
            super(props);
            this.shape = shape;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return shape; }
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> {
            e.addListener(WorkshopDomains.INSTANCE);
            e.addListener(WorkshopRecipes.WORKSHOPS);
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.FUNCTIONAL_BLOCKS) return;
            TABLE_ITEMS.values().forEach(i -> e.accept(i.get()));
            APPLIANCE_ITEMS.values().forEach(i -> e.accept(i.get()));
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) e.accept(TANNIN.get());
        });
    }
}
