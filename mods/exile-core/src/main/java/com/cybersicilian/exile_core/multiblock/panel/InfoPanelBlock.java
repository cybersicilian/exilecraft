package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/** A paid Operator Panel mounted away from a frame. Empty hand changes only this display.
 * Wire and wrench use goes through to the regular block/item interactions. */
public final class InfoPanelBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final MapCodec<InfoPanelBlock> CODEC = simpleCodec(InfoPanelBlock::new);

    public InfoPanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(FACING); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING,ctx.getHorizontalDirection().getOpposite());
    }
    @Override protected BlockState rotate(BlockState state, Rotation turn) {
        return state.setValue(FACING,turn.rotate(state.getValue(FACING)));
    }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
    @Override public BlockEntity newBlockEntity(BlockPos at, BlockState state) {
        return new InfoPanelEntity(at,state);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                            BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, FormRegistry.INFO_BE.get(), InfoPanelEntity::tick);
    }
    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof InfoPanelEntity panel ? panel.view().analog() : 0;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                          Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || hit.getDirection() != state.getValue(FACING))
            return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !sp.isAlive() || sp.isSpectator() || !sp.mayBuild()
                || !sp.canInteractWithBlock(pos,0) || !server.mayInteract(sp,pos)
                || !(level.getBlockEntity(pos) instanceof InfoPanelEntity panel) || panel.isRemoved())
            return InteractionResult.FAIL;
        var center=net.minecraft.world.phys.Vec3.atCenterOf(pos);
        var point=DisplayKeys.Point.project(state.getValue(FACING),sp.getEyePosition().subtract(center),hit.getLocation().subtract(center));
        panel.press(server,point,sp.isShiftKeyDown());
        var view = panel.view();
        var link = view.link();
        var page = view.page();
        var text = link.reading() == null ? Component.translatable("exile_core.display."+link.status().id())
                : !link.reading().supports(page) ? Component.translatable("exile_core.display.missing")
                : Component.translatable("exile_core.display.page."+page.id());
        sp.displayClientMessage(Component.translatable("exile_core.display.detent",
                Component.translatable("exile_core.display.channel."+view.tuning().channel().id()), text),true);
        return InteractionResult.CONSUME;
    }
}
