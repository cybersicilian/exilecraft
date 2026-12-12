package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_core.keep.KeepsState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Choir mirror's turning: its home bearing (facing the Belfry's centre, set when the Belfry places it) and its queue
 * of clicks, each a 45° step that takes {@link #TURN_TICKS}. Two players working one mirror share the queue.
 */
@KeepsState.Exempt("Arena work: a Belfry mirror's home bearing and click queue, set by the Belfry and never carried.")
public class ChoirMirrorBlockEntity extends BlockEntity {
    static final int TURN_TICKS = 8;
    static final int MOST_QUEUED = 3;

    private int home;
    /** Clicks waiting, signed: + clockwise, − counter-clockwise; never past {@link #MOST_QUEUED} either way. */
    private int queued;
    private int turning;

    public ChoirMirrorBlockEntity(BlockPos pos, BlockState state) {
        super(PrismRegistry.CHOIR_MIRROR_ENTITY.get(), pos, state);
    }

    int home() {
        return home;
    }

    /** Sets its home bearing (the Belfry, when it places it). */
    void home(int bearing) {
        home = Mth.positiveModulo(bearing, 16);
        setChanged();
    }

    /** One click in {@code way} (+1 clockwise, −1 counter); false if the queue is full that way. */
    boolean queue(int way) {
        int next = queued + way;
        if (Math.abs(next) > MOST_QUEUED) return false;
        queued = next;
        if (turning == 0) turning = TURN_TICKS;
        setChanged();
        return true;
    }

    /** Clears its queue (a beam knocks it, or the fight resets it). */
    void clearQueue() {
        queued = 0;
        turning = 0;
        setChanged();
    }

    void serverTick(ServerLevel level, BlockState state) {
        if (queued == 0 || state.getValue(ChoirMirrorBlock.LOCKED) || --turning > 0) return;
        int way = Integer.signum(queued);
        queued -= way;
        turning = queued == 0 ? 0 : TURN_TICKS;
        int bearing = Mth.positiveModulo(state.getValue(ChoirMirrorBlock.BEARING) + way * ChoirMirrorBlock.CLICK, 16);
        set(level, state, bearing);
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.BLOCKS, 0.8F,
                bearing == home ? 1.6F : 1.1F);
        setChanged();
    }

    /** Turns the pane to {@code bearing} at once, the notch following. */
    void set(ServerLevel level, BlockState state, int bearing) {
        level.setBlock(worldPosition, state.setValue(ChoirMirrorBlock.BEARING, bearing)
                .setValue(ChoirMirrorBlock.AT_HOME, bearing == home), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Home", home);
        tag.putInt("Queued", queued);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        home = tag.getInt("Home");
        queued = tag.getInt("Queued");
        turning = queued == 0 ? 0 : TURN_TICKS;
    }
}
