package com.cybersicilian.exile_frontier.dissonance;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * A Discord Heart (docs/bosses/03-splinter-matriarch.md § Summon and arena, #3004): a knot of soured Resonance at the
 * bottom of a heart hollow in the Dissonance. It chimes, a sour bell, when a player is within {@link #CHIME_RANGE}
 * blocks. Broken, it drops itself and counts toward the Splinter Matriarch's call ({@link HeartCall#heartBroken}): the third
 * heart broken since she last fell calls her down to the hollow it sat in.
 *
 * <p>A heart a player set down ({@link #PLACED}) still chimes, but breaking it counts for nothing, so one heart carried
 * about can't be broken three times to call her.
 */
public class DiscordHeartBlock extends Block {
    /** Set down by a player, not grown in its hollow: breaking it calls nobody. */
    public static final BooleanProperty PLACED = BooleanProperty.create("placed");
    /** How near a player must be to hear it (blocks). */
    static final double CHIME_RANGE = 12.0;

    public DiscordHeartBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PLACED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PLACED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(PLACED, true);
    }

    /** Client: a sour bell now and then, heard only within {@link #CHIME_RANGE} blocks. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) != 0) return;
        if (level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, CHIME_RANGE, false) == null) return;
        level.playLocalSound(pos, HeartCall.CHIME, SoundSource.BLOCKS, 0.8F, 0.9F + random.nextFloat() * 0.2F, false);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel server && !state.getValue(PLACED)) HeartCall.heartBroken(server, pos);
        return super.playerWillDestroy(level, pos, state, player);
    }
}
