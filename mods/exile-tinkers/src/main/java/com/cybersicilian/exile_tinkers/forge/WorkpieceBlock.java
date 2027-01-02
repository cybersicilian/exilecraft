package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile_tinkers.forge.trip.HammerMotion;

import com.cybersicilian.exile_tinkers.act0.Act0;
import com.cybersicilian.exile_tinkers.act0.knapping.HammerWear;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Metal lying on an anvil, being worked ({@link WorkpieceBlockEntity}). The part's sprite is chalked across the whole
 * face, 16 by 16, and a hammer blow lands on the pixel it hits ({@link com.cybersicilian.exile.rules.forging.DrawGrid}).
 * {@link #FACING} points to the smith's right when it was laid down; the sprite lies as they see it. Use it with more
 * of the same ingot to add metal before the first blow; sneak-use to turn the part wheel, or with an empty hand to
 * lift the piece (work and heat stay on it). Breaking it drops the piece.
 */
public class WorkpieceBlock extends BaseEntityBlock {
    public static final MapCodec<WorkpieceBlock> CODEC = simpleCodec(WorkpieceBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** Only hot work needs a light check. */
    public static final BooleanProperty GLOWING = BooleanProperty.create("glowing");
    /** Glowing from here up, about where steel turns a dull red. */
    public static final double GLOW_AT = 550.0;
    // The hit plane and the chalk must coincide. Even one pixel of height can move an oblique blow a cell.
    public static final float FACE = 1f / 16f + 0.006f;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, FACE * 16, 16);

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                           BlockEntityType<T> type) {
        if (level.isClientSide() || !state.getValue(GLOWING)) return null;
        return createTickerHelper(type, Forge.WORKPIECE_ENTITY.get(), (world, at, block, entity) -> {
            long now = world.getGameTime();
            if (now % 10 == 0 && Heat.of(entity.piece(), now) < GLOW_AT) {
                world.setBlock(at, block.setValue(GLOWING, false), Block.UPDATE_ALL);
                SmithyPanel.refresh(world, at.below());
            }
        });
    }

    public WorkpieceBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.EAST)
                .setValue(GLOWING, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, GLOWING);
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
        return new WorkpieceBlockEntity(pos, state);
    }

    /** The way the smith faced when the piece was laid: the sprite's top lies that way. */
    public static Direction smithFacing(BlockState state) {
        return state.getValue(FACING).getCounterClockWise();
    }

    /** The sprite pixel a hit lands on. */
    public static int[] pixel(BlockState state, BlockPos pos, Vec3 hit) {
        return PixelFace.pixel(smithFacing(state), pos, hit);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer server) || !(level.getBlockEntity(pos) instanceof WorkpieceBlockEntity piece)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        long now = level.getGameTime();
        if (stack.is(Forge.HAMMERS)) {
            if (piece.chalk(server, now)) return ItemInteractionResult.SUCCESS;
            int[] at = pixel(state, pos, hit.getLocation());
            var forge = HammerMotion.owner(level, pos, piece.hub());
            var metal = forge == null ? ItemStack.EMPTY : piece.piece().copy();
            WorkpieceBlockEntity.Strike result = piece.blow(server, at[0], at[1], now);
            if (result != WorkpieceBlockEntity.Strike.NONE) {
                HammerMotion.impact(forge, metal, result, at[0], at[1], smithFacing(state), false);
                wear(server, hand, stack);
            }
            return ItemInteractionResult.SUCCESS;
        }
        if (piece.add(server, stack, now) || piece.fold(server, stack, now)) {
            return ItemInteractionResult.SUCCESS;
        }
        piece.glance(server, now);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof WorkpieceBlockEntity piece) {
            piece.glance(server, level.getGameTime());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * A strike or a cut wears what did it: a Tinkers tool through Tinkers; a hammerstone, or a bare knapped blade, through
     * knapping's wear.
     */
    public static void wear(ServerPlayer player, InteractionHand hand, ItemStack hammer) {
        if (player.getAbilities().instabuild) {
            return;
        }
        if (hammer.getItem() instanceof IModifiable && ToolStack.isInitialized(hammer)) {
            ToolDamageUtil.damageAnimated(ToolStack.from(hammer), 1, player, hand);
        } else if (hammer.is(Act0.HAMMERSTONES)) {
            HammerWear.strike(player, hand);
        } else if (hammer.is(Act0.BARE_BLADES)) {
            HammerWear.wear(player, hand, HammerWear.BLADE_USES);
        } else if (hammer.isDamageableItem()) {
            hammer.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof WorkpieceBlockEntity piece) {
            ItemStack left = piece.takePiece();
            if (!left.isEmpty()) {
                Block.popResource(level, pos, left);
            }
        }
        super.onRemove(state, level, pos, newState, moved);
        if (!state.is(newState.getBlock())) SmithyPanel.refresh(level, pos.below());   // the piece is off: the anvil's plate (#2589)
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return !level.getBlockState(pos.below()).isAir();
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !canSurvive(state, level, pos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }
}
