package com.cybersicilian.exile_core.multiblock.factory;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Factory buildings (after Factorissimo; docs/factory-buildings.md): the controller, the port, the room's wall, the
 * factory dimension ({@code exile_core:factory}, data in {@code data/exile_core/dimension/}), their capabilities, the
 * room tickets, and the way out of a room whose door is closed. Started from {@code MultiblockRegistry}.
 */
public final class FactoryRegistry {
    private FactoryRegistry() {}

    public static final ResourceKey<Level> FACTORY_DIM = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "factory"));

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    public static final DeferredBlock<FactoryControllerBlock> CONTROLLER = BLOCKS.registerBlock("factory_controller",
            FactoryControllerBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 6f)
                    .sound(SoundType.METAL).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(CONTROLLER);
    public static final Supplier<BlockEntityType<FactoryControllerBlockEntity>> CONTROLLER_BE = BLOCK_ENTITIES.register("factory_controller",
            () -> BlockEntityType.Builder.of(FactoryControllerBlockEntity::new, CONTROLLER.get()).build(null));

    public static final DeferredBlock<FactoryPortBlock> PORT = BLOCKS.registerBlock("factory_port", FactoryPortBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 6f).sound(SoundType.METAL)
                    .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> PORT_ITEM = ITEMS.registerSimpleBlockItem(PORT);
    public static final Supplier<BlockEntityType<FactoryPortBlockEntity>> PORT_BE = BLOCK_ENTITIES.register("factory_port",
            () -> BlockEntityType.Builder.of(FactoryPortBlockEntity::new, PORT.get()).build(null));

    /** The room's walls, floor and ceiling: unbreakable, unmovable, never an item. */
    public static final DeferredBlock<Block> WALL = BLOCKS.registerSimpleBlock("factory_wall",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(-1f, 3_600_000f).noLootTable()
                    .sound(SoundType.STONE).pushReaction(PushReaction.BLOCK).isValidSpawn((s, l, p, e) -> false));

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((RegisterTicketControllersEvent e) -> e.register(FactoryChunks.TICKETS));
        modBus.addListener(FactoryRegistry::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.MACHINERY) {
                e.accept(CONTROLLER_ITEM);
                e.accept(PORT_ITEM);
            }
        });
        NeoForge.EVENT_BUS.addListener(FactoryRegistry::closedDoor);
    }

    private static void capabilities(RegisterCapabilitiesEvent e) {
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CONTROLLER_BE.get(), (be, side) -> be.frameSite().direct(be.remoteStore()));
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PORT_BE.get(), (be, side) -> be.items());
        e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PORT_BE.get(), (be, side) -> be.fluids());
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, PORT_BE.get(), (be, side) -> be.energy());
    }

    /** A player walking into a room's doorway while it is shut (the building broke, or no portal mod) is let out. */
    private static void closedDoor(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0) return;
        if (!(player.level() instanceof ServerLevel level) || !level.dimension().equals(FACTORY_DIM)) return;
        BlockPos at = player.blockPosition();
        FactoryPlots.get(level.getServer()).plotAt(at).ifPresent(plot -> {
            List<BlockPos> door = FactoryInterior.door(plot);
            boolean inDoor = door.contains(at) || door.contains(at.below());
            if (inDoor && (!plot.open() || com.cybersicilian.exile_core.compat.portals.SeeThroughPortals.get().isEmpty())) {
                FactoryDoorway.leave(player, plot);
            }
        });
    }
}
