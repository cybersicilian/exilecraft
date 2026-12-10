package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile.rules.pottery.ClayPattern;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Clay on the ground, being formed (By hand tab: clay forming). Sneak-use a clay ball on a flat top to lay it. Then:
 * use with clay in either hand to add a voxel where you aim, on the working layer; attack to pinch away the top voxel
 * of the column you aim at; with both hands empty, use the right half of the board (as you look at it) to step to the
 * next form and the left half to step back, as pages turn (#1842: where you point, not a sneak mode; #286: anything in
 * a hand, clay or not, never changes the form). Match the form exactly and it pops off
 * as the unfired piece. While any clay is laid, attacking pinches instead of breaking, in creative too; an empty
 * forming spot breaks like any block and hands back its clay.
 */
public class ClayFormingBlock extends BaseEntityBlock {
    public static final MapCodec<ClayFormingBlock> CODEC = simpleCodec(ClayFormingBlock::new);
    /** Before the block entity is there: a thin pad. One voxel is 2 px: 8 across, 8 layers to a block. */
    private static final VoxelShape PAD = box(0, 0, 0, 16, 1, 16);

    public ClayFormingBlock(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ClayFormingBlockEntity(pos, state); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return level.getBlockEntity(pos) instanceof ClayFormingBlockEntity be ? be.aimShape() : PAD;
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

    /** Laid clay can't be broken, only pinched away; an empty spot breaks normally. */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof ClayFormingBlockEntity be && !be.form().isEmpty()) return 0f;
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof ClayFormingBlockEntity be)) return;
        HitResult hr = player.pick(player.blockInteractionRange(), 1.0f, false);
        if (!(hr instanceof BlockHitResult bhr) || !bhr.getBlockPos().equals(pos)) return;
        int[] c = column(bhr, pos);
        be.pinch(c[0], c[1]);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(PotteryRegistry.CLAY)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof ClayFormingBlockEntity be && player instanceof ServerPlayer sp) {
            int[] c = column(hit, pos);
            be.add(sp, stack, c[0], c[1]);
        }
        return ItemInteractionResult.SUCCESS;
    }

    /**
     * Changes the form, only with both hands empty: forward on the right half of the board as you look at it, back on
     * the left ({@link #back}). Clay in the off hand passes on to that hand's add; any other held thing passes too, so
     * running out of clay can't switch the form under you.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof ClayFormingBlockEntity be && player instanceof ServerPlayer sp) {
            be.cycle(sp, back(player, pos, hit.getLocation()));
        }
        return InteractionResult.CONSUME;
    }

    /** Creative breaks at once and skips {@link #attack}: laid clay pinches there too, and only an empty spot breaks. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest,
                                       FluidState fluid) {
        if (player.getAbilities().instabuild && level.getBlockEntity(pos) instanceof ClayFormingBlockEntity be
                && !be.form().isEmpty()) {
            if (!level.isClientSide()) attack(state, level, pos, player);
            return false;
        }
        return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    /** Hands back the clay (laid and banked) when unfinished work is broken up. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide()
                && level.getBlockEntity(pos) instanceof ClayFormingBlockEntity be && !be.finished) {
            int balls = be.form().ballsBack();
            if (balls > 0) popResource(level, pos, new ItemStack(Items.CLAY_BALL, balls));
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    /**
     * Whether {@code at} is on the left half of the board as {@code player} looks at it: the board has no front, so its
     * halves are the looker's, as a book's pages are.
     */
    static boolean back(Player player, BlockPos pos, Vec3 at) {
        Vec3 look = player.getLookAngle();
        double dx = at.x - (pos.getX() + 0.5), dz = at.z - (pos.getZ() + 0.5);
        return dx * -look.z + dz * look.x < 0;   // (-look.z, look.x) points to the looker's right
    }

    /** The voxel column (x, z) under the point aimed at, nudged into the block from the face hit. */
    public static int[] column(BlockHitResult hit, BlockPos pos) {
        Vec3 n = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        Vec3 p = hit.getLocation().subtract(n.scale(0.01));
        int x = Mth.clamp(Mth.floor((p.x - pos.getX()) * ClayPattern.SIZE), 0, ClayPattern.SIZE - 1);
        int z = Mth.clamp(Mth.floor((p.z - pos.getZ()) * ClayPattern.SIZE), 0, ClayPattern.SIZE - 1);
        return new int[]{x, z};
    }
}
