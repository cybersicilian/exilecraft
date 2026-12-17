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
    /** A crank: whole turns it was given, how far it has come and how fast it goes (turns, turns a tick). */
    private final int[] turns;
    private final double[] come, speed;

    public PartState(int parts) {
        target = new float[parts];
        shown = new float[parts];
        seen = new double[parts];
        pulsed = new double[parts];
        turns = new int[parts];
        come = new double[parts];
        speed = new double[parts];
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
            if (value == PULSE) {
                pulsed[part] = be.getLevel().getGameTime();
                turns[part]++;
            } else target[part] = value / (float) FULL;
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
     * The part's share at {@code now} (game time with the partial tick), on its way to {@code want}: nearly there after
     * {@code ticks} for a full travel, slowing as it comes in so it never stops dead. {@code round}: 0 and 1 are the same
     * place, so it goes the short way. A part first seen is already there.
     */
    public float ease(int part, float want, float ticks, boolean round, double now) {
        double since = now - seen[part];
        seen[part] = now;
        if (Double.isNaN(since) || since > 200) return shown[part] = want;
        float away = want - shown[part];
        if (round) away -= Math.round(away);
        float gone = (float) Math.max(0, since) / ticks, step = 1.5f * gone;
        shown[part] += Math.abs(away) < 0.002f ? away : Math.clamp(away * (1 - (float) Math.exp(-5 * gone)), -step, step);
        if (round) shown[part] -= (float) Math.floor(shown[part]);
        return shown[part];
    }

    /** As {@link #ease}, for work that only goes forward: told to go back (a new piece), it is there at once. */
    public float forward(int part, float ticks, double now) {
        float at = ease(part, target[part], ticks, false, now);
        return at > target[part] + 0.02f ? shown[part] = target[part] : at;
    }

    /**
     * A part with weight that each pulse turns once round: it gathers speed, coasts and comes to rest where it began, and
     * strokes in time run into each other, so a crank kept in swing never stops. {@code stiff}: how hard it is pulled
     * along (0.45 settles in about twelve ticks). Returns how far round it is, 0 to 1.
     */
    public float spin(int part, float stiff, double now) {
        double since = now - seen[part];
        seen[part] = now;
        if (Double.isNaN(since) || since > 200) {
            come[part] = turns[part];
            speed[part] = 0;
        } else if (since > 0) {   // a critically damped spring, solved exactly, so a slow frame can't overshoot
            double off = come[part] - turns[part], pull = speed[part] + stiff * off, fade = Math.exp(-stiff * since);
            come[part] = turns[part] + (off + pull * since) * fade;
            speed[part] = (speed[part] - stiff * pull * since) * fade;
        }
        return (float) (come[part] - Math.floor(come[part]));
    }

    /**
     * A part hung on a hinge or dropped into place, on its way to {@code want}: it swings a little past and back before it
     * rests. {@code stiff}: how hard it is pulled (0.5 is there in about five ticks, at rest in fifteen). The share goes
     * past 0 or 1 on the way; what stops the part there is its linkage's to say (part/client {@code Linkage}).
     */
    public float swing(int part, float want, float stiff, double now) {
        double since = now - seen[part];
        seen[part] = now;
        if (Double.isNaN(since) || since > 200) {
            speed[part] = 0;
            return shown[part] = want;
        }
        if (since <= 0) return shown[part];
        // a lightly damped spring, solved exactly, so a slow frame can't throw it
        double off = shown[part] - want, damp = 0.6 * stiff, beat = 0.8 * stiff;
        double fade = Math.exp(-damp * since), cos = Math.cos(beat * since), sin = Math.sin(beat * since);
        double push = speed[part];
        speed[part] = fade * (push * cos - (damp * push + stiff * stiff * off) / beat * sin);
        return shown[part] = (float) (want + fade * (off * cos + (push + damp * off) / beat * sin));
    }

    /** A part set rocking by a pulse: to and fro about the middle (0.5), each swing smaller, still again in time. */
    public float sway(int part, float period, float fade, double now) {
        double age = now - pulsed[part];
        if (age < 0 || age > fade * 5) return 0.5f;
        return (float) (0.5 + 0.5 * Math.sin(age / period * Math.PI * 2) * Math.exp(-age / fade));
    }

    /** A pulsed part's share at {@code now}: out over {@code out} ticks, held, and back. */
    public float pulse(int part, float out, float hold, float back, double now) {
        double age = now - pulsed[part];
        if (age < 0 || age > out + hold + back) return 0;
        double share = age < out ? age / out : age < out + hold ? 1 : 1 - (age - out - hold) / back;
        return (float) (share * share * (3 - 2 * share));
    }
}
