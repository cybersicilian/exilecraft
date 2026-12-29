package com.cybersicilian.exile_core.storage;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A full-sized crate of loose items, or a pile of one kind of block in a stockpile cell, up to {@code per_cell} (8): drawn as half-size copies of the
 * block, two by two by two, bottom layer first. Made by using a block on the same block standing in a stockpile
 * ({@link StockpileEvents}); using more adds to it; breaking it takes one back at a time. If it goes any other way
 * (an explosion, a piston, the stockpile tidied away) the blocks it holds spill as items.
 */
public final class StockpilePileBlock extends BaseEntityBlock {
    public static final MapCodec<StockpilePileBlock> CODEC = simpleCodec(StockpilePileBlock::new);
    private static final VoxelShape HALF = box(0, 0, 0, 16, 8, 16);

    public StockpilePileBlock(Properties props) { super(props); }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    /** Drawn only by {@code PileRenderer}. */
    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return level.getBlockEntity(pos) instanceof StockpilePileBlockEntity p && !p.isCrate() && p.count() <= 4 ? HALF : Shapes.block();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new StockpilePileBlockEntity(pos, state); }

    /** Breaking takes one block back while more than one is left; the last one goes with the pile. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        if (!(level.getBlockEntity(pos) instanceof StockpilePileBlockEntity pile) || pile.count() <= 1) {
            if (!level.isClientSide() && player instanceof net.minecraft.server.level.ServerPlayer sp
                    && !player.getAbilities().instabuild
                    && level.getBlockEntity(pos) instanceof StockpilePileBlockEntity lastPile && lastPile.count() == 1) {
                ItemStack last = lastPile.contents();
                com.cybersicilian.exile_core.api.ExileServices.crimes().lifted(
                        (net.minecraft.server.level.ServerLevel) level, pos, sp, last);
                lastPile.take(1);
                if (!player.getInventory().add(last)) Block.popResource(level, pos, last);
            }
            return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        }
        if (!level.isClientSide()) {
            ItemStack one = pile.one();
            if (player instanceof net.minecraft.server.level.ServerPlayer sp && !player.getAbilities().instabuild) {
                com.cybersicilian.exile_core.api.ExileServices.crimes().lifted(
                        (net.minecraft.server.level.ServerLevel) level, pos, sp, one);
            }
            pile.take(1);
            if (!player.getAbilities().instabuild && !player.getInventory().add(one)) Block.popResource(level, pos, one);
            SoundType s = !pile.isCrate() && pile.item() instanceof BlockItem bi
                    ? bi.getBlock().defaultBlockState().getSoundType() : SoundType.WOOD;
            level.playSound(null, pos, s.getBreakSound(), SoundSource.BLOCKS, (s.getVolume() + 1f) / 2f, s.getPitch() * 0.8f);
        }
        return false;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof StockpilePileBlockEntity pile) {
            ItemStack left = pile.contents();
            pile.take(pile.count());
            while (!left.isEmpty()) Block.popResource(level, pos, left.split(left.getMaxStackSize()));
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
