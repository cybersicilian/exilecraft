package com.cybersicilian.exile_frontier.boss.mossback;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Cogvine (docs/bosses/05-mossback-engine.md § The root rule): a mat of vine with small copper cogs in it, lying on the
 * shrine floor. Two stages every player learns, and a third for the Burn-off:
 * <ul>
 *   <li>{@link Stage#SPROUT}: a pale shoot, the 30-tick tell; it grows on its own ({@link #SPROUT_TICKS}).</li>
 *   <li>{@link Stage#GROWN}: the dark tangle that roots whoever stands on it ({@link MossbackVines}).</li>
 *   <li>{@link Stage#BURNING}: alight from a hot burrow or the Burn-off; gone after {@link #BURN_TICKS}.</li>
 * </ul>
 * Not solid, nothing drops, and an ally's blow on the vine under a rooted friend frees them (the fight hears it through
 * {@link #attack}). It is one block for the fight and the wild (the biome's cogvines, a later slice).
 */
public class CogvineBlock extends Block {
    public static final MapCodec<CogvineBlock> CODEC = simpleCodec(CogvineBlock::new);
    public static final int SPROUT_TICKS = 30, BURN_TICKS = 60;
    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 1.0, 16.0);

    public enum Stage implements StringRepresentable {
        SPROUT, GROWN, BURNING;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);

    public CogvineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, Stage.SPROUT));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return net.minecraft.world.phys.shapes.Shapes.empty();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos neighbourPos) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, dir, neighbour, level, pos, neighbourPos);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        Stage stage = state.getValue(STAGE);
        if (stage == Stage.SPROUT) level.scheduleTick(pos, this, SPROUT_TICKS);
        else if (stage == Stage.BURNING) level.scheduleTick(pos, this, BURN_TICKS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        switch (state.getValue(STAGE)) {
            case SPROUT -> {
                level.setBlock(pos, state.setValue(STAGE, Stage.GROWN), Block.UPDATE_CLIENTS);
                MossbackRig.sound(level, pos.getCenter(), "vine_sprout", 0.6F, 0.7F);
            }
            case BURNING -> level.removeBlock(pos, false);
            case GROWN -> { }
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(STAGE) == Stage.BURNING && random.nextInt(3) == 0) {
            level.addParticle(net.minecraft.core.particles.ParticleTypes.SMALL_FLAME,
                    pos.getX() + random.nextDouble(), pos.getY() + 0.1, pos.getZ() + random.nextDouble(), 0.0, 0.02, 0.0);
        }
    }

    /** An ally's blow on the vine: frees whoever it roots ({@link MossbackVines#struck}). */
    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (level instanceof ServerLevel server) MossbackVines.struck(server, pos, player);
    }

    /** Whether {@code state} is a grown vine, the stage that roots. */
    public static boolean grown(BlockState state) {
        return state.getBlock() instanceof CogvineBlock && state.getValue(STAGE) == Stage.GROWN;
    }
}
