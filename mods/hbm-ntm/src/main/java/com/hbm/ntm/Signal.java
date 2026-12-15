package com.hbm.ntm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * What a machine of the port says without words. The pack shows no action-bar text (Exile Core drops every overlay
 * message), so a status line sent there is never read: a machine answers at itself, with a sound and a few particles
 * that anyone standing by hears and sees. The port stands alone, so these are vanilla sounds and particles, not Exile
 * Core's cues.
 */
public final class Signal {
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.9f, 0.1f, 0.1f), 1.2f);
    private static final DustParticleOptions GREEN = new DustParticleOptions(new Vector3f(0.2f, 0.9f, 0.3f), 1.2f);

    private Signal() {
    }

    /** Refused: a dull buzz and a puff of smoke over the block. */
    public static void no(ServerLevel level, BlockPos pos) {
        no(level, Vec3.atCenterOf(pos).add(0, 0.6, 0));
    }

    /** Refused, at a point (a hand, a mark that was not made). */
    public static void no(ServerLevel level, Vec3 at) {
        level.playSound(null, BlockPos.containing(at), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1f, 0.5f);
        level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 6, 0.2, 0.1, 0.2, 0.01);
    }

    /** Taken: a clear chime and green sparks over the block. */
    public static void ok(ServerLevel level, BlockPos pos) {
        Vec3 at = Vec3.atCenterOf(pos).add(0, 0.6, 0);
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1f, 1.4f);
        level.sendParticles(GREEN, at.x, at.y, at.z, 6, 0.25, 0.1, 0.25, 0);
    }

    /**
     * A reading from nothing ({@code 0}) to full ({@code 1}): a column of lamps over the block, as many lit green as
     * the share of {@link #LAMPS} and the rest red, and a tone that rises with it. Empty reads as all red and low.
     */
    public static void gauge(ServerLevel level, BlockPos pos, double share) {
        double s = Mth.clamp(share, 0, 1);
        int lit = (int) Math.round(s * LAMPS);
        for (int i = 0; i < LAMPS; i++) {
            level.sendParticles(i < lit ? GREEN : RED, pos.getX() + 0.5, pos.getY() + 1.15 + i * 0.22, pos.getZ() + 0.5,
                    2, 0.02, 0.02, 0.02, 0);
        }
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.8f, (float) (0.5 + 1.5 * s));
    }

    /** How many lamps a {@link #gauge} shows. */
    public static final int LAMPS = 8;

    /** A mark set far off, shown to the one who set it: a red flare on the spot, seen from any distance. */
    public static void mark(ServerLevel level, ServerPlayer to, BlockPos pos) {
        level.sendParticles(to, RED, true, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 30, 0.15, 0.6, 0.15, 0);
        level.sendParticles(to, ParticleTypes.FLASH, true, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
        level.playSound(null, to.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.8f, 1.8f);
    }
}
