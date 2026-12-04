package com.cybersicilian.exile_primal.sculpt;

import com.cybersicilian.exile_primal.Worksite;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Stock being sculpted on the ground (clay forming). Sneak-use a clay ball on a flat top to lay it. Then: use with
 * the stock to add a voxel where you aim, on the working layer; attack (or sneak-use with an empty hand) to take back
 * the top voxel of the column you aim at; use with an empty hand to step through the patterns (ghost outline). Match
 * the pattern exactly and the piece pops off. While anything is laid, attacking takes a voxel instead of breaking.
 */
public class SculptBlock extends BaseEntityBlock {
    public static final MapCodec<SculptBlock> CODEC = simpleCodec(SculptBlock::new);
    private static final VoxelShape[] SHAPES = new VoxelShape[9];

    static {
        for (int i = 0; i <= 8; i++) {
            SHAPES[i] = box(0, 0, 0, 16, Math.max(1, i * 2), 16);
        }
    }

    public SculptBlock(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SculptBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (level.getBlockEntity(pos) instanceof SculptBlockEntity be) {
            return SHAPES[Mth.clamp(be.outlineLayers(), 1, 8)];
        }
        return SHAPES[1];
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }

    /** Laid stock can't be broken, only taken back voxel by voxel; an empty spot breaks normally. */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof SculptBlockEntity be && !be.form().isEmpty()) {
            return 0f;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof SculptBlockEntity be)) {
            return;
        }
        HitResult hr = player.pick(player.blockInteractionRange(), 1.0f, false);
        if (!(hr instanceof BlockHitResult bhr) || !bhr.getBlockPos().equals(pos)) {
            return;
        }
        int[] c = Worksite.column(bhr, pos);
        be.take(c[0], c[1]);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof SculptBlockEntity be) || !be.isStock(stack)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            int[] c = Worksite.column(hit, pos);
            be.add(sp, stack, c[0], c[1]);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof SculptBlockEntity be && player instanceof ServerPlayer sp) {
            if (sp.isShiftKeyDown()) {
                int[] c = Worksite.column(hit, pos);
                be.take(c[0], c[1]);
            } else {
                be.cycle(sp);
            }
        }
        return InteractionResult.CONSUME;
    }

    /** Hands back the stock (laid and banked) when unfinished work is broken up. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide()
                && level.getBlockEntity(pos) instanceof SculptBlockEntity be && !be.finished) {
            ItemStack back = be.giveBack();
            if (!back.isEmpty()) {
                popResource(level, pos, back);
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
