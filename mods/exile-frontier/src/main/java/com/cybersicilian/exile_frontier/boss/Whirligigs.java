package com.cybersicilian.exile_frontier.boss;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Helicopter fireworks a boss flings: small rotors that leap up whirling, each chase a player at a hover, and burst on a
 * fuse. While one flies, a ring on the floor under it shows what its burst will hit; for the last {@code hold} ticks it
 * stops and the ring fills, so a player who keeps moving and then walks out of a full ring is never hit. The Foundry
 * Keeper's Whirligigs are these (docs/bosses/06 § Attacks); they are drawn in the boss's own server particles
 * ({@link Look}), with no entity or model, so they cost nothing to the client and no blow can hit them; but cold
 * quenches one (#2054): a snowball, a splash of water, a frost bolt, or water or ice within {@link #QUENCH_REACH} of it
 * ({@link ColdContact#near}) puts it out with a hiss before it bursts. The boss calls {@link #fling}, then
 * {@link #tick} every server tick, and hurts whoever {@link #covers} each burst point it gets back.
 */
public final class Whirligigs {
    /** Ticks a rotor climbs before it starts its chase. */
    private static final int CLIMB = 12;
    /** Rotor blade radius in blocks, and its turn a tick in radians. */
    private static final double BLADE = 0.45;
    private static final float SPIN = 0.7F;
    /** How far above and below the floor a body counts as under a burst. */
    private static final double BURST_HEIGHT = 3.5;
    /** How close cold must come to a rotor to put it out (#2054). */
    static final double QUENCH_REACH = 1.0;

    /**
     * The boss's own particles a rotor is drawn in: its blades' fire, its hub, the sparks it sheds and bursts into, the
     * ring on the floor under it, its burst's flash, and the steam it goes out in when cold quenches it.
     */
    public record Look(ParticleOptions blade, ParticleOptions hub, ParticleOptions sparks, ParticleOptions ring,
            ParticleOptions flash, ParticleOptions steam) {
    }

    private static final class Rotor {
        Vec3 at;
        Vec3 velocity;
        @Nullable final UUID chases;
        int age;

        Rotor(Vec3 at, Vec3 velocity, @Nullable UUID chases) {
            this.at = at;
            this.velocity = velocity;
            this.chases = chases;
        }
    }

    private final List<Rotor> rotors = new ArrayList<>();
    private final double hover;
    private final double speed;
    private final int fuse;
    private final int hold;
    private final double radius;
    private final Look look;

    /**
     * @param hover the height above the floor a rotor flies at, in blocks
     * @param speed how fast it chases, in blocks a tick
     * @param fuse ticks from its fling to its burst
     * @param hold the last ticks of its fuse, when it stops and its ring fills
     * @param radius how far from the point under it its burst hits, in blocks
     * @param look the particles it is drawn in
     */
    public Whirligigs(double hover, double speed, int fuse, int hold, double radius, Look look) {
        this.hover = hover;
        this.speed = speed;
        this.fuse = fuse;
        this.hold = hold;
        this.radius = radius;
        this.look = look;
    }

    /**
     * Flings {@code count} rotors up from {@code from}, fanned out round it, each chasing one of {@code targets} in
     * turn (the first takes the first rotor; with none, they hover where they climb to).
     */
    public void fling(Vec3 from, List<? extends LivingEntity> targets, int count, RandomSource random) {
        double start = random.nextDouble() * Math.PI * 2.0;
        for (int i = 0; i < count; i++) {
            double a = start + i * Math.PI * 2.0 / count;
            Vec3 velocity = new Vec3(Math.cos(a) * 0.18, 0.4 + random.nextDouble() * 0.1, Math.sin(a) * 0.18);
            UUID chases = targets.isEmpty() ? null : targets.get(i % targets.size()).getUUID();
            rotors.add(new Rotor(from, velocity, chases));
        }
    }

    public int size() {
        return rotors.size();
    }

    /** Where rotor {@code i} is now (GameTests). */
    Vec3 at(int i) {
        return rotors.get(i).at;
    }

    public void clear() {
        rotors.clear();
    }

    /** Whether a body standing at {@code at} is under the burst at {@code ground} (the floor under the rotor). */
    public boolean covers(Vec3 ground, Vec3 at) {
        double rise = at.y - ground.y;
        if (rise > BURST_HEIGHT || rise < -BURST_HEIGHT) return false;
        return Mth.square(at.x - ground.x) + Mth.square(at.z - ground.z) <= radius * radius;
    }

    /**
     * One server tick: every rotor climbs, chases or holds, and is drawn with its ring on the floor at {@code floorY};
     * returns the floor points under the rotors that burst this tick.
     */
    public List<Vec3> tick(ServerLevel level, double floorY) {
        List<Vec3> bursts = new ArrayList<>();
        rotors.removeIf(r -> {
            r.age++;
            fly(level, r, floorY);
            Vec3 ground = new Vec3(r.at.x, floorY, r.at.z);
            if (ColdContact.near(level, r.at, QUENCH_REACH)) {
                quench(level, r.at); // cold on hot iron: it goes out with a hiss and never bursts
                return true;
            }
            if (r.age >= fuse) {
                burst(level, r.at);
                bursts.add(ground);
                return true;
            }
            draw(level, r, ground);
            return false;
        });
        return bursts;
    }

    private void fly(ServerLevel level, Rotor r, double floorY) {
        double height = floorY + hover;
        if (r.age <= CLIMB) {
            r.at = r.at.add(r.velocity);
            r.velocity = r.velocity.scale(0.82);
            if (r.at.y > height + 1.5) r.at = new Vec3(r.at.x, height + 1.5, r.at.z);
            return;
        }
        double y = r.at.y + (height - r.at.y) * 0.1 + Math.sin(r.age * 0.3) * 0.03; // it bobs as it settles
        if (r.age >= fuse - hold) {
            r.at = new Vec3(r.at.x, y, r.at.z);
            return;
        }
        Entity chased = r.chases == null ? null : level.getEntity(r.chases);
        if (chased == null || !chased.isAlive()) {
            r.at = new Vec3(r.at.x, y, r.at.z);
            return;
        }
        double dx = chased.getX() - r.at.x;
        double dz = chased.getZ() - r.at.z;
        double d = Math.sqrt(dx * dx + dz * dz);
        double step = Math.min(speed, d);
        r.at = d < 1.0E-3 ? new Vec3(r.at.x, y, r.at.z)
                : new Vec3(r.at.x + dx / d * step, y, r.at.z + dz / d * step);
    }

    /** Two glowing blades turning about a sparking hub, a shower of sparks under it, and its ring on the floor. */
    private void draw(ServerLevel level, Rotor r, Vec3 ground) {
        double spin = r.age * SPIN;
        for (int blade = 0; blade < 2; blade++) {
            double a = spin + blade * Math.PI;
            level.sendParticles(look.blade(), r.at.x + Math.cos(a) * BLADE, r.at.y, r.at.z + Math.sin(a) * BLADE,
                    1, 0.0, 0.0, 0.0, 0.0);
        }
        level.sendParticles(look.hub(), r.at.x, r.at.y, r.at.z, 1, 0.05, 0.05, 0.05, 0.0);
        if (r.age % 2 == 0) {
            level.sendParticles(look.sparks(), r.at.x, r.at.y - 0.1, r.at.z, 0, 0.0, -1.0, 0.0, 0.15);
        }
        if (r.age > CLIMB && r.age % 3 == 0) {
            double filling = Math.max(0.0, (r.age - (fuse - hold)) / (double) hold);
            new GroundMark(ground, radius, look.ring()).draw(level, filling);
        }
        if (r.age == 1) {
            level.playSound(null, r.at.x, r.at.y, r.at.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE,
                    1.5F, 0.8F);
        } else if (r.age >= fuse - hold && r.age % 5 == 0) {
            // The fuse fizzes faster and higher as it runs out.
            float left = (fuse - r.age) / (float) hold;
            level.playSound(null, r.at.x, r.at.y, r.at.z, SoundEvents.FIREWORK_ROCKET_TWINKLE_FAR, SoundSource.HOSTILE,
                    1.0F, 1.6F - 0.6F * left);
        }
    }

    private void quench(ServerLevel level, Vec3 at) {
        level.sendParticles(look.steam(), at.x, at.y, at.z, 12, 0.25, 0.2, 0.25, 0.03);
        level.sendParticles(look.sparks(), at.x, at.y, at.z, 4, 0.1, 0.1, 0.1, 0.05);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 1.2F, 1.4F);
    }

    private void burst(ServerLevel level, Vec3 at) {
        level.sendParticles(look.sparks(), at.x, at.y, at.z, 40, 0.2, 0.2, 0.2, 0.25);
        level.sendParticles(look.blade(), at.x, at.y, at.z, 16, 0.6, 0.4, 0.6, 0.06);
        level.sendParticles(look.flash(), at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.HOSTILE, 2.5F, 0.9F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.HOSTILE, 1.5F, 1.0F);
    }
}
