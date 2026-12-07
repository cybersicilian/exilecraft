package com.cybersicilian.exile_tinkers.act0.knapping;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile.rules.knapping.KnapGrid;
import com.cybersicilian.exile_tinkers.act0.Act0;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A stone laid flat on the ground to knap: an 8x8 grid of chips, drawn by {@code client/KnapSurfaceRenderer}.
 * Use it with a stone in hand to strike off the chip you point at (each strike wears the hammerstone,
 * {@link HammerWear}); sneak-use it to turn to the next head ({@link KnapEvents}). Wood and bone are cut on a
 * carving instead ({@code act0/carving}). Two players can work one piece together. Breaking an untouched surface gives the stone back.
 */
public class KnapSurfaceBlock extends BaseEntityBlock {
    public static final MapCodec<KnapSurfaceBlock> CODEC = simpleCodec(KnapSurfaceBlock::new);
    /** The surface is two pixels thick: chips sit on a one-pixel bed. */
    public static final double HEIGHT = 2.0 / 16.0;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 2, 16);

    public KnapSurfaceBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new KnapSurfaceBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof KnapSurfaceBlockEntity surface)
                || !stack.is(Act0.HAMMERSTONES)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide && player instanceof ServerPlayer server) {
            int[] cell = cell(pos, hit.getLocation());
            if (surface.strike(server, cell[0], cell[1])) {
                HammerWear.strike(server, hand);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) Cue.no(sp, pos, Why.WRONG_TOOL);   // strike it with a stone in hand
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The chip (column, row) under a hit on the surface; north-west corner is (0, 0). */
    static int[] cell(BlockPos pos, Vec3 hit) {
        int x = Mth.clamp((int) Math.floor((hit.x - pos.getX()) * KnapGrid.SIZE), 0, KnapGrid.SIZE - 1);
        int z = Mth.clamp((int) Math.floor((hit.z - pos.getZ()) * KnapGrid.SIZE), 0, KnapGrid.SIZE - 1);
        return new int[]{x, z};
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && !player.isCreative()
                && level.getBlockEntity(pos) instanceof KnapSurfaceBlockEntity surface && surface.untouched()) {
            Block.popResource(level, pos, surface.source());
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }
}
