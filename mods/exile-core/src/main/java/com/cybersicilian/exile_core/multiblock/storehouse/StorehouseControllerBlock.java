package com.cybersicilian.exile_core.multiblock.storehouse;

import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlock;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.part.Turned;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The storehouse's controller: set into the wall of a storehouse built to {@code data/exile_core/exile/multiblocks/storehouse.json}.
 * A tally desk: its abacus beads slide over as the stores fill, its tags hang out once the storehouse stands, and using it
 * rings its bell while it counts the walls again.
 */
public final class StorehouseControllerBlock extends MultiblockControllerBlock {
    public static final MapCodec<StorehouseControllerBlock> CODEC = simpleCodec(StorehouseControllerBlock::new);

    private static final VoxelShape[] SHAPES = Turned.shapes(Shapes.or(box(0, 0, 0, 16, 8, 16), box(0, 8, 7, 16, 16, 16)));

    public StorehouseControllerBlock(Properties props) { super(props); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[state.getValue(FACING).get2DDataValue()];
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) { return Shapes.block(); }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack sample,
            BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (!sample.isEmpty() && !player.isShiftKeyDown() && !player.isCreative()
                && level.getBlockEntity(pos) instanceof StorehouseControllerBlockEntity desk
                && state.getValue(FORMED) && desk.definition()
                        .map(def -> StorehouseConfig.orderLimit(def, level.getBlockState(pos.above())) > 0).orElse(false)) {
            if (level.isClientSide()) return net.minecraft.world.ItemInteractionResult.SUCCESS;
            if (player instanceof net.minecraft.server.level.ServerPlayer sp && desk.order(sp, sample))
                return net.minecraft.world.ItemInteractionResult.CONSUME;
        }
        return super.useItemOn(sample, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof StorehouseControllerBlockEntity be) be.ring();
        var result = super.useWithoutItem(state, level, pos, player, hit);
        if (player instanceof ServerPlayer sp && player.getMainHandItem().isEmpty()) MachinePanels.open(sp, pos);
        return result;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected BlockEntityType<? extends MultiblockControllerBlockEntity> controllerType() { return StorehouseRegistry.CONTROLLER_BE.get(); }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new StorehouseControllerBlockEntity(pos, state); }
}
