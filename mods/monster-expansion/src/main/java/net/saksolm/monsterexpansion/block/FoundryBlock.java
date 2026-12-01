package net.saksolm.monsterexpansion.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.saksolm.monsterexpansion.screen.FoundryMenu;

public class FoundryBlock extends HorizontalDirectionalBlock {
   public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

   public static final MapCodec<FoundryBlock> CODEC = simpleCodec(FoundryBlock::new);

   @Override
   protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
      return CODEC;
   }

   public FoundryBlock(Properties properties) {
      super(properties);
      this.registerDefaultState((BlockState)((BlockState)this.getStateDefinition().any()).setValue(FACING, Direction.NORTH));
   }

   public BlockState getStateForPlacement(BlockPlaceContext pContext) {
      Direction direction = pContext.getHorizontalDirection().getOpposite();
      Direction leftDirection = direction.getCounterClockWise();
      BlockPos secondaryPos = pContext.getClickedPos().relative(leftDirection);
      return pContext.getLevel().getBlockState(secondaryPos).canBeReplaced(pContext) ? (BlockState)this.defaultBlockState().setValue(FACING, direction) : null;
   }

   public void setPlacedBy(Level pLevel, BlockPos pPos, BlockState pState, LivingEntity pPlacer, ItemStack pStack) {
      if (!pLevel.isClientSide) {
         Direction direction = (Direction)pState.getValue(FACING);
         Direction leftDirection = direction.getCounterClockWise();
         BlockPos secondaryPos = pPos.relative(leftDirection);
         pLevel.setBlock(secondaryPos, (BlockState)((Block)ModBlocks.FOUNDRY_PLACEHOLDER.get()).defaultBlockState().setValue(FACING, direction), 3);
      }
   }

   public BlockState playerWillDestroy(Level pLevel, BlockPos pPos, BlockState pState, Player pPlayer) {
      if (!pLevel.isClientSide) {
         Direction direction = (Direction)pState.getValue(FACING);
         Direction leftDirection = direction.getCounterClockWise();
         BlockPos otherHalfPos = pPos.relative(leftDirection);
         if (pLevel.getBlockState(otherHalfPos).is((Block)ModBlocks.FOUNDRY_PLACEHOLDER.get())) {
            pLevel.destroyBlock(otherHalfPos, false);
         }
      }

      return super.playerWillDestroy(pLevel, pPos, pState, pPlayer);
   }

   public BlockState updateShape(
      BlockState pState, Direction pDirection, BlockState pNeighborState, LevelAccessor pLevel, BlockPos pCurrentPos, BlockPos pNeighborPos
   ) {
      Direction leftDirection = ((Direction)pState.getValue(FACING)).getCounterClockWise();
      return pDirection == leftDirection && !pNeighborState.is((Block)ModBlocks.FOUNDRY_PLACEHOLDER.get())
         ? Blocks.AIR.defaultBlockState()
         : super.updateShape(pState, pDirection, pNeighborState, pLevel, pCurrentPos, pNeighborPos);
   }

   public InteractionResult useWithoutItem(BlockState pState, Level pLevel, BlockPos pPos, Player pPlayer, BlockHitResult pHit) {
      if (!pLevel.isClientSide) {
         ((ServerPlayer)pPlayer).openMenu(

            new SimpleMenuProvider(
               (containerId, inventory, player) -> new FoundryMenu(containerId, inventory, ContainerLevelAccess.create(pLevel, pPos)),
               Component.translatable("screen.monsterexpansion.foundry")
            ),
            pPos
         );
      }

      return InteractionResult.SUCCESS;
   }

   public BlockState rotate(BlockState pState, Rotation pRotation) {
      return (BlockState)pState.setValue(FACING, pRotation.rotate((Direction)pState.getValue(FACING)));
   }

   public BlockState mirror(BlockState pState, Mirror pMirror) {
      return pState.rotate(pMirror.getRotation((Direction)pState.getValue(FACING)));
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> pBuilder) {
      pBuilder.add(new Property[]{FACING});
   }

   public VoxelShape getShape(BlockState pState, BlockGetter pLevel, BlockPos pPos, CollisionContext pContext) {
      return Shapes.block();
   }

   public VoxelShape getCollisionShape(BlockState pState, BlockGetter pLevel, BlockPos pPos, CollisionContext pContext) {
      return Shapes.block();
   }

   public VoxelShape getOcclusionShape(BlockState pState, BlockGetter pLevel, BlockPos pPos) {
      return Shapes.empty();
   }

   public PushReaction getPistonPushReaction(BlockState pState) {
      return PushReaction.DESTROY;
   }
}
