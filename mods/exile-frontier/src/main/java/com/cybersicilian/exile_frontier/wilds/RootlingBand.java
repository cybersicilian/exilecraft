package com.cybersicilian.exile_frontier.wilds;

import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

/**
 * The Rootling's verb (#2487): <b>mob</b>. It rushes only as one of a band: with {@link #BAND} or more rootlings of
 * any form within {@link #NEAR} blocks it chitters, head up (the tell, {@link #CHITTER} ticks, and every bandmate in
 * earshot answers), and then the whole band closes at once. With fewer it will not close at all: it backs off and
 * waits for the others (the entity's avoid goal). So a doorway or a log pile that takes them one at a time is the
 * answer, and so is thinning the band until the rest lose their nerve.
 */
final class RootlingBand extends MeleeAttackGoal {
    static final int BAND = 3, CHITTER = 15;
    static final double NEAR = 8.0;

    private final RootlingEntity rootling;
    private int chitter;

    RootlingBand(RootlingEntity rootling) {
        super(rootling, 1.25, true);
        this.rootling = rootling;
    }

    /** How many rootlings stand together here, itself counted. */
    int band() {
        List<RootlingEntity> near = rootling.level().getEntitiesOfClass(RootlingEntity.class,
                rootling.getBoundingBox().inflate(NEAR, 3.0, NEAR), LivingEntity::isAlive);
        return near.size();
    }

    /** Whether it has the numbers to rush. */
    boolean bold() {
        return band() >= BAND;
    }

    @Override
    public boolean canUse() {
        return bold() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return (chitter > 0 || bold()) && super.canContinueToUse();
    }

    @Override
    public void start() {
        chitter();
        super.start();
    }

    /** Chitters: the start of a rush. Also the GameTests' way in. */
    void chitter() {
        chitter = CHITTER;
        rootling.getNavigation().stop();
        rootling.tell();
        rootling.playSound(SoundEvents.ARMADILLO_BRUSH, 1.0F, 1.6F);
    }

    @Override
    public void tick() {
        if (chitter > 0) {
            LivingEntity target = rootling.getTarget();
            if (target != null) rootling.getLookControl().setLookAt(target);
            rootling.getNavigation().stop();
            if (--chitter == 0) rootling.act();
            return;
        }
        super.tick();
    }

    /** GameTests: whether it is still chittering. */
    boolean chittering() {
        return chitter > 0;
    }
}
