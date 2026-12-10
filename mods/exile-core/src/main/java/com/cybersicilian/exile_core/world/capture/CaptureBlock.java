package com.cybersicilian.exile_core.world.capture;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
 * A cistern, dew cairn or well (#475): the place sets the rate and the rate is shown. Placing one tells you what this
 * spot gives; a bucket fills a cistern or takes water from any of them; a bare hand reads what it holds.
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

    /** The site survey: placing it says what this spot gives. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        if (by instanceof ServerPlayer p) p.displayClientMessage(Catch.rateLine(kind, Catch.rate(kind, level, pos)), true);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())
                ? ItemInteractionResult.sidedSuccess(level.isClientSide) : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** A bare hand reads the block: its water, its rate, and for a well what the aquifer holds. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel sl && player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof CaptureBlockEntity be) {
            Component line = Component.translatableWithFallback("exile_core.water.holds", "%s of %s mB. ", be.stored(),
                    com.cybersicilian.exile.rules.WaterCapture.TANK_MB).append(Catch.rateLine(kind, Catch.rate(kind, level, pos)));
            if (kind == CaptureKind.WELL)
                line = line.copy().append(Component.translatableWithFallback("exile_core.water.table", " (water table %s%%)",
                        Math.round(com.cybersicilian.exile.rules.WaterCapture.tableLevel(be.aquiferMb(sl)) * 100)));
            p.displayClientMessage(line, true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
