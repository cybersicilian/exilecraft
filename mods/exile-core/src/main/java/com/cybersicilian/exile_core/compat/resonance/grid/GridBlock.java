package com.cybersicilian.exile_core.compat.resonance.grid;

import com.cybersicilian.exile.rules.spellcraft.ResonanceSources.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;

/** One block per source. The top and the lit band identify the job and recent activity at walking distance. */
final class GridBlock extends Block implements EntityBlock {
    final Kind kind;
    GridBlock(Kind kind){
        super(Properties.of().strength(3.5f,6).sound(SoundType.COPPER).requiresCorrectToolForDrops()
                .pushReaction(PushReaction.BLOCK).lightLevel(s->s.getValue(LIT)?7:0));
        this.kind=kind;
        registerDefaultState(defaultBlockState().setValue(LIT,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(LIT);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext context){
        if(!context.getLevel().isClientSide && (!(context.getPlayer() instanceof ServerPlayer p)
                || !ResonanceWorks.allowed(p,kind)))return null;
        return defaultBlockState();
    }
    @Override public void setPlacedBy(Level world,BlockPos pos,BlockState s,LivingEntity owner,ItemStack stack){
        super.setPlacedBy(world,pos,s,owner,stack);
        if(owner instanceof ServerPlayer p && ResonanceWorks.allowed(p,kind)
                && world.getBlockEntity(pos) instanceof GridEntity cell)cell.bind(p);
    }
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new GridEntity(p,s);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type){
        return level.isClientSide || type!=ResonanceWorks.TYPE.get()?null:
                (l,p,s,entity)->{if(entity instanceof GridEntity cell)cell.tick();};
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState s,Level level,BlockPos pos,
            Player player,InteractionHand hand,BlockHitResult hit){
        if(hand!=InteractionHand.MAIN_HAND || stack.isEmpty())return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof GridEntity cell)
            cell.use(p,stack,hit.getDirection());
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if(player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof GridEntity cell)
            cell.use(p,ItemStack.EMPTY,hit.getDirection());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
