package com.cybersicilian.exile_frontier.dissonance;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A swell vent ({@link SourWilds#SWELL_VENT}): where a sour rift's floor breathes. It keeps its own beat: it rests
 * {@link #REST} to {@link #REST} + {@link #REST_JITTER} ticks, then <b>draws</b> for {@link #DRAW_TICKS} ticks (glows
 * up, inhales: the tell) and <b>swells</b>, throwing everything standing in the two blocks above it straight up about
 * seven blocks, with no fall taken from the throw itself. It is the way out of a rift, and a player who mines one (it
 * drops itself) can set it down at home as a launch step; it keeps the same beat anywhere.
 *
 * <p>Worldgen sets the first beat ({@link SourRiftFeature}); a random tick restarts a beat that was lost (a vent
 * placed by a structure, or one whose tick was dropped).
 */
public class SwellVentBlock extends Block {
    public static final BooleanProperty DRAWING = BooleanProperty.create("drawing");
    static final int REST = 70, REST_JITTER = 50, DRAW_TICKS = 24;
    /** Upward speed given by a swell (blocks/tick): about seven blocks of rise. */
    static final double THROW = 1.15;
    /** The Dissonance's motes: cloudy lilac (#b9a9e6). */
    static final DustParticleOptions LILAC = new DustParticleOptions(new Vector3f(0.73F, 0.66F, 0.9F), 0.9F);

    public SwellVentBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(DRAWING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DRAWING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(this)) level.scheduleTick(pos, this, rest(level.random));
    }

    static int rest(RandomSource random) {
        return REST + random.nextInt(REST_JITTER);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, rest(random));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(DRAWING)) {
            level.setBlock(pos, state.setValue(DRAWING, true), Block.UPDATE_ALL);
            level.playSound(null, pos, SourWilds.DRAW, SoundSource.BLOCKS, 0.7F, 0.9F + random.nextFloat() * 0.2F);
            level.scheduleTick(pos, this, DRAW_TICKS);
            return;
        }
        level.setBlock(pos, state.setValue(DRAWING, false), Block.UPDATE_ALL);
        level.playSound(null, pos, SourWilds.SWELL, SoundSource.BLOCKS, 1.0F, 0.9F + random.nextFloat() * 0.2F);
        double x = pos.getX() + 0.5, y = pos.getY() + 1.0, z = pos.getZ() + 0.5;
        level.sendParticles(LILAC, x, y + 1.5, z, 40, 0.25, 1.5, 0.25, 0.0);
        level.sendParticles(ParticleTypes.END_ROD, x, y + 0.2, z, 6, 0.2, 0.3, 0.2, 0.15);
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(pos.above()).expandTowards(0, 1, 0),
                e -> e.isAlive() && !e.isSpectator() && !e.isPassenger())) {
            Vec3 v = e.getDeltaMovement();
            e.setDeltaMovement(v.x * 0.3, THROW, v.z * 0.3);
            e.resetFallDistance();
            e.hurtMarked = true;
        }
        level.scheduleTick(pos, this, rest(random));
    }

    /** Client: while drawing, motes are pulled down into the vent; at rest a thin wisp now and then. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.5, y = pos.getY() + 1.0, z = pos.getZ() + 0.5;
        if (state.getValue(DRAWING)) {
            for (int i = 0; i < 3; i++) {
                double dx = (random.nextDouble() - 0.5) * 2.4, dz = (random.nextDouble() - 0.5) * 2.4;
                level.addParticle(LILAC, x + dx, y + 0.6 + random.nextDouble(), z + dz, -dx * 0.08, -0.06, -dz * 0.08);
            }
        } else if (random.nextInt(3) == 0) {
            level.addParticle(LILAC, x + (random.nextDouble() - 0.5) * 0.5, y, z + (random.nextDouble() - 0.5) * 0.5,
                    0.0, 0.04, 0.0);
        }
    }
}
