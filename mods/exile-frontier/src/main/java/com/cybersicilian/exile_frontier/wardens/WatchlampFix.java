package com.cybersicilian.exile_frontier.wardens;

import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Watchlamp's verb (#3486): <b>fix</b>. It holds its lamp on one target and counts {@link #FIX} ticks, the light
 * narrowing and the eye whining higher all the while (the tell), and at the end of the count it burns: a blow of
 * {@link #WEIGHT} times its attack that sets its mark alight.
 *
 * <p>Two answers, and both start the count over: break its line of sight (it waits {@link #LOST} ticks for its mark
 * to show again, then gives up), or strike the lamp ({@link #jolt}). With the lens broken it cannot fix at all and
 * only walks at you.
 */
final class WatchlampFix extends Goal {
    static final int FIX = 40, LOST = 60, COOLDOWN = 60, BURNS = 4;
    static final double MIN = 3.0, MAX = 20.0;
    static final float WEIGHT = 1.5F;

    private final WardenEntity lamp;
    private @Nullable LivingEntity mark;
    private int count, lost, cooldown;
    private boolean over = true;

    WatchlampFix(WardenEntity lamp) {
        this.lamp = lamp;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = lamp.getTarget();
        if (target == null || !target.isAlive() || lamp.broken(WardenParts.LAMP)) return false;
        double d = lamp.distanceTo(target);
        return d >= MIN && d <= MAX && lamp.hasLineOfSight(target);
    }

    @Override
    public boolean canContinueToUse() {
        return !over && lamp.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        LivingEntity target = lamp.getTarget();
        if (target != null) fix(target);
    }

    /** Turns its lamp on {@code target}: the start of a count. Also the GameTests' way in. */
    void fix(LivingEntity target) {
        mark = target;
        count = lost = 0;
        over = false;
        lamp.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (mark == null || !mark.isAlive() || lamp.broken(WardenParts.LAMP) || lamp.still()) {
            over = true;
            return;
        }
        lamp.face(mark.position());
        if (!lamp.hasLineOfSight(mark)) {
            count = 0; // out of sight: the count starts over when its mark shows again
            if (++lost > LOST) over = true;
            return;
        }
        lost = 0;
        if (count == 0) {
            lamp.tell();
            lamp.playSound(SoundEvents.BEACON_ACTIVATE, 1.0F, 1.6F);
        }
        count++;
        beam();
        if (count % 8 == 0) lamp.playSound(SoundEvents.BEACON_AMBIENT, 1.5F, 1.0F + count * 0.025F);
        if (count < FIX) return;
        lamp.act();
        lamp.playSound(SoundEvents.FIRECHARGE_USE, 1.5F, 0.8F);
        if (lamp.strike(mark, WEIGHT)) mark.igniteForSeconds(BURNS);
        over = true;
        cooldown = COOLDOWN;
    }

    /** The tell: motes strung from the eye to its mark, scattered wide at first and drawn to a line by the end. */
    private void beam() {
        Vec3 from = lamp.getEyePosition(), to = mark.position().add(0.0, mark.getBbHeight() * 0.5, 0.0);
        double wide = 0.4 * (1.0 - (double) count / FIX);
        int points = (int) Math.ceil(from.distanceTo(to));
        for (int i = 1; i <= points; i++) {
            lamp.puff(count > FIX - 10 ? ParticleTypes.FLAME : ParticleTypes.END_ROD, from.lerp(to, (double) i / points), 1, wide);
        }
    }

    /** A blow cracked the lamp: the count starts over. */
    void jolt() {
        if (over) return;
        count = 0;
        lamp.playSound(SoundEvents.GLASS_HIT, 1.5F, 0.7F);
    }

    @Override
    public void stop() {
        mark = null;
        over = true;
        if (cooldown == 0) cooldown = COOLDOWN / 2;
    }

    /** GameTests: how far its count has run, and whether the fixing is over. */
    int count() {
        return count;
    }

    boolean over() {
        return over;
    }
}
