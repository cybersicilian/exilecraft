package net.saksolm.monsterexpansion.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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

public class FoundryPlaceholderBlock extends Block {
   public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

   public FoundryPlaceholderBlock(Properties properties) {
      super(properties);
      this.registerDefaultState((BlockState)((BlockState)this.getStateDefinition().any()).setValue(FACING, Direction.NORTH));
   }

   public VoxelShape getShape(BlockState pState, BlockGetter pLevel, BlockPos pPos, CollisionContext pContext) {
      return Shapes.block();
   }

   public VoxelShape getCollisionShape(BlockState pState, BlockGetter pLevel, BlockPos pPos, CollisionContext pContext) {
      return Shapes.block();
   }

   public PushReaction getPistonPushReaction(BlockState pState) {
      return PushReaction.DESTROY;
   }

   public BlockState updateShape(
      BlockState pState, Direction pDirection, BlockState pNeighborState, LevelAccessor pLevel, BlockPos pCurrentPos, BlockPos pNeighborPos
   ) {
      Direction mainBlockDirection = ((Direction)pState.getValue(FACING)).getClockWise();
      BlockPos mainBlockPos = pCurrentPos.relative(mainBlockDirection);
      return !pLevel.getBlockState(mainBlockPos).is((Block)ModBlocks.FOUNDRY.get())
         ? Blocks.AIR.defaultBlockState()
         : super.updateShape(pState, pDirection, pNeighborState, pLevel, pCurrentPos, pNeighborPos);
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> pBuilder) {
      pBuilder.add(new Property[]{FACING});
   }

   public InteractionResult useWithoutItem(BlockState pState, Level pLevel, BlockPos pPos, Player pPlayer, BlockHitResult pHit) {
      Direction mainBlockDirection = ((Direction)pState.getValue(FACING)).getOpposite();
      BlockPos mainPos = pPos.relative(mainBlockDirection);
      return pLevel.getBlockState(mainPos).is((Block)ModBlocks.FOUNDRY.get())
         ? pLevel.getBlockState(mainPos).useWithoutItem(pLevel, pPlayer, pHit)
         : InteractionResult.PASS;
   }

   public BlockState playerWillDestroy(Level pLevel, BlockPos pPos, BlockState pState, Player pPlayer) {
      Direction mainBlockDirection = ((Direction)pState.getValue(FACING)).getOpposite();
      BlockPos mainBlockPos = pPos.relative(mainBlockDirection);
      BlockState mainBlockState = pLevel.getBlockState(mainBlockPos);
      if (mainBlockState.is((Block)ModBlocks.FOUNDRY.get())) {
         pLevel.destroyBlock(mainBlockPos, false);
      }

      return super.playerWillDestroy(pLevel, pPos, pState, pPlayer);
   }
}
