package com.hbm.ntm.rbmk;

import com.hbm.ntm.api.ReactorCrew;
import com.hbm.ntm.rbmk.sim.RbmkSim;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The console's readouts, drawn on their own faces ({@code client/DisplayRenderer}): the heat gauge (upstream
 * {@code TileEntityRBMKGauge} with a Numitron figure: the hottest column in °C over a bar to the heat limit) and the
 * keypad (upstream {@code TileEntityRBMKKeyPad}, cut to four keys: the automatic rods' band, low end on the top row and
 * high end on the bottom, minus on the left and plus on the right, {@value #KEY_STEP} °C a press).
 */
public final class DisplayBlock extends PanelBlock implements EntityBlock {
    /** What a display shows and does. */
    public enum Kind { GAUGE, KEYPAD }

    /** °C a keypad press moves the band. */
    public static final int KEY_STEP = 50;

    public final Kind kind;
    private final MapCodec<DisplayBlock> codec;

    public DisplayBlock(Kind kind, Properties props) {
        super(props);
        this.kind = kind;
        this.codec = simpleCodec(p -> new DisplayBlock(kind, p));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return codec; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new DisplayBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != RbmkRegistry.DISPLAY_BE.get() ? null
                : (l, p, s, be) -> ((DisplayBlockEntity) be).serverTick((ServerLevel) l);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (kind != Kind.KEYPAD) return InteractionResult.PASS;
        double[] at = onFace(state, hit);
        if (at == null) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        var reactor = reactor(sl, pos, sp);
        if (reactor.isEmpty()) return InteractionResult.CONSUME;
        RbmkSim.Band band = reactor.get().band();
        int step = at[0] >= 0.5 ? KEY_STEP : -KEY_STEP;
        if (at[1] >= 0.5) reactor.get().band(band.low() + step, band.high());
        else reactor.get().band(band.low(), band.high() + step);
        level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.5f, step > 0 ? 1.4f : 1.1f);
        if (level.getBlockEntity(pos) instanceof DisplayBlockEntity d) d.serverTick(sl);
        ReactorCrew.get().trained(sp, CONTROL_XP);
        return InteractionResult.CONSUME;
    }
}
