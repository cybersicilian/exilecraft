package com.cybersicilian.exile_frontier.wilds;

import java.util.EnumSet;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Canyon Leaper's verb (#2487): <b>leap</b>. It braces low against the rock for {@link #BRACE} ticks, its tail
 * curling up and grit falling from under its feet (the tell), then springs up to {@link #MAX} blocks in one bound,
 * across any gap and up onto any ledge, and lands on the mark it chose when it braced: a perch is no safety, and
 * stepping along the ledge is the answer. Whoever is within {@link #HIT} of where it lands is struck.
 */
final class SkinkLeap extends Goal {
    static final int BRACE = 20, FLIGHT = 18, COOLDOWN = 70;
    static final double MIN = 5.0, MAX = 14.0, HIT = 1.8;

    private final SkinkEntity skink;
    private int brace, airborne, cooldown;
    private boolean leapt, landed = true;
    private @Nullable Vec3 mark;

    SkinkLeap(SkinkEntity skink) {
        this.skink = skink;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = skink.getTarget();
        if (target == null || !target.isAlive() || skink.broken(WildParts.LEGS)) return false;
        if (!skink.onGround() && !skink.onClimbable()) return false;
        double d = skink.distanceTo(target);
        return d >= MIN && d <= MAX && skink.getSensing().hasLineOfSight(target);
    }

    @Override
    public boolean canContinueToUse() {
        return !landed && skink.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        LivingEntity target = skink.getTarget();
        if (target != null) aim(target.position());
    }

    /** Braces and fixes the landing on {@code at}: the start of a leap. Also the GameTests' way in. */
    void aim(Vec3 at) {
        mark = at;
        brace = BRACE;
        airborne = 0;
        leapt = landed = false;
        skink.getNavigation().stop();
        skink.tell();
        skink.playSound(SoundEvents.FROG_TONGUE, 1.0F, 0.5F);
    }

    @Override
    public void tick() {
        if (mark == null) {
            landed = true;
            return;
        }
        if (!leapt) {
            skink.face(mark);
            if (brace % 4 == 0) skink.puff(grit(), skink.position().add(0.0, 0.1, 0.0), 3, 0.3);
            if (--brace > 0) return;
            skink.letGo(FLIGHT);
            skink.leapTo(mark, FLIGHT);
            leapt = true;
            skink.act();
            skink.playSound(SoundEvents.FROG_LONG_JUMP, 1.0F, 1.0F);
            return;
        }
        if (++airborne > 3 && skink.onGround() || airborne > FLIGHT * 3) land();
    }

    private void land() {
        landed = true;
        skink.puff(grit(), skink.position().add(0.0, 0.1, 0.0), 12, 0.5);
        for (Player p : skink.playersNear(skink.position(), HIT, 1.5)) skink.strike(p, 1.0F);
    }

    private static BlockParticleOption grit() {
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.TERRACOTTA.defaultBlockState());
    }

    @Override
    public void stop() {
        mark = null;
        landed = true;
        cooldown = COOLDOWN;
    }

    /** GameTests: whether it is still braced, and whether the leap is over. */
    boolean bracing() {
        return mark != null && !leapt;
    }

    boolean over() {
        return landed;
    }

    @Nullable Vec3 mark() {
        return mark;
    }
}
