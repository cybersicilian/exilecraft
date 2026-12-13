package com.cybersicilian.exile_core.world.irrigation;

import com.cybersicilian.exile_core.cue.Cue;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidUtil;

/**
 * An olla or a drip line (#475 steps 3 and 4): set in the ground at the field's level, it holds water and keeps the
 * farmland round it moist. A bucket fills it, a bare hand glances what it holds; a drip line also takes pipes and a
 * dissolved amendment ({@link Irrigators}).
 */
public final class WatererBlock extends BaseEntityBlock {
    /** Which waterer: the olla sips, the drip line pays the whole draw and feeds the soil. */
    public enum Kind { OLLA, DRIP_LINE }

    private final Kind kind;
    private final VoxelShape shape;

    public WatererBlock(Properties props, Kind kind, VoxelShape shape) {
        super(props);
        this.kind = kind;
        this.shape = shape;
    }

    public Kind kind() { return kind; }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Irrigation blocks are registered in code, not data");
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return shape; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new WatererBlockEntity(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Irrigators.BE.get(), WatererBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())
                ? ItemInteractionResult.sidedSuccess(level.isClientSide) : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** A bare hand glances the water held; a drip line carrying a dissolved amendment shows bone meal beside the dial. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof WatererBlockEntity be) {
            ItemStack shows = be.doses() > 0 ? new ItemStack(Items.BONE_MEAL) : be.stored() > 0 ? new ItemStack(Items.WATER_BUCKET) : ItemStack.EMPTY;
            Cue.glance(p, pos, Cue.Gauge.WATER, (double) be.stored() / WatererBlockEntity.TANK_MB, shows);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
