package com.cybersicilian.exile_wilderness.block.sky;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Parasol bloom (docs/sky-life.md): the Bloom Isle's own flower. In the Welkin's daylight its head ripens into a
 * clock of seed-parasols. A ripe head can be picked for one more bloom to plant; left alone, the seeds lift off on the
 * air and now and then one takes root a few blocks away, so a stand spreads slowly and never thickly
 * ({@link #CROWD}). Verb: sow. Below the Welkin it stands but never ripens.
 */
public class ParasolBloomBlock extends IslePlantBlock {
    public static final MapCodec<ParasolBloomBlock> CODEC = simpleCodec(ParasolBloomBlock::new);
    public static final BooleanProperty RIPE = BooleanProperty.create("ripe");
    /** How far a seed drifts before it lands. */
    static final int DRIFT = 4;
    /** Blooms within {@link #DRIFT} at which a stand is full and a seed finds no room. */
    static final int CROWD = 5;

    public ParasolBloomBlock(Properties properties) {
        super(properties, 13.0);
        registerDefaultState(stateDefinition.any().setValue(RIPE, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RIPE);
    }

    /** Whether a head ripens here now: aloft, by day, under open sky. */
    static boolean ripens(boolean aloft, boolean day, boolean openSky) {
        return aloft && day && openSky;
    }

    /** Whether a stand with {@code near} blooms round it has room for one more. */
    static boolean room(int near) {
        return near < CROWD;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(RIPE)) {
            if (random.nextInt(3) == 0 && ripens(aloft(level, pos), level.isDay(), level.canSeeSky(pos.above()))) {
                level.setBlock(pos, state.setValue(RIPE, true), Block.UPDATE_CLIENTS);
            }
            return;
        }
        if (random.nextInt(4) != 0) return;
        // The head lets go: the seeds go up, and one may land.
        level.sendParticles(ParticleTypes.WHITE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 6, 0.15, 0.1, 0.15, 0.01);
        level.setBlock(pos, state.setValue(RIPE, false), Block.UPDATE_CLIENTS);
        BlockPos land = pos.offset(random.nextInt(2 * DRIFT + 1) - DRIFT, random.nextInt(3) - 1, random.nextInt(2 * DRIFT + 1) - DRIFT);
        if (!level.isLoaded(land) || !level.getBlockState(land).isAir() || !defaultBlockState().canSurvive(level, land)) return;
        int near = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-DRIFT, -1, -DRIFT), pos.offset(DRIFT, 1, DRIFT))) {
            if (level.getBlockState(p).is(this)) near++;
        }
        if (room(near)) level.setBlock(land, defaultBlockState(), Block.UPDATE_ALL);
    }

    /** Picked ripe: one bloom to plant, and the head starts again. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(RIPE)) return InteractionResult.PASS;
        if (!level.isClientSide) {
            Block.popResource(level, pos, new ItemStack(this));
            level.setBlock(pos, state.setValue(RIPE, false), Block.UPDATE_CLIENTS);
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 0.6f, 1.6f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(RIPE) && random.nextInt(24) == 0) {
            level.addParticle(ParticleTypes.WHITE_SMOKE, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.85,
                    pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.02, 0);
        }
    }
}
