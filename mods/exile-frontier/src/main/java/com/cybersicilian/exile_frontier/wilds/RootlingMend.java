package com.cybersicilian.exile_frontier.wilds;

import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jetbrains.annotations.Nullable;

/**
 * The Rootling Mender's verb (#2487): <b>mend</b>. It finds the most hurt rootling within {@link #SEEK} blocks, trots
 * to within {@link #REACH} of it, stops and bends to it for {@link #TEND} ticks (the tell: it stands quite still,
 * resin-yellow chest forward), and then licks sap onto it, closing {@link #HEAL} health every {@link #LICK} ticks for
 * as long as it is left alone, up to {@link #SPELL} ticks. It never mends itself.
 *
 * <p>Any blow that lands on the Mender stops it and puts it off for {@link #SHAKEN} ticks, and it must stand still to
 * do it, so the answer is to reach it or shoot it first: kill the healer.
 */
final class RootlingMend extends Goal {
    static final int TEND = 15, LICK = 10, SPELL = 80, COOLDOWN = 60, SHAKEN = 100;
    static final double SEEK = 10.0, REACH = 2.5;
    static final float HEAL = 2.0F;

    private final RootlingEntity mender;
    private @Nullable RootlingEntity patient;
    private int tend, spell, cooldown;
    private boolean licking, over = true;

    RootlingMend(RootlingEntity mender) {
        this.mender = mender;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** The most hurt living bandmate in reach of its nose, or null. */
    @Nullable RootlingEntity hurtBandmate() {
        return mender.level().getEntitiesOfClass(RootlingEntity.class, mender.getBoundingBox().inflate(SEEK, 3.0, SEEK),
                        r -> r != mender && r.isAlive() && r.getHealth() < r.getMaxHealth()).stream()
                .min(Comparator.comparingDouble(r -> r.getHealth() / r.getMaxHealth())).orElse(null);
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        patient = hurtBandmate();
        return patient != null;
    }

    @Override
    public boolean canContinueToUse() {
        return !over && mender.isAlive() && patient != null && patient.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        over = licking = false;
        tend = spell = 0;
    }

    /** Stops and bends to {@code bandmate}: the start of a mending. Also the GameTests' way in. */
    void tend(RootlingEntity bandmate) {
        patient = bandmate;
        over = licking = false;
        spell = 0;
        tend = TEND;
        mender.getNavigation().stop();
        mender.tell();
        mender.playSound(SoundEvents.ARMADILLO_BRUSH, 1.0F, 0.8F);
    }

    @Override
    public void tick() {
        if (patient == null || !patient.isAlive()) {
            over = true;
            return;
        }
        if (tend == 0 && !licking) { // still on its way
            if (mender.distanceTo(patient) > REACH) {
                mender.getNavigation().moveTo(patient, 1.15);
                return;
            }
            tend(patient);
            return;
        }
        mender.face(patient.position());
        mender.getNavigation().stop();
        if (!licking) {
            if (--tend > 0) return;
            licking = true;
        }
        if (mender.distanceTo(patient) > REACH + 1.0 || patient.getHealth() >= patient.getMaxHealth() || spell >= SPELL) {
            over = true;
            return;
        }
        if (spell++ % LICK == 0) {
            patient.heal(HEAL);
            mender.act();
            mender.playSound(SoundEvents.HONEY_DRINK, 0.6F, 1.4F);
            mender.puff(ParticleTypes.HAPPY_VILLAGER, patient.position().add(0.0, patient.getBbHeight() * 0.6, 0.0), 4, 0.3);
        }
    }

    /** Struck: it stops, and is put off mending for a while. */
    void struck() {
        if (over) return;
        over = true;
        cooldown = SHAKEN;
    }

    @Override
    public void stop() {
        patient = null;
        over = true;
        if (cooldown == 0) cooldown = COOLDOWN;
    }

    /** GameTests: whether it is bent to a bandmate but not yet licking, and whether it is licking. */
    boolean tending() {
        return !over && tend > 0 && !licking;
    }

    boolean licking() {
        return !over && licking;
    }

    boolean over() {
        return over;
    }
}
