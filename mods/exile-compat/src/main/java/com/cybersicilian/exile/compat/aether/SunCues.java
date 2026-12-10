package com.cybersicilian.exile.compat.aether;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * What the Sun Spirit's fight shows and sounds (#733): the frost on a rallied crystal, the touch rising a step, the
 * ready bell, the drive, the freeze, noon's closing ring and the crust of the Last Cold. Everything is in the world,
 * seen and heard by the hall, never text. Our own sounds ({@code frost_touch}, {@code frost_ready}, {@code drive},
 * {@code freeze}, {@code noon}, {@code crust} in the plan) stand in as vanilla ones until they are made.
 */
final class SunCues {
    private SunCues() {}

    /** The crystal's frost: a snow trail, thicker each stage; a ready crystal wears a bright halo. */
    static void frost(ServerLevel level, Entity c, int frost, boolean ready, boolean great) {
        double spread = great ? 0.6 : 0.25;
        level.sendParticles(ParticleTypes.SNOWFLAKE, c.getX(), c.getY() + c.getBbHeight() / 2, c.getZ(), frost, spread,
                spread, spread, 0.01);
        if (!ready && !great) return;
        int points = great ? 12 : 8;
        double r = great ? 1.1 : 0.6;
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points + level.getGameTime() * 0.2;
            level.sendParticles(ParticleTypes.END_ROD, c.getX() + Math.cos(a) * r, c.getY() + c.getBbHeight() / 2,
                    c.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
    }

    /** A touch: a glass tap a step higher for every frost. */
    static void touch(ServerLevel level, Vec3 at, int frost) {
        sound(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 2f, Math.min(2f, 0.7f + 0.2f * frost));
        level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.08);
    }

    /** It is ready: a clear bell. The next strike drives it. */
    static void ready(ServerLevel level, Vec3 at) {
        sound(level, at, SoundEvents.BELL_BLOCK, 2f, 1.7f);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 24, 0.3, 0.3, 0.3, 0.1);
    }

    /** The drive: a whistle. */
    static void drive(ServerLevel level, Vec3 at) {
        sound(level, at, SoundEvents.PLAYER_ATTACK_SWEEP, 2f, 1.8f);
        sound(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 2f, 2f);
    }

    /** A frost lost to the heat (phase 2): a hiss and a drip. */
    static void melt(ServerLevel level, Entity c) {
        sound(level, c.position(), SoundEvents.FIRE_EXTINGUISH, 0.6f, 1.6f);
        level.sendParticles(ParticleTypes.DRIPPING_WATER, c.getX(), c.getY(), c.getZ(), 4, 0.15, 0.1, 0.15, 0);
    }

    /** A crystal breaks on the floor, a wall or a pillar. */
    static void shatter(ServerLevel level, Vec3 at) {
        sound(level, at, SoundEvents.GLASS_BREAK, 1.5f, 1.4f);
        level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 20, 0.3, 0.3, 0.3, 0.12);
    }

    /** A crystal not driven home breaks on the Spirit's flank and hisses away. */
    static void glance(ServerLevel level, Vec3 at) {
        shatter(level, at);
        sound(level, at, SoundEvents.FIRE_EXTINGUISH, 1.5f, 0.8f);
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 8, 0.2, 0.2, 0.2, 0.05);
    }

    /** A crystal reaches a player who wasn't swinging and bursts on them: frostbite. */
    static void burst(ServerLevel level, ServerPlayer p) {
        sound(level, p.position(), SoundEvents.PLAYER_HURT_FREEZE, 1.5f, 1f);
        level.sendParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.6, 0.4, 0.1);
    }

    /** A driven crystal freezes it: a deep groan of ice. */
    static void freeze(ServerLevel level, Mob s) {
        sound(level, s.position(), SoundEvents.GLASS_BREAK, 2f, 0.5f);
        sound(level, s.position(), SoundEvents.PLAYER_HURT_FREEZE, 2f, 0.5f);
        level.sendParticles(ParticleTypes.SNOWFLAKE, s.getX(), s.getY() + s.getBbHeight() / 2, s.getZ(), 60, 0.8, 1,
                0.8, 0.15);
    }

    /** Noon: it climbs to the apex and the chord swells. */
    static void noon(ServerLevel level, Mob s) {
        sound(level, s.position(), SoundEvents.BEACON_ACTIVATE, 4f, 0.6f);
        sound(level, s.position(), SoundEvents.BLAZE_AMBIENT, 3f, 0.5f);
        level.sendParticles(ParticleTypes.END_ROD, s.getX(), s.getY() + 2, s.getZ(), 60, 0.5, 4, 0.5, 0.05);
    }

    /** The great crystal leaves it, slow and ringing. */
    static void greatThrow(ServerLevel level, Mob s) {
        sound(level, s.position(), SoundEvents.BELL_BLOCK, 3f, 0.6f);
    }

    /** The ring of white light closing in: floor outside it is sunlit. */
    static void noonRing(ServerLevel level, Vec3 centre, double y, double r) {
        if (r <= 0.2) return;
        int points = (int) Math.max(16, Math.min(160, r * 4));
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            level.sendParticles(ParticleTypes.END_ROD, centre.x + Math.cos(a) * r, y + 0.15, centre.z + Math.sin(a) * r,
                    1, 0, 0.05, 0, 0);
        }
    }

    /** A player standing in the sunlight burns. */
    static void sunlit(ServerLevel level, ServerPlayer p) {
        level.sendParticles(ParticleTypes.SMALL_FLAME, p.getX(), p.getY() + 0.1, p.getZ(), 8, 0.3, 0.05, 0.3, 0.01);
        sound(level, p.position(), SoundEvents.FIRE_AMBIENT, 1f, 1.2f);
    }

    /** The great crystal is lost: noon flares. */
    static void flare(ServerLevel level, Mob s) {
        sound(level, s.position(), SoundEvents.BLAZE_SHOOT, 4f, 0.5f);
        sound(level, s.position(), SoundEvents.BEACON_POWER_SELECT, 4f, 0.7f);
        level.sendParticles(ParticleTypes.FLAME, s.getX(), s.getY() + 1, s.getZ(), 80, 2, 2, 2, 0.3);
    }

    /** The Last Cold lands: frost runs out across the floor from under it, the lava hisses to stone. */
    static void crust(ServerLevel level, Vec3 centre, double y, double reach) {
        sound(level, centre, SoundEvents.LAVA_EXTINGUISH, 4f, 0.5f);
        sound(level, centre, SoundEvents.GLASS_BREAK, 3f, 0.4f);
        int points = 48;
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            double dx = Math.cos(a), dz = Math.sin(a);
            // Count 0 sends the offset as the particle's motion: a wave rolling outward.
            level.sendParticles(ParticleTypes.SNOWFLAKE, centre.x + dx, y + 0.2, centre.z + dz, 0, dx, 0, dz,
                    Math.min(1.2, reach / 20));
            level.sendParticles(ParticleTypes.CLOUD, centre.x + dx, y + 0.2, centre.z + dz, 0, dx, 0, dz,
                    Math.min(0.8, reach / 30));
        }
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent event, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, event, SoundSource.HOSTILE, volume, pitch);
    }
}
