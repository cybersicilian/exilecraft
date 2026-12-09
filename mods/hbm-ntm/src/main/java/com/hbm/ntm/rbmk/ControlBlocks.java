package com.hbm.ntm.rbmk;

import com.hbm.ntm.api.ReactorCrew;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** The console and its two hand controls: the rod lever and the AZ-5 button. */
public final class ControlBlocks {
    private ControlBlocks() {}

    /**
     * The RBMK console (upstream {@code TileEntityRBMKConsole}): set into the biological shield, it is what a hammer
     * strike forms the reactor around, and once formed it carries the pack's control plate. Plain until then.
     */
    public static final class Console extends PanelBlock {
        public static final MapCodec<Console> CODEC = simpleCodec(Console::new);

        public Console(Properties props) { super(props); }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    }

    /**
     * The rod lever (upstream {@code TileEntityRBMKLever}): five notches from all manual rods in (bottom) to all out
     * (top). Press the upper half of its face to raise it a notch, the lower half to lower it. Moving it lifts an AZ-5
     * hold.
     */
    public static final class Lever extends PanelBlock {
        public static final MapCodec<Lever> CODEC = simpleCodec(Lever::new);
        public static final int NOTCHES = 4;
        public static final IntegerProperty NOTCH = IntegerProperty.create("notch", 0, NOTCHES);

        public Lever(Properties props) {
            super(props);
            registerDefaultState(defaultBlockState().setValue(NOTCH, 0));
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(NOTCH);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            double[] at = onFace(state, hit);
            if (at == null) return InteractionResult.PASS;
            if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
            var reactor = reactor(sl, pos, sp);
            if (reactor.isEmpty()) return InteractionResult.CONSUME;
            int notch = Math.max(0, Math.min(NOTCHES, state.getValue(NOTCH) + (at[1] >= 0.5 ? 1 : -1)));
            level.setBlock(pos, state.setValue(NOTCH, notch), Block.UPDATE_ALL);
            reactor.get().lever(notch / (double) NOTCHES);
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6f, 0.6f + 0.1f * notch);
            ReactorCrew.get().trained(sp, CONTROL_XP);
            return InteractionResult.CONSUME;
        }
    }

    /**
     * AZ-5 (upstream's SCRAM on the console): drives every control rod, manual and automatic, fully in, and holds them
     * there until the rod lever is moved. Manual rods that were far out surge before they bite, as upstream's do.
     */
    public static final class Az5 extends PanelBlock {
        public static final MapCodec<Az5> CODEC = simpleCodec(Az5::new);

        public Az5(Properties props) { super(props); }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
            var reactor = reactor(sl, pos, sp);
            if (reactor.isEmpty()) return InteractionResult.CONSUME;
            reactor.get().scram();
            level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 1f, 0.5f);
            level.playSound(null, reactor.get().console(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.5f, 0.5f);
            ReactorCrew.get().trained(sp, CONTROL_XP);
            return InteractionResult.CONSUME;
        }
    }
}
