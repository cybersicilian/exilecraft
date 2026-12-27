package com.cybersicilian.exile_frontier.boss.prism;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;

/**
 * The tuning stone at the Belfry's centre (docs/bosses/19-prism-choir.md § Summon; #3199). A Mended Fork used on it
 * lodges there and rings ({@link MendedForkItem}), and the Prism Choir comes down over it. The fork is spent only on
 * a kill: when the fight resets (nobody near for 200 ticks, the Choir leaves) the stone gives the fork back, and
 * rests before it will take one again: {@link #RESTS} of its {@link #WATCH}-tick looks, 600 to 700 ticks.
 *
 * <p>The stone looks up every {@link #WATCH} ticks while it holds a fork or rests (one scheduled tick at a time: a
 * block can queue no more). Holding a fork with no Choir within {@link #NEAR} blocks (it was removed some other
 * way), it gives the fork back, so a fork is never lost in the stone. It cannot be mined and has no drop: the Long
 * Noon's hall sets it.
 */
public class TuningStoneBlock extends Block {
    public static final BooleanProperty LODGED = BooleanProperty.create("lodged");
    /** Looks left of its rest after a reset; 0: ready. */
    public static final IntegerProperty REST = IntegerProperty.create("rest", 0, 7);
    static final int RESTS = 7, WATCH = 100;
    static final double NEAR = 64.0;

    public TuningStoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LODGED, false).setValue(REST, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LODGED, REST);
    }

    /** Whether a Mended Fork may be lodged here now: none is, and the stone is not resting. */
    static boolean ready(BlockState state) {
        return state.getBlock() instanceof TuningStoneBlock && !state.getValue(LODGED) && state.getValue(REST) == 0;
    }

    /** The fork lodges and rings. */
    static boolean lodge(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!ready(state) || !level.setBlock(pos, state.setValue(LODGED, true).setValue(REST, 0), 3)) return false;
        level.scheduleTick(pos, state.getBlock(), WATCH);
        level.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 2.0F, 1.6F);
        return true;
    }

    /** A replaced stone cannot hold its fork; recover it once, as for a reset. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && state.getValue(LODGED) && !level.isClientSide) {
            Block.popResource(level, pos.above(), new ItemStack(PrismRegistry.MENDED_FORK.get()));
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** The fight reset: the fork comes back out of the stone, which rests before it takes one again. */
    static void giveBack(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof TuningStoneBlock) || !state.getValue(LODGED)) return;
        if (!level.setBlock(pos, state.setValue(LODGED, false).setValue(REST, RESTS), 3)) return;
        level.scheduleTick(pos, state.getBlock(), WATCH); // kept if a look is already due: the rest counts looks
        Block.popResource(level, pos.above(), new ItemStack(PrismRegistry.MENDED_FORK.get()));
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.5F, 0.8F);
    }

    /** The Choir fell: the fork is spent. */
    static void spend(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof TuningStoneBlock) || !state.getValue(LODGED)) return;
        level.setBlock(pos, state.setValue(LODGED, false).setValue(REST, 0), 3);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(LODGED)) {
            boolean sung = !level.getEntitiesOfClass(PrismChoirEntity.class, new AABB(pos).inflate(NEAR),
                    c -> !c.isRemoved()).isEmpty();
            if (sung) level.scheduleTick(pos, this, WATCH);
            else giveBack(level, pos);
        } else if (state.getValue(REST) > 0) {
            level.setBlock(pos, state.setValue(REST, state.getValue(REST) - 1), 3);
            if (state.getValue(REST) > 1) level.scheduleTick(pos, this, WATCH);
        }
    }
}
