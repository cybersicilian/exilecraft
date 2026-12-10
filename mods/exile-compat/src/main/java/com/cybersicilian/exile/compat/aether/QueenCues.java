package com.cybersicilian.exile.compat.aether;

import com.cybersicilian.exile.rules.boss.ChallengeOrder;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * What the Queen's fight shows and sounds (#731): the challenge rings, the lane, the wind-up chime, the flash, the
 * Tilt's horn, the parry's clang. Every tell is seen and heard by everyone in the hall, in the world, never as text.
 * Our own sounds ({@code lunge_windup}, {@code parry}, {@code tilt_horn} in the plan) stand in as vanilla ones until
 * they are made.
 */
final class QueenCues {
    private static final DustParticleOptions LANE_SHOWN = new DustParticleOptions(new Vector3f(0.55f, 0.6f, 0.72f), 0.8f);
    private static final DustParticleOptions LANE_LOCKED = new DustParticleOptions(new Vector3f(0.85f, 0.9f, 1f), 1.2f);

    private QueenCues() {}

    /** The silver ring over the challenged player's head; a faint one over the next in turn. */
    static void marks(ServerLevel level, ChallengeOrder<UUID> order, long now) {
        ring(level, QueenFight.player(level, order.current()), 12, 0.55, ParticleTypes.END_ROD);
        if (order.size() > 1 && now % 8 == 0) ring(level, QueenFight.player(level, order.after(1)), 6, 0.45, ParticleTypes.WAX_OFF);
    }

    private static void ring(ServerLevel level, ServerPlayer p, int points, double radius, ParticleOptions kind) {
        if (p == null) return;
        double y = p.getY() + p.getBbHeight() + 0.35;
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            level.sendParticles(kind, p.getX() + Math.cos(a) * radius, y, p.getZ() + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    /** The lane on the floor: its two edges and a centre line, dim while she aims, bright once locked. */
    static void lane(ServerLevel level, Vec3 from, Vec3 dir, double y, double width, double reach, boolean locked) {
        DustParticleOptions dust = locked ? LANE_LOCKED : LANE_SHOWN;
        Vec3 side = new Vec3(-dir.z, 0, dir.x).scale(width / 2);
        for (double r = 1; r <= reach; r += 1) {
            Vec3 c = new Vec3(from.x + dir.x * r, y + 0.1, from.z + dir.z * r);
            level.sendParticles(dust, c.x + side.x, c.y, c.z + side.z, 1, 0, 0, 0, 0);
            level.sendParticles(dust, c.x - side.x, c.y, c.z - side.z, 1, 0, 0, 0, 0);
            if (((int) r) % 2 == 0) level.sendParticles(dust, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        }
    }

    /** The tell starts: a rising chime for a lunge, the long horn for the Tilt. */
    static void windup(ServerLevel level, Mob q, boolean tilt) {
        if (tilt) sound(level, q.position(), SoundEvents.RAID_HORN.value(), 3f, 1.25f);
        else sound(level, q.position(), SoundEvents.NOTE_BLOCK_CHIME.value(), 1.5f, 0.9f);
        level.sendParticles(ParticleTypes.END_ROD, q.getX(), q.getY() + q.getBbHeight() * 0.7, q.getZ(), 10, 0.6, 0.3, 0.6, 0.02);
    }

    /** The lane locks: the chime rises. */
    static void locked(ServerLevel level, Mob q) {
        sound(level, q.position(), SoundEvents.NOTE_BLOCK_CHIME.value(), 1.5f, 1.4f);
    }

    /** The lance-tip flashes: raise the guard now. */
    static void flash(ServerLevel level, Mob q, Vec3 dir) {
        Vec3 tip = q.getEyePosition().add(dir.scale(1.4));
        level.sendParticles(ParticleTypes.END_ROD, tip.x, tip.y, tip.z, 16, 0.08, 0.08, 0.08, 0.12);
        level.sendParticles(ParticleTypes.FIREWORK, tip.x, tip.y, tip.z, 4, 0.02, 0.02, 0.02, 0.02);
        sound(level, tip, SoundEvents.AMETHYST_BLOCK_CHIME, 2f, 2f);
    }

    /** She darts. */
    static void dart(ServerLevel level, Mob q) {
        sound(level, q.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.7f);
    }

    static void trail(ServerLevel level, Mob q) {
        level.sendParticles(ParticleTypes.CLOUD, q.getX(), q.getY() + 0.8, q.getZ(), 2, 0.2, 0.3, 0.2, 0.01);
    }

    /** A parry: the clang, sparks where the lance met the shield. */
    static void parried(ServerLevel level, Mob q, ServerPlayer p, boolean tilt) {
        Vec3 at = p.getEyePosition().add(q.position().subtract(p.position()).normalize().scale(0.6));
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, tilt ? 30 : 16, 0.2, 0.2, 0.2, 0.4);
        sound(level, at, SoundEvents.SHIELD_BLOCK, 2f, tilt ? 0.6f : 0.85f);
        sound(level, at, SoundEvents.ANVIL_LAND, tilt ? 1.2f : 0.7f, 1.6f);
    }

    /** At half health she plants her lance and salutes. */
    static void salute(ServerLevel level, Mob q) {
        sound(level, q.position(), SoundEvents.BELL_BLOCK, 2f, 1.2f);
        level.sendParticles(ParticleTypes.END_ROD, q.getX(), q.getY() + 1, q.getZ(), 30, 0.3, 1.2, 0.3, 0.03);
    }

    static void blink(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1, at.z, 20, 0.4, 0.8, 0.4, 0.05);
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent event, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, event, SoundSource.HOSTILE, volume, pitch);
    }
}
