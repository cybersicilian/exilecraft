package com.cybersicilian.exile_core.world.capture;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile.rules.WaterCapture;
import com.cybersicilian.exile_core.cue.Cue;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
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
 * A cistern, dew cairn or well (#475): the place sets the rate and the rate is glanced via a dial. Placing one shows
 * what this spot gives; a bucket fills a cistern or takes water from any of them; a bare hand glances what it holds.
 */
public final class CaptureBlock extends BaseEntityBlock {
    private final CaptureKind kind;
    private final VoxelShape shape;

    public CaptureBlock(Properties props, CaptureKind kind, VoxelShape shape) {
        super(props);
        this.kind = kind;
        this.shape = shape;
    }

    public CaptureKind kind() { return kind; }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Water-capture blocks are registered in code, not data");
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return shape; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CaptureBlockEntity(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, WaterCaptureBlocks.BE.get(), CaptureBlockEntity::serverTick);
    }

    /** The site survey: placing it glances a FILL gauge at the spot's rate share. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        if (by instanceof ServerPlayer p) {
            if (kind == CaptureKind.WELL && level.getBlockEntity(pos) instanceof CaptureBlockEntity be) {
                be.pumpRate(ExileSkills.bonus(p, "hydrology.well_yield"));
            }
            Cue.glance(p, pos, Cue.Gauge.FILL, Math.min(1.0, (double) Catch.rate(kind, level, pos) / WaterCapture.TANK_MB),
                    new ItemStack(Items.WATER_BUCKET));
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())
                ? ItemInteractionResult.sidedSuccess(level.isClientSide) : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** A bare hand glances the block's stored water dial. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof CaptureBlockEntity be) {
            Cue.glance(p, pos, Cue.Gauge.WATER, (double) be.stored() / WaterCapture.TANK_MB,
                    be.stored() > 0 ? new ItemStack(Items.WATER_BUCKET) : ItemStack.EMPTY);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
