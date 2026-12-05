package com.cybersicilian.exile_core.part;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Where a block entity's moving parts stand: each part a share from 0 to 1 of its travel. The server sets a share; clients
 * hear of it by block event, and by the update tag when the chunk loads, and ease each part there, so what a block looks
 * like is what it is doing. Nothing here is saved: the block entity sets its shares from its own state.
 */
public final class PartState {
    /** A block event carries one byte. */
    private static final int FULL = 254, PULSE = 255;

    private final float[] target, shown;
    private final double[] seen, pulsed;

    public PartState(int parts) {
        target = new float[parts];
        shown = new float[parts];
        seen = new double[parts];
        pulsed = new double[parts];
        java.util.Arrays.fill(seen, Double.NaN);
        java.util.Arrays.fill(pulsed, Double.NEGATIVE_INFINITY);
    }

    /** Where a part rests until told otherwise, for one whose rest is not 0 (a beam in balance). */
    public PartState rest(int part, float share) {
        target[part] = quantum(share) / (float) FULL;
        return this;
    }

    /** Where the part is going. */
    public float target(int part) { return target[part]; }

    /** Sets a part's share (server): clients near hear of it when it changed enough to see. */
    public void set(BlockEntity be, int part, float share) {
        int now = quantum(share);
        boolean changed = now != quantum(target[part]);
        target[part] = now / (float) FULL;
        if (changed && be.getLevel() != null && !be.getLevel().isClientSide()) {
            be.getLevel().blockEvent(be.getBlockPos(), be.getBlockState().getBlock(), part, now);
        }
    }

    /** Makes a part move out and back once (server): a drawer, a page, a bell. */
    public void pulse(BlockEntity be, int part) {
        if (be.getLevel() != null && !be.getLevel().isClientSide()) {
            be.getLevel().blockEvent(be.getBlockPos(), be.getBlockState().getBlock(), part, PULSE);
        }
    }

    /** For {@link BlockEntity#triggerEvent}: takes what {@link #set} and {@link #pulse} sent. */
    public boolean event(BlockEntity be, int part, int value) {
        if (part < 0 || part >= target.length || be.getLevel() == null) return false;
        if (be.getLevel().isClientSide()) {
            if (value == PULSE) pulsed[part] = be.getLevel().getGameTime();
            else target[part] = value / (float) FULL;
        }
        return true;
    }

    private static int quantum(float share) { return Math.round(Math.clamp(share, 0f, 1f) * FULL); }

    // --- sync ------------------------------------------------------------------------------------------------------

    public void write(CompoundTag tag) {
        byte[] at = new byte[target.length];
        for (int i = 0; i < at.length; i++) at[i] = (byte) quantum(target[i]);
        tag.putByteArray("parts", at);
    }

    public void read(CompoundTag tag) {
        byte[] at = tag.getByteArray("parts");
        for (int i = 0; i < Math.min(at.length, target.length); i++) target[i] = (at[i] & 255) / (float) FULL;
    }

    // --- what the client shows ---------------------------------------------------------------------------------------

    /**
     * The part's share at {@code now} (game time with the partial tick), on its way to {@code want} at the pace of a full
     * travel in {@code ticks}. {@code round}: 0 and 1 are the same place, so it goes the short way. A part first seen is
     * already there.
     */
    public float ease(int part, float want, float ticks, boolean round, double now) {
        double since = now - seen[part];
        seen[part] = now;
        if (Double.isNaN(since) || since > 200) return shown[part] = want;
        float away = want - shown[part];
        if (round) away -= Math.round(away);
        float step = (float) Math.max(0, since) / ticks;
        shown[part] += Math.clamp(away, -step, step);
        if (round) shown[part] -= (float) Math.floor(shown[part]);
        return shown[part];
    }

    /** A pulsed part's share at {@code now}: out over {@code out} ticks, held, and back. */
    public float pulse(int part, float out, float hold, float back, double now) {
        double age = now - pulsed[part];
        if (age < 0 || age > out + hold + back) return 0;
        double share = age < out ? age / out : age < out + hold ? 1 : 1 - (age - out - hold) / back;
        return (float) (share * share * (3 - 2 * share));
    }
}
