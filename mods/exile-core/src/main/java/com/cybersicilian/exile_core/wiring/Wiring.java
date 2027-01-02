package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.service.ServiceEye;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The pack's energy wires, Exile Core's own since Ender IO left (#1230; docs/wiring-conduits.md): four colours share a
 * tile and never join, each its own FE network at {@link #RATE} FE a tick; a wrench sets each side; facades painted at
 * the bench hide them. The signal wires (#3382) share the tile code in a block of their own. The binder they are made
 * of is here too. Ids follow Ender IO's where it had them.
 */
public final class Wiring {
    /** FE a tick one wire connection moves (20 MW). */
    public static final int RATE = 10_000;

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExileCore.MODID);

    public static final TagKey<Item> WRENCHES = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));
    /** The four wire items, for recipes that take any colour. */
    public static final TagKey<Item> ENERGY_WIRES = ItemTags.create(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "energy_wires"));

    public static final DeferredBlock<WireBundleBlock> BUNDLE = BLOCKS.registerBlock("wire_bundle", WireBundleBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.5f).sound(SoundType.COPPER)
                    .noOcclusion().dynamicShape().noLootTable());
    public static final Supplier<BlockEntityType<WireBundleBlockEntity>> BUNDLE_BE = BLOCK_ENTITIES.register("wire_bundle",
            () -> BlockEntityType.Builder.of(WireBundleBlockEntity::new, BUNDLE.get()).build(null));

    /**
     * The signal wires' tile (#3382, wiring S1 of #2498): the same four colours, kept apart from the energy wires, each
     * colour a network that is on while a trigger beside it is on ({@link WireSignals}); redstone is its hidden carrier.
     */
    public static final DeferredBlock<WireBundleBlock> SIGNAL_BUNDLE = BLOCKS.registerBlock("signal_bundle",
            p -> new WireBundleBlock(p, true),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.5f).sound(SoundType.COPPER)
                    .noOcclusion().dynamicShape().noLootTable());
    public static final Supplier<BlockEntityType<WireBundleBlockEntity>> SIGNAL_BUNDLE_BE = BLOCK_ENTITIES.register("signal_bundle",
            () -> BlockEntityType.Builder.of(WireBundleBlockEntity::signalTile, SIGNAL_BUNDLE.get()).build(null));

    /**
     * An actuated block stepped aside (#3388, wiring S2): passable and see-through while its wire is lit
     * ({@link Actuators}). No item; the actuator sets blocks up for it.
     */
    public static final DeferredBlock<ActuatedBlock> ACTUATED = BLOCKS.registerBlock("actuated_block", ActuatedBlock::new,
            BlockBehaviour.Properties.of().strength(0.5f).noOcclusion().noCollission().noLootTable()
                    .isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false).isRedstoneConductor((s, l, p) -> false));
    public static final Supplier<BlockEntityType<ActuatedBlockEntity>> ACTUATED_BE = BLOCK_ENTITIES.register("actuated_block",
            () -> BlockEntityType.Builder.of(ActuatedBlockEntity::new, ACTUATED.get()).build(null));
    public static final DeferredItem<ActuatorItem> ACTUATOR = ITEMS.register("actuator", () -> new ActuatorItem(new Item.Properties()));

    /** Terraria's timers (#3388): a half-second pulse every 1, 3 or 5 seconds while switched on. */
    public static final DeferredBlock<TimerBlock> TIMER_1S = timer("timer_1s", 20);
    public static final DeferredBlock<TimerBlock> TIMER_3S = timer("timer_3s", 60);
    public static final DeferredBlock<TimerBlock> TIMER_5S = timer("timer_5s", 100);
    public static final DeferredItem<BlockItem> TIMER_1S_ITEM = ITEMS.registerSimpleBlockItem(TIMER_1S);
    public static final DeferredItem<BlockItem> TIMER_3S_ITEM = ITEMS.registerSimpleBlockItem(TIMER_3S);
    public static final DeferredItem<BlockItem> TIMER_5S_ITEM = ITEMS.registerSimpleBlockItem(TIMER_5S);

    /** Terraria's logic gates and their lamps (#3408): lamps stacked on a gate are its inputs. */
    public static final Map<GateLogic, DeferredBlock<LogicGateBlock>> GATES = new EnumMap<>(GateLogic.class);
    public static final Map<GateLogic, DeferredItem<BlockItem>> GATE_ITEMS = new EnumMap<>(GateLogic.class);
    public static final DeferredBlock<GateLampBlock> GATE_LAMP = lamp("logic_gate_lamp", false);
    public static final DeferredBlock<GateLampBlock> FAULTY_GATE_LAMP = lamp("faulty_logic_gate_lamp", true);
    public static final DeferredItem<BlockItem> GATE_LAMP_ITEM = ITEMS.registerSimpleBlockItem(GATE_LAMP);
    public static final DeferredItem<BlockItem> FAULTY_GATE_LAMP_ITEM = ITEMS.registerSimpleBlockItem(FAULTY_GATE_LAMP);

    static {
        for (GateLogic g : GateLogic.values()) {
            DeferredBlock<LogicGateBlock> b = BLOCKS.registerBlock(g.path(), p -> new LogicGateBlock(p, g),
                    BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(0.5f).sound(SoundType.STONE));
            GATES.put(g, b);
            GATE_ITEMS.put(g, ITEMS.registerSimpleBlockItem(b));
        }
    }

    /** The breaker on an FE line (#1117): trips on a steady overload until a player throws it back. */
    public static final DeferredBlock<BreakerBlock> BREAKER = BLOCKS.registerBlock("breaker", BreakerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 6f).sound(SoundType.METAL)
                    .requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> BREAKER_ITEM = ITEMS.registerSimpleBlockItem(BREAKER);
    public static final Supplier<BlockEntityType<BreakerBlockEntity>> BREAKER_BE = BLOCK_ENTITIES.register("breaker",
            () -> BlockEntityType.Builder.of(BreakerBlockEntity::new, BREAKER.get()).build(null));

    /** The block a facade is painted as. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Block>> FACADE_PAINT =
            COMPONENTS.registerComponentType("facade_paint", b -> b.persistent(BuiltInRegistries.BLOCK.byNameCodec())
                    .networkSynchronized(ByteBufCodecs.registry(Registries.BLOCK)));

    private static final Map<WireColour, DeferredItem<WireItem>> WIRES = new EnumMap<>(WireColour.class);
    private static final Map<WireColour, DeferredItem<WireItem>> SIGNAL_WIRES = new EnumMap<>(WireColour.class);
    private static final Map<FacadeKind, DeferredItem<FacadeItem>> FACADES = new EnumMap<>(FacadeKind.class);

    static {
        for (WireColour c : WireColour.values()) {
            WIRES.put(c, ITEMS.register(c.wirePath(), () -> new WireItem(c, new Item.Properties())));
            SIGNAL_WIRES.put(c, ITEMS.register(signalPath(c), () -> new WireItem(c, true, new Item.Properties())));
        }
        for (FacadeKind k : FacadeKind.values()) {
            FACADES.put(k, ITEMS.register(k.itemPath, () -> new FacadeItem(k, new Item.Properties())));
        }
    }

    public static final DeferredItem<Item> BINDER_COMPOSITE = ITEMS.registerSimpleItem("conduit_binder_composite");
    public static final DeferredItem<Item> BINDER = ITEMS.registerSimpleItem("conduit_binder");

    public static final Supplier<RecipeSerializer<FacadePaintRecipe>> PAINT_FACADE =
            SERIALIZERS.register("paint_facade", () -> new SimpleCraftingRecipeSerializer<>(FacadePaintRecipe::new));

    private Wiring() {}

    private static DeferredBlock<GateLampBlock> lamp(String path, boolean faulty) {
        return BLOCKS.registerBlock(path, p -> new GateLampBlock(p, faulty), BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                .strength(0.3f).sound(SoundType.GLASS).lightLevel(s -> s.getValue(GateLampBlock.LIT) ? 10 : 0));
    }

    private static DeferredBlock<TimerBlock> timer(String path, int period) {
        return BLOCKS.registerBlock(path, p -> new TimerBlock(p, period), BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                .strength(0.5f).sound(SoundType.STONE).noOcclusion());
    }

    public static Item wire(WireColour c) { return WIRES.get(c).get(); }

    /** Colour {@code c}'s signal wire ({@code signal}) or energy wire. */
    public static Item wire(WireColour c, boolean signal) { return (signal ? SIGNAL_WIRES : WIRES).get(c).get(); }

    /** The registry path of colour {@code c}'s signal wire, e.g. {@code red_signal_wire}. */
    public static String signalPath(WireColour c) { return c.id() + "_signal_wire"; }

    public static Item facade(FacadeKind k) { return FACADES.get(k).get(); }

    public static void init(IEventBus modBus) {
        OffhandUse.register("exile_core.ledger.offhand.cutters", stack -> stack.is(WireCutters.CUTTERS));
        OffhandUse.register("exile_core.ledger.offhand.wrench",
                stack -> stack.is(WRENCHES));
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        SERIALIZERS.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent e) -> {
            e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, BUNDLE_BE.get(), WireBundleBlockEntity::energyFace);
            e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, BREAKER_BE.get(), BreakerBlockEntity::energyFace);
        });
        if (!FMLEnvironment.production) modBus.addListener(TestBatteries::register);
        modBus.addListener(Wiring::creativeTabs);
        modBus.addListener(EventPriority.LOWEST, Wiring::hideObserver);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Wiring::preventObserverPlacement);
        NeoForge.EVENT_BUS.addListener(WireWrench::onUse);
        NeoForge.EVENT_BUS.addListener(WireCutters::onUse);   // strands come out with the wire cutters (#2690)
        NeoForge.EVENT_BUS.addListener(Actuators::onBreak);   // an actuated block drops its actuator (#3388)
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.wiring.client.WiringClient.init(modBus);
    }

    private static void hideObserver(BuildCreativeModeTabContentsEvent e) {
        e.remove(Items.OBSERVER.getDefaultInstance(), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
    }

    // Old stacks and creative pick-block still resolve to the registered item.
    private static void preventObserverPlacement(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof Player player) || !e.getPlacedBlock().is(Blocks.OBSERVER)) return;
        e.setCanceled(true);
        if (player instanceof ServerPlayer server) {
            ServiceEye.ingredient().ifPresent(eye -> Cue.want(server, e.getPos(), eye));
        }
    }

    private static void creativeTabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeSections.POWER) {
            WIRES.values().forEach(e::accept);
            SIGNAL_WIRES.values().forEach(e::accept);
            FACADES.values().forEach(e::accept);
            e.accept(BREAKER_ITEM);
            e.accept(ACTUATOR);
            e.accept(TIMER_1S_ITEM);
            e.accept(TIMER_3S_ITEM);
            e.accept(TIMER_5S_ITEM);
            GATE_ITEMS.values().forEach(e::accept);
            e.accept(GATE_LAMP_ITEM);
            e.accept(FAULTY_GATE_LAMP_ITEM);
        } else if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            e.accept(BINDER_COMPOSITE);
            e.accept(BINDER);
        }
    }
}
