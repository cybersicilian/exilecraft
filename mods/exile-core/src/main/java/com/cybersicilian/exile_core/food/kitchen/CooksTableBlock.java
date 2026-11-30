package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile_core.food.ExileFood;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Cook's Table, the kitchen's hub (food tab: Building a kitchen). It reads every appliance that touches it or
 * touches one that does. Right-click to open the recipe rack (the one menu, for choosing: a pick cooks the dish);
 * sneak-right-click with an empty hand to cook the last dish again.
 */
public final class CooksTableBlock extends BaseEntityBlock {
    public static final MapCodec<CooksTableBlock> CODEC = simpleCodec(CooksTableBlock::new);

    public CooksTableBlock(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CooksTableBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ExileFood.COOKS_TABLE_BE.get(), CooksTableBlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof CooksTableBlockEntity table) {
            boolean cook = sp.isShiftKeyDown() && sp.getMainHandItem().isEmpty();
            if (cook) table.cook(sp);
            else table.openRack(sp);
        }
        return InteractionResult.CONSUME;
    }
}
