package com.hbm.ntm.rbmk;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.rbmk.sim.ColumnType;
import com.hbm.ntm.rbmk.sim.RodSpec;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Slice 3 (#2525): the RBMK's blocks, items and block entities. Columns ({@link ColumnType}), lid, biological shield,
 * console and its world panel (lever, AZ-5, gauge, keypad), the cooling tower, the fuel crane and meltdown debris; fuel rods and neutron
 * sources ({@link RodSpec}) and the tritium cell the outgasser fills.
 */
public final class RbmkRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HbmNtm.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HbmNtm.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HbmNtm.MODID);
    static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, HbmNtm.MODID);

    /** Kept cells over the columns: a lid, or (over a boiler column) the bottom of a Create fluid tank. */
    public static final TagKey<Block> LID_LAYER = TagKey.create(Registries.BLOCK, HbmNtm.id("rbmk_lid_layer"));
    /** Every RBMK column block. */
    public static final TagKey<Block> COLUMN_TAG = TagKey.create(Registries.BLOCK, HbmNtm.id("rbmk_columns"));
    /** Every block of the reactor a forming strike may land on (shield, console, columns, lid). */
    public static final TagKey<Block> PARTS = TagKey.create(Registries.BLOCK, HbmNtm.id("rbmk_parts"));

    private static final List<DeferredItem<? extends Item>> TAB_ITEMS = new ArrayList<>();

    /** Upstream's columns are steel and graphite: as hard as iron, slow to blow apart. */
    private static BlockBehaviour.Properties steel() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5f, 30f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    public static final Map<ColumnType, DeferredBlock<ColumnBlock>> COLUMNS = new EnumMap<>(ColumnType.class);

    static {
        for (ColumnType t : ColumnType.values()) COLUMNS.put(t, block(t.id(), p -> new ColumnBlock(t, p), steel()));
    }

    public static final DeferredBlock<LidBlock> LID = block("rbmk_lid", LidBlock::new, steel());
    /** The biological shield: leaded concrete, as tough as obsidian against a blast. */
    public static final DeferredBlock<Block> SHIELD = block("rbmk_shield", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(8f, 1200f).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<ControlBlocks.Console> CONSOLE = block("rbmk_console", ControlBlocks.Console::new, steel());
    public static final DeferredBlock<ControlBlocks.Lever> LEVER = block("rbmk_lever", ControlBlocks.Lever::new, steel());
    public static final DeferredBlock<ControlBlocks.Az5> AZ5 = block("rbmk_az5", ControlBlocks.Az5::new, steel());
    public static final DeferredBlock<DisplayBlock> GAUGE = block("rbmk_gauge", p -> new DisplayBlock(DisplayBlock.Kind.GAUGE, p), steel());
    public static final DeferredBlock<DisplayBlock> KEYPAD = block("rbmk_keypad", p -> new DisplayBlock(DisplayBlock.Kind.KEYPAD, p), steel());
    public static final DeferredBlock<CoolingTower.TowerBlock> COOLING_TOWER = block("rbmk_cooling_tower", CoolingTower.TowerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(4f, 12f).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<DebrisBlock> DEBRIS = block("rbmk_debris", DebrisBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(3f, 6f).sound(SoundType.BASALT).lightLevel(s -> 4));
    /** The fuel crane and its rack, the autoloader (#2774). */
    public static final DeferredBlock<Crane.CraneBlock> CRANE = block("rbmk_crane", Crane.CraneBlock::new, steel());

    public static final Map<RodSpec, DeferredItem<FuelRodItem>> ROD_ITEMS = new EnumMap<>(RodSpec.class);

    static {
        for (RodSpec s : RodSpec.values()) {
            DeferredItem<FuelRodItem> item = ITEMS.registerItem("rbmk_fuel_" + s.name().toLowerCase(Locale.ROOT), p -> new FuelRodItem(s, p));
            ROD_ITEMS.put(s, item);
            TAB_ITEMS.add(item);
        }
    }

    /** A cell of tritium gas, the outgasser's yield from lithium. */
    public static final DeferredItem<Item> TRITIUM_CELL = item(ITEMS.registerSimpleItem("tritium_cell", new Item.Properties().stacksTo(16)));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RodData>> ROD = COMPONENTS.registerComponentType("rod",
            b -> b.persistent(RodData.CODEC).networkSynchronized(RodData.STREAM_CODEC));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ColumnBlockEntity>> COLUMN_BE = BLOCK_ENTITIES.register("rbmk_column",
            () -> BlockEntityType.Builder.of(ColumnBlockEntity::new, COLUMNS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DisplayBlockEntity>> DISPLAY_BE = BLOCK_ENTITIES.register("rbmk_display",
            () -> BlockEntityType.Builder.of(DisplayBlockEntity::new, GAUGE.get(), KEYPAD.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoolingTower.TowerEntity>> TOWER_BE = BLOCK_ENTITIES.register("rbmk_cooling_tower",
            () -> BlockEntityType.Builder.of(CoolingTower.TowerEntity::new, COOLING_TOWER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Crane.CraneEntity>> CRANE_BE = BLOCK_ENTITIES.register("rbmk_crane",
            () -> BlockEntityType.Builder.of(Crane.CraneEntity::new, CRANE.get()).build(null));

    private RbmkRegistry() {}

    private static <B extends Block> DeferredBlock<B> block(String id, Function<BlockBehaviour.Properties, B> make, BlockBehaviour.Properties props) {
        DeferredBlock<B> block = BLOCKS.registerBlock(id, make, props);
        TAB_ITEMS.add(ITEMS.registerSimpleBlockItem(id, block));
        return block;
    }

    private static <I extends Item> DeferredItem<I> item(DeferredItem<I> item) {
        TAB_ITEMS.add(item);
        return item;
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(RbmkRegistry::capabilities);
        modBus.addListener(RbmkRegistry::tab);
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(Boilers::register));
    }

    private static void capabilities(RegisterCapabilitiesEvent e) {
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, TOWER_BE.get(), (be, side) -> be);
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CRANE_BE.get(), (be, side) -> be.rack());
    }

    private static void tab(BuildCreativeModeTabContentsEvent e) {
        ResourceKey<CreativeModeTab> nuclear = ResourceKey.create(Registries.CREATIVE_MODE_TAB, HbmNtm.id("nuclear"));
        if (e.getTabKey().equals(nuclear)) TAB_ITEMS.forEach(i -> e.accept(i.get()));
    }
}
