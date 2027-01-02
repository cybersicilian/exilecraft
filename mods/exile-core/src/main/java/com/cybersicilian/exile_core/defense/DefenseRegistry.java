package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile_core.event.EntityTicks;
import net.minecraft.world.entity.LivingEntity;
import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Base defence ({@code docs/ammo-and-turrets.md}): the arrow turret (Act 1, draws arrows from the arrow racks touching
 * it), the musket turret (Act 1, Iron's Arms bullets from the ammo crates touching it, #478) and CBC fire control
 * (Act 3, lays and fires a Create Big Cannons mount, loading it from munitions racks); and the answers to the raider
 * roles (docs/invasions-and-defense.md, #1907): barbed coping against climbers (Act 2) and the listening drum against
 * sappers (Act 3, from the Undermining's rumble sacs); and the pitch arrow, the arrow turret's fire round against the
 * Cinder Host (Act 5, from its cinder pitch). The bound chest, against thieves, is a store ({@code StorageRegistry}).
 * ExileCore calls {@link #init} once.
 */
public final class DefenseRegistry {
    private DefenseRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<TurretBlock> ARROW_TURRET = BLOCKS.registerBlock("arrow_turret",
            p -> new TurretBlock(TurretBlock.Kind.ARROW, p), BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(2.5f).sound(SoundType.WOOD).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> ARROW_TURRET_ITEM = ITEMS.registerSimpleBlockItem(ARROW_TURRET);
    public static final DeferredBlock<TurretBlock> FIRE_CONTROL = BLOCKS.registerBlock("fire_control",
            p -> new TurretBlock(TurretBlock.Kind.CANNON, p), BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(3.5f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion());
    public static final DeferredItem<BlockItem> FIRE_CONTROL_ITEM = ITEMS.registerSimpleBlockItem(FIRE_CONTROL);
    /** Fires coins from the containers touching it (#505); its shot comes from Exile Commons ({@link CoinLauncher#install}). */
    public static final DeferredBlock<TurretBlock> COIN_TURRET = BLOCKS.registerBlock("coin_turret",
            p -> new TurretBlock(TurretBlock.Kind.COIN, p), BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(3.0f).sound(SoundType.COPPER).requiresCorrectToolForDrops().noOcclusion());
    public static final DeferredItem<BlockItem> COIN_TURRET_ITEM = ITEMS.registerSimpleBlockItem(COIN_TURRET);
    /** Fires Iron's Arms bullets from the ammo crates touching it (#478), a musket's shot; holds fire without Iron's Arms. */
    public static final DeferredBlock<TurretBlock> MUSKET_TURRET = BLOCKS.registerBlock("musket_turret",
            p -> new TurretBlock(TurretBlock.Kind.GUN, p), BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(2.5f).sound(SoundType.WOOD).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> MUSKET_TURRET_ITEM = ITEMS.registerSimpleBlockItem(MUSKET_TURRET);
    /**
     * A structure's dart trap (#1197): the arrow turret's brain in trap mode, set in a wall, shooting players after a
     * tell. Only structure templates place it (their dispensers become these, {@link TrapStage}); no recipe, no loot
     * table, so it drops nothing. The item is for building templates, in no creative tab.
     */
    public static final DeferredBlock<TurretBlock> DART_TRAP = BLOCKS.registerBlock("dart_trap",
            p -> new TurretBlock(TurretBlock.Kind.ARROW, true, p), BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(3.0f, 6.0f).sound(SoundType.STONE).noLootTable());
    public static final DeferredItem<BlockItem> DART_TRAP_ITEM = ITEMS.registerSimpleBlockItem(DART_TRAP);

    /** A wall's top course with a lip of barbs out over its face: climbers can't pass it, and one that touches it falls, cut. */
    public static final DeferredBlock<BarbedCopingBlock> BARBED_COPING = BLOCKS.registerBlock("barbed_coping", BarbedCopingBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0f, 6.0f).sound(SoundType.STONE)
                    .requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> BARBED_COPING_ITEM = ITEMS.registerSimpleBlockItem(BARBED_COPING);
    /** Hears sappers dig within 24 blocks: shivers, sounds, points at the digging and gives a redstone signal. */
    public static final DeferredBlock<ListeningDrumBlock> LISTENING_DRUM = BLOCKS.registerBlock("listening_drum",
            ListeningDrumBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f)
                    .sound(SoundType.WOOD).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> LISTENING_DRUM_ITEM = ITEMS.registerSimpleBlockItem(LISTENING_DRUM);
    /** The Undermining's cave creepers' gas bladder: the listening drum's hide. */
    public static final DeferredItem<Item> RUMBLE_SAC = ITEMS.registerSimpleItem("rumble_sac");
    /** The Cinder Host's drop (#2980): the tar its blazes and brutes carry, what pitch arrows are dipped in. */
    public static final DeferredItem<Item> CINDER_PITCH = ITEMS.registerSimpleItem("cinder_pitch");
    /** The arrow kind's fire round (#2980): it flies alight and sets what it hits burning, from bow, dispenser or turret. */
    public static final DeferredItem<PitchArrowItem> PITCH_ARROW = ITEMS.registerItem("pitch_arrow", PitchArrowItem::new);

    public static final Supplier<BlockEntityType<TurretBlockEntity>> TURRET_BE = BLOCK_ENTITIES.register("turret",
            () -> BlockEntityType.Builder.of(TurretBlockEntity::new, ARROW_TURRET.get(), FIRE_CONTROL.get(), COIN_TURRET.get(),
                    MUSKET_TURRET.get(), DART_TRAP.get()).build(null));
    public static final Supplier<BlockEntityType<ListeningDrumBlockEntity>> DRUM_BE = BLOCK_ENTITIES.register("listening_drum",
            () -> BlockEntityType.Builder.of(ListeningDrumBlockEntity::new, LISTENING_DRUM.get()).build(null));

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
                e.accept(ARROW_TURRET_ITEM);
                e.accept(FIRE_CONTROL_ITEM);
                e.accept(COIN_TURRET_ITEM);
                e.accept(MUSKET_TURRET_ITEM);
                e.accept(LISTENING_DRUM_ITEM);
            }
            if (e.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) e.accept(BARBED_COPING_ITEM);
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                e.accept(RUMBLE_SAC);
                e.accept(CINDER_PITCH);
            }
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) e.accept(PITCH_ARROW);
        });
        EntityTicks.server(LivingEntity.class, BarbedCopingBlock::onTick);
        com.cybersicilian.exile_core.world.structure.PieceStages.register(
                com.cybersicilian.exile_core.world.structure.PieceStages.TRAPS, TrapStage.STAGE);
    }
}
