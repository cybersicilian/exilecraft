package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile_core.part.Stir;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Terraria's timers (#3388, wiring S2 of #2498): a 1, 3 or 5 second timer. Use it with an empty hand to switch it on
 * or off; while on it gives a half-second pulse (redstone 15) every period, which any signal wire beside it carries
 * ({@link WireSignals} reads any redstone source as a trigger). Off, it is quiet. Placed switched off.
 */
public final class TimerBlock extends Block {
    public static final BooleanProperty ENABLED = BlockStateProperties.ENABLED;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** Ticks a pulse stays on. */
    static final int PULSE = 10;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 6, 16);

    public static final MapCodec<TimerBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            propertiesCodec(), Codec.INT.fieldOf("period").forGetter(t -> t.period)).apply(i, TimerBlock::new));

    /** Ticks from one pulse to the next. */
    public final int period;

    public TimerBlock(BlockBehaviour.Properties props, int period) {
        super(props);
        this.period = period;
        registerDefaultState(stateDefinition.any().setValue(ENABLED, false).setValue(POWERED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(ENABLED, POWERED); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            toggle(level, pos, state);
            Stir.at(level, pos, Stir.Kind.THUMP);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Switches the timer on (its first pulse comes at once) or off. */
    public void toggle(Level level, BlockPos pos, BlockState state) {
        boolean on = !state.getValue(ENABLED);
        level.setBlock(pos, state.setValue(ENABLED, on).setValue(POWERED, false), Block.UPDATE_ALL);
        if (on) level.scheduleTick(pos, this, 1);
        level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.4f, on ? 0.8f : 0.6f);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(ENABLED)) {
            if (state.getValue(POWERED)) level.setBlock(pos, state.setValue(POWERED, false), Block.UPDATE_ALL);
            return;
        }
        boolean pulse = !state.getValue(POWERED);
        int pulseTicks = Math.min(PULSE, period / 2);
        level.setBlock(pos, state.setValue(POWERED, pulse), Block.UPDATE_ALL);
        level.scheduleTick(pos, this, pulse ? pulseTicks : period - pulseTicks);
    }

    @Override
    protected boolean isSignalSource(BlockState state) { return true; }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(POWERED) ? 15 : 0;
    }
}
