package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Resonance panel in the Wake Hall's wall: a brass plate with three Resonance tubes, one lit per step of the
 * world's mode (Standard one, Dissonant two, Hollow three). Any player presses it to step the mode up, wrapping
 * from Hollow to Standard. A press that would lower the mode after a boss has fallen is refused with a dull clunk,
 * and the tubes stay as they are. A panel that shows a stale mode (changed by command or another panel) only
 * catches up on that press, so nobody changes a mode they didn't see.
 */
public class ResonancePanelBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<ResonancePanelBlock> CODEC = simpleCodec(ResonancePanelBlock::new);

    /** The mode the panel shows, mirroring {@link Resonance.Mode}. */
    public enum Shown implements StringRepresentable {
        STANDARD, DISSONANT, HOLLOW;

        static Shown of(Resonance.Mode mode) {
            return values()[mode.ordinal()];
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Shown> MODE = EnumProperty.create("mode", Shown.class);

    public ResonancePanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH)
                .setValue(MODE, Shown.STANDARD));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MODE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        ServerLevel server = (ServerLevel) level;
        Resonance.Mode now = Resonance.mode(server.getServer());
        Resonance.Mode to = state.getValue(MODE) == Shown.of(now) ? Resonance.next(now) : now;
        if (to != now && !Resonance.set(server.getServer(), to)) {
            server.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.6F);
            if (player instanceof ServerPlayer sp) {
                Cue.no(sp, pos, Why.TIME);
            }
            return InteractionResult.CONSUME;
        }
        server.setBlock(pos, state.setValue(MODE, Shown.of(to)), Block.UPDATE_ALL);
        server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2F,
                0.7F + 0.3F * to.ordinal());
        return InteractionResult.CONSUME;
    }
}
