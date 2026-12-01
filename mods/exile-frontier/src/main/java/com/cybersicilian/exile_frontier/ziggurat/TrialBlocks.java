package com.cybersicilian.exile_frontier.ziggurat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The blocks of the ziggurat's non-combat trials ({@link TrialRooms}). */
final class TrialBlocks {
    private TrialBlocks() {
    }

    /** A glyph in the puzzle panel: pressing it flips it and its neighbours while its floor's trial is live. */
    static final class GlyphTile extends Block {
        static final BooleanProperty LIT = BlockStateProperties.LIT;

        GlyphTile(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(LIT, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(LIT);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
                TrialRooms.press(server, sp, pos);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (state.getValue(LIT)) {
                GlintBlock.glint(level, pos, random, 3);
            }
        }
    }

    /**
     * The parkour floor: sand that holds monsters up but pours away under a player, who drops to the floor below and
     * climbs back to try again. It trickles through the ceiling beneath and settles visibly on top, so it reads as
     * loose from both sides.
     */
    static final class SinkingSand extends Block {
        SinkingSand(Properties properties) {
            super(properties);
        }

        @Override
        protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return context instanceof EntityCollisionContext e && e.getEntity() instanceof Player ? Shapes.empty() : Shapes.block();
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextInt(5) == 0) {
                BlockParticleOption dust = new BlockParticleOption(ParticleTypes.FALLING_DUST, state);
                boolean below = random.nextBoolean();
                level.addParticle(dust, pos.getX() + random.nextDouble(), pos.getY() + (below ? -0.05 : 1.3),
                        pos.getZ() + random.nextDouble(), 0.0, 0.0, 0.0);
            }
        }
    }

    /** The glyph plate at the end of the stones: a party member standing on it passes the parkour trial. */
    static final class TrialPlate extends Block {
        private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 1, 15);

        TrialPlate(Properties properties) {
            super(properties);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            GlintBlock.glint(level, pos, random, 2);
        }
    }
}
