package com.cybersicilian.exile_frontier.wilds;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Gloom Skink's verb (#2487): the <b>tongue snare</b>. It anchors where it clings and swells its violet throat for
 * {@link #ANCHOR} ticks, a thread of violet motes running from it to its mark (the tell), then whips its tongue out up
 * to {@link #REACH} blocks and reels the mark in to its jaws: out of cover, off a ledge, away from the party. It needs
 * no clear line once the tongue is out, only when it starts to swell.
 *
 * <p>The answer is to hit it while it swells: any blow that lands makes it swallow the tongue ({@link #flinch}) and
 * gag for {@link #GAG} ticks. Destroy its throat ({@link WildParts#THROAT}) and it has no snare at all.
 */
final class SkinkSnare extends Goal {
    static final int ANCHOR = 25, COOLDOWN = 100, GAG = 60;
    static final double MIN = 4.0, REACH = 12.0, REEL = 0.2, REEL_MAX = 2.2, LIFT = 0.35;
    static final float WEIGHT = 0.5F;

    private final SkinkEntity skink;
    private int anchor, cooldown;
    private boolean over = true;
    private @Nullable LivingEntity mark;

    SkinkSnare(SkinkEntity skink) {
        this.skink = skink;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = skink.getTarget();
        if (target == null || !target.isAlive() || skink.broken(WildParts.THROAT)) return false;
        double d = skink.distanceTo(target);
        return d >= MIN && d <= REACH && skink.getSensing().hasLineOfSight(target);
    }

    @Override
    public boolean canContinueToUse() {
        return !over && skink.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        LivingEntity target = skink.getTarget();
        if (target != null) anchor(target);
    }

    /** Anchors and swells at {@code target}: the start of a snare. Also the GameTests' way in. */
    void anchor(LivingEntity target) {
        mark = target;
        anchor = ANCHOR;
        over = false;
        skink.getNavigation().stop();
        skink.tell();
        skink.playSound(SoundEvents.FROG_AMBIENT, 1.5F, 0.4F);
    }

    @Override
    public void tick() {
        if (mark == null || !mark.isAlive()) {
            over = true;
            return;
        }
        skink.face(mark.position());
        if (anchor % 5 == 0) thread();
        if (--anchor > 0) return;
        over = true;
        cooldown = COOLDOWN;
        if (skink.distanceTo(mark) > REACH + 2.0) return;
        reel(mark);
    }

    /** The tell: violet motes strung from its throat to its mark. */
    private void thread() {
        Vec3 from = skink.getEyePosition(), to = mark.position().add(0.0, mark.getBbHeight() * 0.5, 0.0);
        int points = (int) Math.ceil(from.distanceTo(to));
        for (int i = 1; i <= points; i++) {
            skink.puff(ParticleTypes.WITCH, from.lerp(to, (double) i / points), 1, 0.02);
        }
    }

    /** The tongue lands: the mark is struck lightly and thrown at the skink. */
    void reel(LivingEntity victim) {
        skink.act();
        skink.playSound(SoundEvents.FROG_TONGUE, 1.5F, 0.5F);
        skink.strike(victim, WEIGHT);
        Vec3 to = skink.position().subtract(victim.position());
        double speed = Math.min(REEL_MAX, to.length() * REEL);
        Vec3 pull = to.lengthSqr() < 1.0E-4 ? Vec3.ZERO : to.normalize().scale(speed);
        victim.setDeltaMovement(pull.x, pull.y + LIFT, pull.z);
        victim.hasImpulse = true;
        victim.hurtMarked = true;
    }

    /** Struck while it swells: it swallows the tongue and gags. */
    void flinch() {
        if (over) return;
        over = true;
        cooldown = GAG;
        skink.playSound(SoundEvents.FROG_HURT, 1.5F, 0.4F);
    }

    @Override
    public void stop() {
        mark = null;
        over = true;
        if (cooldown == 0) cooldown = COOLDOWN;
    }

    /** GameTests: whether it is still swelling. */
    boolean anchoring() {
        return !over;
    }
}
