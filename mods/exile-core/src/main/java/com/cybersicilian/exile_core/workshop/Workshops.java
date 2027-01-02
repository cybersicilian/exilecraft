package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.work.HandStationBlockEntity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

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
    private static final List<DeferredBlock<ApplianceBlock>> APPLIANCES = new ArrayList<>();

    // ---- The Chemist's lab (docs/progression/chemistry-early.md, #1120) ------------------------------------
    public static final DeferredBlock<WorkshopTableBlock> CHEMISTS_BENCH = table("lab", "chemists_bench", MapColor.WOOD, SoundType.WOOD);
    /** Soak and drain: ash to potash, pyrite to green vitriol, lime to slaked lime. Done: crystals glint on the rim. */
    public static final DeferredBlock<ApplianceBlock> LEACHING_TUB = appliance("leaching_tub", MapColor.WOOD, SoundType.WOOD,
            Block.box(1, 0, 1, 15, 10, 15), new ApplianceBlock.Look(ParticleTypes.CLOUD, ParticleTypes.WAX_ON,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundEvents.GENERIC_SPLASH));
    /** Roast over the room's fire: limestone to quicklime, bones to bone ash, pyrite to sulfur. Raked; done: embers. */
    public static final DeferredBlock<ApplianceBlock> ROASTING_HEARTH = appliance("roasting_hearth", MapColor.STONE, SoundType.STONE,
            Block.box(0, 0, 0, 16, 8, 16), new ApplianceBlock.Look(ParticleTypes.SMOKE, ParticleTypes.LAVA,
                    SoundEvents.FIRE_EXTINGUISH, SoundEvents.GRAVEL_HIT));
    /** Distil and sublime: cinnabar to quicksilver, bone ash to phosphorus. Done: beads in the receiver. Its shape covers
     *  the receiver beside the bulb whichever way it faces. */
    public static final DeferredBlock<ApplianceBlock> RETORT = appliance("retort", MapColor.COLOR_LIGHT_GRAY, SoundType.GLASS,
            Block.box(1, 0, 1, 15, 12, 15), new ApplianceBlock.Look(ParticleTypes.CLOUD, ParticleTypes.DRIPPING_DRIPSTONE_WATER,
                    SoundEvents.BOTTLE_FILL, SoundEvents.GLASS_HIT));
    /** Cupel: lead on bone ash gives silver. Done: the silver flashes as the last lead goes. */
    public static final DeferredBlock<ApplianceBlock> CUPEL_HEARTH = appliance("cupel_hearth", MapColor.TERRACOTTA_WHITE, SoundType.STONE,
            Block.box(1, 0, 1, 15, 9, 15), new ApplianceBlock.Look(ParticleTypes.SMALL_FLAME, ParticleTypes.END_ROD,
                    SoundEvents.BELL_RESONATE, SoundEvents.FIRECHARGE_USE));

    /** Electrolysis (#2294, the Electric Age's process): current from the wire splits water and brine into their
     *  elements. A bronze cell with graphite electrodes; it works only while the wire covers its draw. Done: gas bubbles. */
    public static final DeferredBlock<ApplianceBlock> ELECTROLYSIS_CELL = appliance("electrolysis_cell", MapColor.COLOR_ORANGE,
            SoundType.COPPER, Block.box(2, 0, 2, 14, 12, 14), new ApplianceBlock.Look(ParticleTypes.BUBBLE_POP, ParticleTypes.CLOUD,
                    SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundEvents.COPPER_HIT), true);

    /** Bark strips soaked in the lab's tub: the tannin iron-gall ink is made from (chemistry-early.md §3). */
    public static final DeferredItem<Item> TANNIN = ITEMS.registerSimpleItem("tannin");

    /** Sulfur boiled in the cell's lye: hypo, sodium thiosulfate, the photographer's fixer (#987, Herschel). Film
     *  developed with it keeps; salt alone only stabilises, and its prints fade in sunlight (chemistry/PhotoFixing). */
    public static final DeferredItem<Item> HYPO = ITEMS.registerSimpleItem("hypo");

    /** The spinning wheel (#2909): the textile room's tier 3 part, and wool spun into string by hand. */
    public static final DeferredBlock<SpinningWheelBlock> SPINNING_WHEEL = BLOCKS.register("spinning_wheel",
            () -> new SpinningWheelBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f)
                    .sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredItem<BlockItem> SPINNING_WHEEL_ITEM = ITEMS.registerSimpleBlockItem(SPINNING_WHEEL);

    public static final Supplier<BlockEntityType<HandStationBlockEntity>> SPINNING_WHEEL_BE = HandStationBlockEntity.type(BLOCK_ENTITIES, SPINNING_WHEEL);
    public static final Supplier<BlockEntityType<WorkshopTableBlockEntity>> TABLE_BE = BLOCK_ENTITIES.register("workshop_table",
            () -> BlockEntityType.Builder.of(WorkshopTableBlockEntity::new,
                    TABLES.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    /** One block entity type for every appliance Core makes (#1156). */
    public static final Supplier<BlockEntityType<ApplianceBlockEntity>> APPLIANCE_BE = BLOCK_ENTITIES.register("workshop_appliance",
            () -> BlockEntityType.Builder.of(ApplianceBlockEntity::new,
                    APPLIANCES.stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    private Workshops() {}

    /** A workshop's table: the block is {@code name}, its workshop {@code domain}. */
    static DeferredBlock<WorkshopTableBlock> table(String domain, String name, MapColor color, SoundType sound) {
        DeferredBlock<WorkshopTableBlock> b = BLOCKS.register(name, () -> new WorkshopTableBlock(domain,
                BlockBehaviour.Properties.of().mapColor(color).strength(2.0f).sound(sound).noOcclusion()));
        TABLES.put(domain, b);
        TABLE_ITEMS.put(domain, ITEMS.registerSimpleBlockItem(b));
        return b;
    }

    static DeferredBlock<ApplianceBlock> appliance(String name, MapColor color, SoundType sound, VoxelShape shape, ApplianceBlock.Look look) {
        return appliance(name, color, sound, shape, look, false);
    }

    /** {@code electric}: it takes FE from a wire and works only while that covers its draw. */
    static DeferredBlock<ApplianceBlock> appliance(String name, MapColor color, SoundType sound, VoxelShape shape,
                                                   ApplianceBlock.Look look, boolean electric) {
        DeferredBlock<ApplianceBlock> b = BLOCKS.register(name, () -> new ApplianceBlock(shape, look, electric,
                BlockBehaviour.Properties.of().mapColor(color).strength(1.5f).sound(sound).noOcclusion()));
        APPLIANCE_ITEMS.put(name, ITEMS.registerSimpleBlockItem(b));
        APPLIANCES.add(b);
        return b;
    }

    public static void init(IEventBus modBus) {
        if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED)
            com.cybersicilian.exile_core.matter.LabBench.init(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> {
            e.addListener(WorkshopDomains.INSTANCE);
            e.addListener(WorkshopRecipes.WORKSHOPS);
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeSections.WORKSHOPS) return;
            TABLE_ITEMS.values().forEach(i -> e.accept(i.get()));
            APPLIANCE_ITEMS.values().forEach(i -> e.accept(i.get()));
            e.accept(SPINNING_WHEEL_ITEM.get());
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.INGREDIENTS) return;
            e.accept(TANNIN.get());
            e.accept(HYPO.get());
        });
        modBus.addListener((RegisterCapabilitiesEvent e) -> {
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, APPLIANCE_BE.get(), (be, side) -> be.output());
            if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED)
                e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, APPLIANCE_BE.get(), (be, side) -> be.solvent());
            e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, APPLIANCE_BE.get(), ApplianceBlockEntity::energyFace);
            com.cybersicilian.exile_core.storage.TableShelf.lend(e, TABLE_BE.get());   // a table's shelf (#1863)
        });
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.workshop.client.WorkshopClient.init(modBus);
    }
}
