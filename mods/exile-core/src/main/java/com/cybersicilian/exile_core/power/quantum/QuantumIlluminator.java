package com.cybersicilian.exile_core.power.quantum;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlock;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class QuantumIlluminator extends MultiblockControllerBlock {
    private static final String NAME = "quantum_illuminator";
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    static final DeferredBlock<QuantumIlluminator> BLOCK = BLOCKS.registerBlock(NAME, QuantumIlluminator::new,
            Properties.of().strength(5f, 12f).sound(SoundType.AMETHYST).requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(FORMED) ? 9 : 0));
    private static final Supplier<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);
    static final Supplier<BlockEntityType<IlluminatorEntity>> BE = TYPES.register(NAME,
            () -> BlockEntityType.Builder.of(IlluminatorEntity::new, BLOCK.get()).build(null));

    public static void init(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TYPES.register(bus);
        QuantumGrid.init();
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(QuantumGrid::hook));
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeSections.POWER) event.accept(ITEM.get());
        });
        bus.addListener((RegisterGameTestsEvent event) -> event.register(IlluminatorGameTest.class));
    }

    public QuantumIlluminator(Properties properties) { super(properties); }

    @Override protected MapCodec<QuantumIlluminator> codec() { return simpleCodec(QuantumIlluminator::new); }

    @Override protected BlockEntityType<? extends MultiblockControllerBlockEntity> controllerType() {
        return BE.get();
    }

    @Override public IlluminatorEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new IlluminatorEntity(pos, state);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.PAPER)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof IlluminatorEntity end) {
            var name = stack.get(DataComponents.CUSTOM_NAME);
            end.configure(name == null ? "" : name.getString().strip(), end.output());
            player.displayClientMessage(end.reading(), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof IlluminatorEntity end) {
            end.recheck();
            if (!end.isFormed()) return super.useWithoutItem(state, level, pos, player, hit);
            if (player.isShiftKeyDown()) end.configure(end.address(), !end.output());
            player.displayClientMessage(end.reading(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
