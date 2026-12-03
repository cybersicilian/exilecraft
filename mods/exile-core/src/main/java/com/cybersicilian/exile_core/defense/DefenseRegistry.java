package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Base defence ({@code docs/ammo-and-turrets.md}): the arrow turret (Act 1, draws arrows from the arrow racks touching
 * it) and CBC fire control (Act 3, lays and fires a Create Big Cannons mount, loading it from munitions racks).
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

    public static final Supplier<BlockEntityType<TurretBlockEntity>> TURRET_BE = BLOCK_ENTITIES.register("turret",
            () -> BlockEntityType.Builder.of(TurretBlockEntity::new, ARROW_TURRET.get(), FIRE_CONTROL.get(), COIN_TURRET.get()).build(null));

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
                e.accept(ARROW_TURRET_ITEM);
                e.accept(FIRE_CONTROL_ITEM);
                e.accept(COIN_TURRET_ITEM);
            }
        });
    }
}
