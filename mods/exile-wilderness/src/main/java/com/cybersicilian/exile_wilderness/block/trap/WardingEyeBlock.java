package com.cybersicilian.exile_wilderness.block.trap;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A warding eye (#1878, magical): a carved eye that wakes when what it watches changes and gives a pulse from its back,
 * as an observer does, so a temple's tripwire sensors and pulse clocks keep working. A wand of the pack's magic dispels
 * it: it closes and gives no signal again.
 */
public class WardingEyeBlock extends ObserverBlock {
    public static final MapCodec<ObserverBlock> CODEC = simpleCodec(WardingEyeBlock::new);

    public WardingEyeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(Traps.DISARMED, false));
    }

    @Override
    public MapCodec<ObserverBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(Traps.DISARMED);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        return Traps.disarm(stack, state.setValue(POWERED, false), level, pos, Traps.DISPELS, SoundEvents.ENDER_EYE_DEATH);
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return state.getValue(Traps.DISARMED) ? 0 : super.getSignal(state, level, pos, side);
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return state.getValue(Traps.DISARMED) ? 0 : super.getDirectSignal(state, level, pos, side);
    }
}
