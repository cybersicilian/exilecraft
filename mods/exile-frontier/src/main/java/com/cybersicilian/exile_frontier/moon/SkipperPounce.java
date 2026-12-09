package com.cybersicilian.exile_frontier.moon;

import java.util.EnumSet;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The regolith skippers' verb (#2654): <b>pounce from afar</b>. It crouches {@link #CROUCH} ticks looking at its mark
 * (the tell: it scrapes dust and its eyes are on where it will land), then leaps up to {@link #MAX} blocks in one arc
 * and lands on the mark it chose when it crouched, so stepping aside is the answer. Whoever is within {@link #HIT} of
 * where it lands is struck.
 *
 * <p>The Shardskipper instead marks {@link #SHORT} blocks short of its prey, and its landing throws up a cloud of
 * regolith that blinds anyone within {@link #CLOUD} for {@link #BLIND} ticks; it is ready to leap again soon after.
 */
final class SkipperPounce extends Goal {
    static final int CROUCH = 15, FLIGHT = 20, BLIND = 60, COOLDOWN = 60, COOLDOWN_SHARD = 30;
    static final double MIN = 4.0, MAX = 12.0, HIT = 1.8, SHORT = 3.0, CLOUD = 3.5;

    private final SkipperEntity skipper;
    private int crouch, airborne, cooldown;
    private boolean leapt, landed;
    private @Nullable Vec3 mark;

    SkipperPounce(SkipperEntity skipper) {
        this.skipper = skipper;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = skipper.getTarget();
        if (target == null || !target.isAlive() || !skipper.onGround() || skipper.broken(MoonParts.LEGS)) return false;
        double d = skipper.distanceTo(target);
        return d >= MIN && d <= MAX && skipper.getSensing().hasLineOfSight(target);
    }

    @Override
    public boolean canContinueToUse() {
        return !landed && skipper.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        LivingEntity target = skipper.getTarget();
        if (target != null) aim(target.position());
    }

    /** Crouches and fixes the landing on {@code at} (or short of it): the start of a pounce. Also the GameTests' way in. */
    void aim(Vec3 at) {
        Vec3 from = skipper.position();
        Vec3 flat = new Vec3(at.x - from.x, 0.0, at.z - from.z);
        double d = Math.min(flat.length(), MAX);
        if (skipper.blinds()) d = Math.max(0.0, d - SHORT);
        mark = flat.lengthSqr() < 1.0E-4 ? at : from.add(flat.normalize().scale(d)).add(0.0, at.y - from.y, 0.0);
        crouch = CROUCH;
        airborne = 0;
        leapt = landed = false;
        skipper.getNavigation().stop();
        skipper.tell();
        skipper.playSound(SoundEvents.SILVERFISH_AMBIENT, 1.0F, 0.5F);
    }

    @Override
    public void tick() {
        if (mark == null) {
            landed = true;
            return;
        }
        if (!leapt) {
            skipper.face(mark);
            if (skipper.level() instanceof ServerLevel level && crouch % 4 == 0) {
                level.sendParticles(dust(), skipper.getX(), skipper.getY() + 0.1, skipper.getZ(), 4, 0.3, 0.05, 0.3, 0.02);
            }
            if (--crouch <= 0) leap();
            return;
        }
        airborne++;
        if (airborne > 3 && skipper.onGround() || airborne > FLIGHT * 3) land();
    }

    /** The leap: the arc that brings it down on the mark in about {@link #FLIGHT} ticks under its own gravity and drag. */
    private void leap() {
        Vec3 from = skipper.position();
        double dx = mark.x - from.x, dz = mark.z - from.z, d = Math.sqrt(dx * dx + dz * dz);
        double g = Math.max(0.005, skipper.getGravity());
        // Air drag is 0.91 a tick across, so a speed h covers h(1 - 0.91^T)/0.09 in T ticks.
        double h = d < 1.0E-3 ? 0.0 : d * 0.09 / (1.0 - Math.pow(0.91, FLIGHT));
        double vy = g * FLIGHT / 2.0 + Math.max(0.0, mark.y - from.y) / FLIGHT;
        skipper.setDeltaMovement(d < 1.0E-3 ? 0.0 : dx / d * h, vy, d < 1.0E-3 ? 0.0 : dz / d * h);
        skipper.hasImpulse = true;
        leapt = true;
        skipper.act();
        skipper.playSound(SoundEvents.GOAT_LONG_JUMP, 1.0F, 1.4F);
    }

    private void land() {
        landed = true;
        if (!(skipper.level() instanceof ServerLevel level)) return;
        Vec3 at = skipper.position();
        skipper.playSound(SoundEvents.SAND_FALL, 1.2F, 0.6F);
        if (skipper.blinds()) {
            level.sendParticles(dust(), at.x, at.y + 0.6, at.z, 60, CLOUD * 0.5, 0.6, CLOUD * 0.5, 0.02);
            for (Player p : level.getEntitiesOfClass(Player.class, new AABB(at, at).inflate(CLOUD, 2.0, CLOUD),
                    p -> p.isAlive() && !p.isSpectator() && p.position().distanceTo(at) <= CLOUD)) {
                p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND, 0), skipper);
            }
            cooldown = COOLDOWN_SHARD;
            return;
        }
        level.sendParticles(dust(), at.x, at.y + 0.1, at.z, 16, 0.6, 0.1, 0.6, 0.05);
        for (Player p : level.getEntitiesOfClass(Player.class, skipper.getBoundingBox().inflate(HIT, 1.0, HIT),
                p -> p.isAlive() && !p.isSpectator())) {
            skipper.strike(p, 1.0F);
        }
        cooldown = COOLDOWN;
    }

    private static BlockParticleOption dust() {
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.WHITE_CONCRETE_POWDER.defaultBlockState());
    }

    @Override
    public void stop() {
        mark = null;
        if (!landed) cooldown = COOLDOWN;
    }

    /** GameTests: whether it is still crouched, in the air, or done. */
    boolean crouching() {
        return mark != null && !leapt;
    }

    boolean airborne() {
        return leapt && !landed;
    }

    boolean done() {
        return landed;
    }

    @Nullable Vec3 mark() {
        return mark;
    }
}
