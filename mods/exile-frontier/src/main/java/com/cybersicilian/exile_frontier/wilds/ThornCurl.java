package com.cybersicilian.exile_frontier.wilds;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * The Thornback's verb (#2487): <b>bristle</b>. It rattles at whoever comes near (the tell, {@link ThornbackEntity}),
 * and the first blow that lands on it curls it into a ball with a snap. For {@link #CURLED} ticks it does not move
 * or bite, takes {@link #BALL_TAKES} of every blow, and pricks whoever strikes it by hand or held weapon for its own
 * attack damage. Then it uncurls, and for {@link #WARY} ticks it cannot curl again: that is when to hit it. Arrows and
 * other blows from a distance prick nobody.
 *
 * <p>With its quills broken ({@link WildParts#QUILLS}) it still curls, but the ball pricks nobody.
 */
final class ThornCurl extends Goal {
    static final int CURLED = 60, WARY = 60;
    static final float BALL_TAKES = 0.2F;

    private final ThornbackEntity thornback;
    private int curled, wary, pricked = -1;

    ThornCurl(ThornbackEntity thornback) {
        this.thornback = thornback;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    boolean curled() {
        return curled > 0;
    }

    /** A blow landed on it uncurled: it curls, unless it has only just uncurled. */
    void struck() {
        if (curled == 0 && wary == 0) curl();
    }

    /** Curls with a snap. Also the GameTests' way in. */
    void curl() {
        curled = CURLED;
        thornback.getNavigation().stop();
        thornback.act();
        thornback.playSound(SoundEvents.ARMADILLO_ROLL, 1.2F, 0.8F);
    }

    /** A blow on the ball: whoever struck it by hand is pricked, once a tick. */
    void prick(DamageSource source) {
        if (thornback.broken(WildParts.QUILLS) || pricked == thornback.tickCount) return;
        if (source.getDirectEntity() instanceof LivingEntity striker && striker != thornback && striker.isAlive()) {
            pricked = thornback.tickCount;
            striker.hurt(thornback.damageSources().thorns(thornback), (float) thornback.getAttributeValue(
                    net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
            thornback.playSound(SoundEvents.THORNS_HIT, 1.0F, 1.0F);
        }
    }

    /** The wary spell runs down whether or not the goal does. */
    @Override
    public boolean canUse() {
        if (wary > 0 && curled == 0) wary--;
        return curled > 0;
    }

    @Override
    public boolean canContinueToUse() {
        return curled > 0 && thornback.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        thornback.getNavigation().stop();
        if (--curled <= 0) uncurl();
    }

    private void uncurl() {
        curled = 0;
        wary = WARY;
        thornback.playSound(SoundEvents.ARMADILLO_UNROLL_FINISH, 1.0F, 0.8F);
    }

    @Override
    public void stop() {
        if (curled > 0) uncurl();
    }

    /** GameTests: whether it has just uncurled and cannot curl again yet. */
    boolean wary() {
        return curled == 0 && wary > 0;
    }
}
