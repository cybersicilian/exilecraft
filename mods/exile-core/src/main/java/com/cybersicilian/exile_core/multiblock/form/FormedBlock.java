package com.cybersicilian.exile_core.multiblock.form;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;

/**
 * What every cell of a formed machine shares (#2298): it is drawn by the master ({@link FormedMasterRenderer}), digs
 * and sounds like the block it was, sends uses to the machine's behaviour with the part under the crosshair, and
 * unforms the machine when it goes, by a player, an explosion or anything else.
 */
public abstract class FormedBlock extends BaseEntityBlock {
    /**
     * Whether the block the cell was let light through (glass, a trapdoor, a campfire), set as the machine forms. A
     * clear cell passes sky and block light like the glass it was; any other cell stops light like the wall it was, so
     * a formed greenhouse roof still lights its beds and a formed kiln wall still keeps the dark in.
     */
    public static final BooleanProperty CLEAR = BooleanProperty.create("clear");
    /**
     * Whether the block the cell was stood in still water (a waterlogged fence in a weir), set as the machine forms. The
     * cell keeps that water while formed, so the river around it doesn't drain (#2598); a bucket can't take it, and the
     * block that comes back on unforming carries its own waterlogging.
     */
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    protected FormedBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(CLEAR, false).setValue(WATERLOGGED, false));
    }

    /** The state a cell takes when {@code was} forms into it. */
    public static BlockState formedFrom(BlockState formed, BlockState was, BlockGetter level, BlockPos pos) {
        return formed.setValue(CLEAR, was.propagatesSkylightDown(level, pos) || was.getLightBlock(level, pos) == 0)
                .setValue(WATERLOGGED, was.getFluidState().is(Fluids.WATER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(CLEAR, WATERLOGGED); }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) { return state.getValue(CLEAR); }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(CLEAR) ? 0 : level.getMaxLightLevel();
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    /** Kept water flows on to its neighbours as a waterlogged block's does. */
    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos from) {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, dir, neighbour, level, pos, from);
    }

    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return FormedParts.master(level, pos).map(m -> Fittings.signal(m, pos)).orElse(0);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        BlockState was = FormedParts.originalState(level, pos);
        return was.isAir() || was.getBlock() instanceof FormedBlock ? super.getDestroyProgress(state, player, level, pos)
                : was.getDestroyProgress(player, level, pos);
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        BlockState was = FormedParts.originalState(level, pos);
        return was.isAir() || was.getBlock() instanceof FormedBlock ? super.getSoundType(state, level, pos, entity) : was.getSoundType();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        return FormService.use(level, pos, player, hand, stack, hit);
    }

    /** A player breaks the cell: the rest of the frame comes back and this cell's own block drops as if mined. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        if (FormedParts.isFormed(state) && level instanceof ServerLevel server && FormUnform.broken(server, pos, player))
            return level.setBlock(pos, fluid.createLegacyBlock(), UPDATE_ALL);
        return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    /** Anything else took the cell (an explosion, a command): unform the same way, with no tool. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (FormedParts.isFormed(state) && !state.is(newState.getBlock()) && level instanceof ServerLevel server) FormUnform.lost(server, pos);
        super.onRemove(state, level, pos, newState, moved);
    }
}
