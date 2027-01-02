package com.cybersicilian.exile_tinkers.assembly;

import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.WorkpieceBlock;
import com.mojang.serialization.MapCodec;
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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Parts laid on a bench, being put together ({@link AssemblyBlockEntity}). {@link #FACING} points to the smith's
 * right when the first part was laid: the tool lies pointing away from them, and a blow's side is read across it.
 * Use it with a part to lay that part beside the others, with a hammer to strike the joint, with an empty hand to
 * turn to another tool the parts make; sneak-use it with an empty hand to take the parts back. Breaking it drops them.
 * A soft mallet ({@link #SOFT_MALLETS}, #2690) trues a seated head before it is driven ({@link AssemblyBlockEntity#tap}).
 */
public class AssemblyBlock extends BaseEntityBlock {
    public static final MapCodec<AssemblyBlock> CODEC = simpleCodec(AssemblyBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 3, 15);
    /** Soft mallets ({@code #exile_core:tools/soft_mallets}; the Tinkers soft mallet, #2333). */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> SOFT_MALLETS = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_core", "tools/soft_mallets"));

    public AssemblyBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.EAST));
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AssemblyBlockEntity(pos, state);
    }

    /** How far to the smith's right of the centre a hit landed, in blocks. */
    public static double offset(BlockState state, BlockPos pos, Vec3 hit) {
        Direction right = state.getValue(FACING);
        Vec3 off = hit.subtract(Vec3.atCenterOf(pos));
        return off.x * right.getStepX() + off.z * right.getStepZ();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        boolean mallet = stack.is(SOFT_MALLETS);
        if (!mallet && !stack.is(Forge.HAMMERS) && !(level.getBlockEntity(pos) instanceof AssemblyBlockEntity laid
                && ToolPlans.canLay(stack, laid.parts()))) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof AssemblyBlockEntity bench) {
            // A modifiable hammer can itself be the heir. Once the pair is laid the next blow seats it.
            if (com.cybersicilian.exile_tinkers.artefact.HeirloomPlans.accepts(stack, bench.parts())
                    || (mallet || stack.is(Forge.HAMMERS)) && !bench.joint().seated() && bench.preview().isEmpty()
                    && AssemblyNeeds.fitting(level, bench.parts(), stack)) {
                bench.add(server, stack);
            } else if (mallet) {
                if (bench.tap(server)) {
                    WorkpieceBlock.wear(server, hand, stack);
                }
            } else if (stack.is(Forge.HAMMERS)) {
                if (bench.strike(server, offset(state, pos, hit.getLocation()), level.getGameTime())) {
                    WorkpieceBlock.wear(server, hand, stack);
                }
            } else {
                bench.add(server, stack);
            }
        }
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer server
                && level.getBlockEntity(pos) instanceof AssemblyBlockEntity bench) {
            bench.cycle(server);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof AssemblyBlockEntity bench) {
            for (ItemStack part : bench.takeAll()) {
                Block.popResource(level, pos, part);
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(Assembly.BENCHES);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }
}
