package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_core.keep.KeepsState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An alarm bell's swing: everyone near hears of a toll by a block event and sees the bell rock on its arm. Nothing is
 * saved. It is Command's own rather than Exile Core's parts, since Command runs without Core.
 */
@KeepsState.Exempt("It keeps nothing: only how the bell swings, on the clients that heard it.")
public final class AlarmBellBlockEntity extends BlockEntity {
    private static final int TOLL = 1;
    /** Degrees of the first swing, ticks to a full swing there and back, ticks for a swing to fade by two thirds. */
    private static final float REACH = 24, PERIOD = 16, FADE = 22;
    /** How far the clapper trails the bell, as a part of a swing. */
    private static final float LAG = 0.22f;

    private double tolled = Double.NEGATIVE_INFINITY;

    public AlarmBellBlockEntity(BlockPos pos, BlockState state) { super(CommandRegistries.ALARM_BELL_BE.get(), pos, state); }

    /** The bell at {@code pos} starts to swing (server). */
    static void toll(Level level, BlockPos pos) { level.blockEvent(pos, level.getBlockState(pos).getBlock(), TOLL, 0); }

    @Override
    public boolean triggerEvent(int id, int value) {
        if (id != TOLL || level == null) return super.triggerEvent(id, value);
        if (level.isClientSide()) tolled = level.getGameTime();
        return true;
    }

    /** Degrees the bell leans at {@code now} (game time with the partial tick). */
    public float bell(double now) { return lean(now - tolled); }

    /** Degrees the clapper leans: it lags the bell, so it strikes the side the bell swings to. */
    public float clapper(double now) { return 0.6f * lean(now - tolled - PERIOD * LAG); }

    private static float lean(double age) {
        if (age < 0 || age > FADE * 5) return 0;
        return REACH * Mth.sin((float) (age / PERIOD) * Mth.TWO_PI) * (float) Math.exp(-age / FADE);
    }
}
