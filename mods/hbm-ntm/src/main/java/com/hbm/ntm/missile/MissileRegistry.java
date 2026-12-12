package com.hbm.ntm.missile;

import com.hbm.ntm.HbmNtm;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Slice 6 (#2528, part of #2492): the strategic missile. One airframe, a launch pad that is also the assembly and the
 * launch table, the designator, the EMP warhead (the nuclear and conventional ones come from slice 5 and Superb
 * Warfare), and the ABM battery with its interceptors. NTM's CIWS is not ported: Superb Warfare's is the close-in layer.
 */
public final class MissileRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HbmNtm.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HbmNtm.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HbmNtm.MODID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, HbmNtm.MODID);

    private static final List<DeferredItem<? extends Item>> TAB_ITEMS = new ArrayList<>();

    private static BlockBehaviour.Properties steel() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(8f, 1200f).sound(SoundType.NETHERITE_BLOCK)
                .requiresCorrectToolForDrops();
    }

    public static final DeferredBlock<LaunchPad.Block> LAUNCH_PAD = block("launch_pad", LaunchPad.Block::new);
    public static final DeferredBlock<AbmBattery.Block> ABM_BATTERY = block("abm_battery", AbmBattery.Block::new);

    /** The one airframe: a steel body with fins, guidance and a booster; its range is the fuel the pad loads. */
    public static final DeferredItem<Item> AIRFRAME = item(ITEMS.registerSimpleItem("missile_airframe", new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Designator> DESIGNATOR = item(ITEMS.registerItem("designator", Designator::new, new Item.Properties().stacksTo(1)));
    /** FE machines and wires in its radius stop for two minutes ({@link Emp}). */
    public static final DeferredItem<Item> EMP_WARHEAD = item(ITEMS.registerSimpleItem("emp_warhead", new Item.Properties().stacksTo(1)));
    /** The ABM battery's round. */
    public static final DeferredItem<Item> INTERCEPTOR = item(ITEMS.registerSimpleItem("abm_interceptor", new Item.Properties().stacksTo(16)));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LaunchPad>> LAUNCH_PAD_BE = BLOCK_ENTITIES.register("launch_pad",
            () -> BlockEntityType.Builder.of(LaunchPad::new, LAUNCH_PAD.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AbmBattery>> ABM_BATTERY_BE = BLOCK_ENTITIES.register("abm_battery",
            () -> BlockEntityType.Builder.of(AbmBattery::new, ABM_BATTERY.get()).build(null));

    public static final DeferredHolder<EntityType<?>, EntityType<MissileEntity>> MISSILE = ENTITIES.register("strategic_missile",
            () -> EntityType.Builder.<MissileEntity>of(MissileEntity::new, MobCategory.MISC).sized(0.8f, 0.8f)
                    .clientTrackingRange(20).updateInterval(1).noSave().fireImmune().build("strategic_missile"));

    private MissileRegistry() {}

    private static <B extends net.minecraft.world.level.block.Block> DeferredBlock<B> block(String id,
            java.util.function.Function<BlockBehaviour.Properties, B> make) {
        DeferredBlock<B> block = BLOCKS.registerBlock(id, make, steel());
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
        ENTITIES.register(modBus);
        modBus.addListener(MissileRegistry::tab);
        modBus.addListener(MissileRegistry::capabilities);
        modBus.addListener((RegisterTicketControllersEvent e) -> e.register(Flights.TICKETS));
        Flights.init();
        Emp.init();
    }

    private static void capabilities(RegisterCapabilitiesEvent e) {
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, LAUNCH_PAD_BE.get(), (be, side) -> be);
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ABM_BATTERY_BE.get(), (be, side) -> be);
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, LAUNCH_PAD_BE.get(), (be, side) -> be.energy);
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ABM_BATTERY_BE.get(), (be, side) -> be.energy);
    }

    private static void tab(BuildCreativeModeTabContentsEvent e) {
        ResourceKey<CreativeModeTab> nuclear = ResourceKey.create(Registries.CREATIVE_MODE_TAB, HbmNtm.id("nuclear"));
        if (e.getTabKey().equals(nuclear)) TAB_ITEMS.forEach(i -> e.accept(i.get()));
    }
}
