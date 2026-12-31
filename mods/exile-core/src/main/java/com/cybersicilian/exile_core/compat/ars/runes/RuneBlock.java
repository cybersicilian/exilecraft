package com.cybersicilian.exile_core.compat.ars.runes;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

public final class RuneBlock extends Block implements EntityBlock {
    static final BooleanProperty ACTIVE=BooleanProperty.create("active");
    static final IntegerProperty MARK=IntegerProperty.create("mark",0,Mark.values().length-1);
    static final IntegerProperty LINKS=IntegerProperty.create("links",0,15);
    RuneBlock() {
        super(Properties.ofFullCopy(Blocks.CHISELED_STONE_BRICKS).pushReaction(PushReaction.BLOCK)
            .lightLevel(s->s.getValue(ACTIVE)?14:s.getValue(BlockStateProperties.LIT)?7:0));
        registerDefaultState(defaultBlockState().setValue(ACTIVE,false).setValue(MARK,0).setValue(LINKS,0).setValue(BlockStateProperties.LIT,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
        b.add(BlockStateProperties.LIT,ACTIVE,MARK,LINKS);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new RuneEntity(pos,state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState s,BlockEntityType<T> type) {
        if(level.isClientSide || type!=Runes.TYPE.get()) return null;
        return (l,p,b,be)->{if(be instanceof RuneEntity rune) rune.tick();};
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState s,Level l,BlockPos pos,
            Player player,InteractionHand hand,BlockHitResult hit) {
        if(hand!=InteractionHand.MAIN_HAND || stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(player instanceof ServerPlayer p && l.getBlockEntity(pos) instanceof RuneEntity rune) rune.use(p,stack);
        return ItemInteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player player,BlockHitResult hit) {
        if(player instanceof ServerPlayer p && l.getBlockEntity(pos) instanceof RuneEntity rune) rune.use(p,ItemStack.EMPTY);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override protected void onRemove(BlockState state,Level level,BlockPos pos,BlockState after,boolean moving) {
        if(!after.is(this) && !level.isClientSide && level.getBlockEntity(pos) instanceof RuneEntity rune)
            Containers.dropItemStack(level,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,rune.removeSpell());
        super.onRemove(state,level,pos,after,moving);
    }
}
