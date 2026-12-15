package com.cybersicilian.exile_tinkers.vise;

import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.WorkpieceBlock;
import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.part.Turned;
import java.util.List;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The gunsmith's vise ({@link Vise}): a bench vise whose jaws run across {@link #FACING}. Parts, not sneak modes
 * (#1842): with an empty hand, the {@link #WORK} between the jaws gives back the laid fitting, else the last one seated;
 * the {@link #JAWS} (and the rest of it) open to give back what is clamped.
 */
public class ViseBlock extends BaseEntityBlock implements Part.Parted {
    public static final MapCodec<ViseBlock> CODEC = simpleCodec(ViseBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    static final String WORK = "work";
    static final String JAWS = "jaws";
    /** As it faces north: the gap between the jaws (z 6 to 10) and what is clamped over it, then the rest. */
    private static final List<Part> PARTS = List.of(Part.of(WORK, 3, 4, 6, 13, 14, 10), Part.of(JAWS, 0, 0, 0, 16, 16, 16));
    private static final VoxelShape[] SHAPES = Turned.shapes(Shapes.or(Block.box(2, 0, 2, 14, 4, 14), Block.box(4, 4, 3, 12, 10, 13)));

    public ViseBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(FACING).get2DDataValue()];
    }

    @Override
    public List<Part> parts(BlockState state) {
        return PARTS;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ViseBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ViseBlockEntity vise)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.is(com.cybersicilian.exile_tinkers.registry.TinkersItems.STARFORGE_PLATE.get())) {
            if (level.isClientSide) {
                return ItemInteractionResult.SUCCESS;
            }
            if (player instanceof ServerPlayer server) {
                vise.setStarforge(server, stack);
            }
            return ItemInteractionResult.SUCCESS;
        }
        if (com.cybersicilian.exile_tinkers.registry.TinkersItems.echoCoreOf(stack) >= 0) { // an Echo Core (#3454)
            if (!level.isClientSide && player instanceof ServerPlayer server) {
                vise.setCore(server, stack);
            }
            return ItemInteractionResult.SUCCESS;
        }
        boolean hammer = stack.is(Forge.HAMMERS) && !vise.clamped().isEmpty();
        if (!hammer && !vise.takes(stack)) {
            // A Starforge short of a core shows which one it wants instead of passing the use on.
            if (!level.isClientSide && player instanceof ServerPlayer server && vise.wantsCore(server, stack)) {
                return ItemInteractionResult.SUCCESS;
            }
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer server) {
            if (hammer) {
                if (vise.strike(server)) {
                    WorkpieceBlock.wear(server, hand, stack);
                }
            } else if (vise.clamped().isEmpty()) {
                vise.clamp(server, stack);
            } else {
                vise.lay(server, stack);
            }
        }
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer server
                && level.getBlockEntity(pos) instanceof ViseBlockEntity vise) {
            ItemStack back = Part.is(WORK, state, pos, hit.getLocation()) ? vise.takeLast(server) : vise.unclamp(server);
            if (!back.isEmpty() && !player.getInventory().add(back)) {
                player.drop(back, false);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ViseBlockEntity vise) {
            for (ItemStack stack : vise.takeAll()) {
                Block.popResource(level, pos, stack);
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
