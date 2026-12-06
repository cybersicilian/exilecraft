package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile.rules.defence.Listening;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.part.FixtureBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A listening drum (#1907): its skin and the peas on it shiver at each dig it hears, its needle turns to point at the
 * dig, and it gives a redstone signal, stronger the nearer the dig, until {@link Listening#HOLD} ticks after the last.
 */
@KeepsState.Exempt("keeps nothing: its needle and signal follow digs heard in the last few seconds")
public final class ListeningDrumBlockEntity extends FixtureBlockEntity {
    /** The skin and peas (a pulse at each dig) and the needle (a share of a turn from north). */
    public static final int SKIN = 0, NEEDLE = 1;
    private int power;
    private long until;

    public ListeningDrumBlockEntity(BlockPos pos, BlockState state) { super(DefenseRegistry.DRUM_BE.get(), pos, state, 2); }

    /** The signal it gives now. */
    public int power() { return power; }

    /** Hears a block dug at {@code at}. */
    void hear(BlockPos at) {
        if (!(level instanceof ServerLevel server)) return;
        int dx = at.getX() - worldPosition.getX(), dy = at.getY() - worldPosition.getY(), dz = at.getZ() - worldPosition.getZ();
        int signal = Listening.signal(Math.sqrt(dx * dx + dy * dy + dz * dz));
        long now = server.getGameTime();
        parts().set(this, NEEDLE, Listening.turn(dx, dz));
        parts().pulse(this, SKIN);
        server.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.BLOCKS,
                0.3f + signal / 25f, 0.5f + signal / 60f);
        int was = power;
        power = now < until ? Math.max(power, signal) : signal;
        if (now >= until) server.scheduleTick(worldPosition, getBlockState().getBlock(), Listening.HOLD);
        until = now + Listening.HOLD;
        if (power != was) server.updateNeighborsAt(worldPosition, getBlockState().getBlock());
    }

    /** Its scheduled tick: quiet once {@link Listening#HOLD} ticks have passed since the last dig, else wait on. */
    void quiet(ServerLevel server) {
        long left = until - server.getGameTime();
        if (left > 0) {
            server.scheduleTick(worldPosition, getBlockState().getBlock(), (int) left);
            return;
        }
        if (power == 0) return;
        power = 0;
        server.updateNeighborsAt(worldPosition, getBlockState().getBlock());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) ListeningDrums.add(server, worldPosition);
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel server) ListeningDrums.remove(server, worldPosition);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level instanceof ServerLevel server) ListeningDrums.remove(server, worldPosition);
        super.onChunkUnloaded();
    }
}
