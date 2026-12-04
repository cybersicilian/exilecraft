package com.cybersicilian.exile_primal.carve;

import com.cybersicilian.exile_primal.Worksite;
import com.cybersicilian.exile_primal.api.PrimalHooks;
import com.cybersicilian.exile_primal.data.PrimalTables;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A piece being carved, drawn voxel by voxel by {@code client/VoxelRenderer}. Use the surface's tool on it to take the
 * top voxel of the column you aim at (each stroke wears the tool); sneak-use it to turn to the next pattern
 * ({@link CarveEvents}). Two players can work one piece together. Breaking an untouched piece gives the stock back.
 */
public class CarveBlock extends BaseEntityBlock {
    public static final MapCodec<CarveBlock> CODEC = simpleCodec(CarveBlock::new);
    /** One voxel is 2 px: 8 across, up to 8 layers to a block. */
    private static final VoxelShape[] SHAPES = new VoxelShape[9];

    static {
        for (int i = 0; i <= 8; i++) {
            SHAPES[i] = Block.box(0, 0, 0, 16, Math.max(1, i * 2), 16);
        }
    }

    public CarveBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (level.getBlockEntity(pos) instanceof CarveBlockEntity be) {
            return SHAPES[Math.max(1, Math.min(8, be.height()))];
        }
        return SHAPES[1];
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CarveBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CarveBlockEntity carving)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        PrimalTables.Surface surface = PrimalTables.surface(carving.surfaceId());
        Optional<PrimalTables.Tool> tool = surface == null || surface.tool() == null ? Optional.empty()
                : PrimalTables.tool(stack, surface.tool());
        if (tool.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide && player instanceof ServerPlayer server) {
            int[] cell = Worksite.column(hit, pos);
            if (carving.strike(server, cell[0], cell[1])) {
                Worksite.wear(server, hand, tool.get().uses());
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer server) {
            PrimalHooks.feedback().no(server, pos);   // work it with its tool in hand
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && !player.isCreative()
                && level.getBlockEntity(pos) instanceof CarveBlockEntity carving && !carving.spent && carving.untouched()) {
            Block.popResource(level, pos, carving.source());
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** A piece laid flat needs something under it; a block worked in place stands where it was. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof CarveBlockEntity carving) {
            PrimalTables.Surface s = PrimalTables.surface(carving.surfaceId());
            if (s != null && s.lay() == PrimalTables.Lay.BLOCK) {
                return true;
            }
        }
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
