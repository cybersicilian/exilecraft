package com.cybersicilian.exile_frontier.boss.lichlord;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A gibbet of the Fortress of Solitude (docs/places/fortress-of-solitude.md § The prisoners), a prisoner in it while
 * {@link #HELD}: four hang by the way in and four at the Pale Court's rim. Three blows on its lock let the prisoner
 * out ({@link CourtPrisoner}); it cannot be broken.
 */
public class GibbetBlock extends Block {
    public static final BooleanProperty HELD = BooleanProperty.create("held");
    public static final IntegerProperty BLOWS = IntegerProperty.create("blows", 0, 2);

    public GibbetBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HELD, true).setValue(BLOWS, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HELD, BLOWS);
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (!(level instanceof ServerLevel server) || !state.getValue(HELD)) return;
        level.playSound(null, pos, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 1.0F, 0.8F + state.getValue(BLOWS) * 0.2F);
        if (state.getValue(BLOWS) < 2) {
            level.setBlock(pos, state.setValue(BLOWS, state.getValue(BLOWS) + 1), Block.UPDATE_ALL);
            return;
        }
        release(server, pos, state);
    }

    /** The lock gives: the prisoner stands on the tile under the gibbet. Nothing if it is already empty. */
    static void release(ServerLevel level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof GibbetBlock) || !state.getValue(HELD)) return;
        level.setBlock(pos, state.setValue(HELD, false).setValue(BLOWS, 0), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.2F, 0.7F);
        CourtPrisoner prisoner = LichLordRegistry.COURT_PRISONER.get().create(level);
        if (prisoner == null) return;
        BlockPos at = pos;
        for (int down = 0; down < 4 && level.getBlockState(at.below()).isAir(); down++) at = at.below();
        BlockPos side = at.relative(net.minecraft.core.Direction.Plane.HORIZONTAL.getRandomDirection(level.random));
        BlockPos stand = level.getBlockState(side).isAir() && !level.getBlockState(side.below()).isAir() ? side : at;
        prisoner.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, level.random.nextFloat() * 360.0F, 0.0F);
        level.addFreshEntity(prisoner);
    }
}
