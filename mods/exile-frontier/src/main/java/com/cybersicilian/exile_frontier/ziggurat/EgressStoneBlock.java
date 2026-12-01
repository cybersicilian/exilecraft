package com.cybersicilian.exile_frontier.ziggurat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The pedestal at each floor's centre. It lights when its floor is cleared; using it then takes the whole party out
 * to the ziggurat's foot, and the ziggurat is abandoned for good. Dark, it only answers with a dull knock.
 */
public final class EgressStoneBlock extends Block {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public EgressStoneBlock(Properties properties) {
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
            ZigguratRuns.egress(server, sp, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(LIT)) {
            for (int i = 0; i < 2; i++) {
                level.addParticle(ZigguratRegistry.GLINT.get(), pos.getX() + 0.2 + random.nextDouble() * 0.6,
                        pos.getY() + 1.05 + random.nextDouble() * 0.8, pos.getZ() + 0.2 + random.nextDouble() * 0.6,
                        0.0, 0.03, 0.0);
            }
        }
    }
}
