package com.cybersicilian.exile_core.chemistry.atoms;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.matter.MaterialBlocks;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlock;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AtomBlocks extends MultiblockControllerBlock {
    enum Kind {
        VAULT("chemvault"), ATOMIZER("atomizer"), FABRICATOR("fabricator");
        final String name;
        Kind(String name) { this.name = name; }
        ResourceLocation id() { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name); }
    }

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    static final EnumMap<Kind, DeferredBlock<AtomBlocks>> MACHINES = new EnumMap<>(Kind.class);
    static final EnumMap<Kind, Supplier<BlockEntityType<AtomMachine>>> ENTITIES = new EnumMap<>(Kind.class);
    static final DeferredBlock<Block> CONDUIT = BLOCKS.registerSimpleBlock("atom_conduit",
            Properties.of().strength(4, 12).sound(SoundType.METAL).requiresCorrectToolForDrops());

    public static void init(IEventBus bus) {
        if (!MaterialBlocks.ENABLED) return;
        ITEMS.registerSimpleBlockItem(CONDUIT);
        for (Kind kind : Kind.values()) {
            var block = BLOCKS.registerBlock(kind.name, p -> new AtomBlocks(p, kind),
                    Properties.of().strength(5, 18).sound(SoundType.METAL).requiresCorrectToolForDrops()
                            .lightLevel(s -> s.getValue(FORMED) ? 6 : 0));
            MACHINES.put(kind, block);
            ITEMS.registerSimpleBlockItem(block);
            ENTITIES.put(kind, TYPES.register(kind.name, () -> BlockEntityType.Builder.of(
                    (pos, state) -> new AtomMachine(kind, pos, state), block.get()).build(null)));
        }
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TYPES.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                MACHINES.values().forEach(b -> e.accept(b.get()));
                e.accept(CONDUIT.get());
            }
        });
        bus.addListener((RegisterCapabilitiesEvent e) -> {
            for (Kind kind : Kind.values()) {
                if (kind == Kind.VAULT) continue;
                var type = ENTITIES.get(kind).get();
                e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, type, (be, side) -> be.energy);
                e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type, (be, side) -> be.items);
            }
        });
        bus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            for (Kind kind : Kind.values()) {
                if (kind != Kind.VAULT) BeamCharge.registerSink(MACHINES.get(kind).get(),
                        (be, fe) -> be instanceof AtomMachine m ? m.receive(fe, false) : 0L);
            }
        }));
        bus.addListener((RegisterGameTestsEvent e) -> e.register(AtomGameTest.class));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(AtomBlocks::sneakUse);
    }

    // Vanilla normally lets a held block bypass the controller while crouching.
    private static void sneakUse(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (!e.getEntity().isShiftKeyDown() || e.getItemStack().isEmpty()
                || !(e.getLevel().getBlockState(e.getPos()).getBlock() instanceof AtomBlocks)) return;
        if (e.getEntity() instanceof ServerPlayer p && e.getLevel().getBlockEntity(e.getPos()) instanceof AtomMachine m) {
            m.use(p, e.getItemStack());
        }
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide()));
        e.setCanceled(true);
    }

    private final Kind kind;
    private AtomBlocks(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    @Override protected MapCodec<AtomBlocks> codec() { return simpleCodec(p -> new AtomBlocks(p, kind)); }
    @Override protected BlockEntityType<? extends MultiblockControllerBlockEntity> controllerType() {
        return ENTITIES.get(kind).get();
    }
    @Override public AtomMachine newBlockEntity(BlockPos pos, BlockState state) {
        return new AtomMachine(kind, pos, state);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof AtomMachine m) {
            m.use(p, ItemStack.EMPTY);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof AtomMachine m) {
            m.use(p, stack);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }
}
