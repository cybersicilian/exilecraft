package com.cybersicilian.exile_frontier.wilds;

import java.util.EnumSet;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Mudback's verb (docs/plans/mob-rosters.md): <b>bury</b>. On sand, clay, mud or gravel
 * ({@code #exile_frontier:mudback_ground}) with nobody to fight it digs itself under ({@link #DIG} ticks) and lies
 * still: only its shell top shows as a low mound, and on wet ground a line of bubbles rises from it every
 * {@link #BUBBLE} ticks. When a player comes within {@link #TREAD} blocks the mound shivers ({@link #SHIVER} ticks,
 * the tell) and it heaves up: everyone within {@link #HEAVE} blocks takes its blow and is thrown.
 *
 * <p>A blow on the mound brings it up early and dazed (slowed and weakened for {@link #DAZE} ticks), so the answer
 * is to read the sand and strike first, or to walk the grass line. It goes under again after {@link #REST} ticks
 * with nothing to fight, unless its claws are broken.
 */
final class MudbackBury extends Goal {
    static final int DIG = 30, SHIVER = 12, BUBBLE = 30, DAZE = 80, REST = 200;
    static final double TREAD = 1.6, HEAVE = 2.5;

    private final ScuttlerEntity mudback;
    private int digging, shiver, idle;

    MudbackBury(ScuttlerEntity mudback) {
        this.mudback = mudback;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    /** Whether the ground under it is ground it can lie under. */
    boolean softGround() {
        return mudback.onGround() && mudback.level().getBlockState(mudback.getBlockPosBelowThatAffectsMyMovement())
                .is(LandfallFauna.MUDBACK_GROUND);
    }

    @Override
    public boolean canUse() {
        if (mudback.buried()) return true;
        if (mudback.getTarget() != null) {
            idle = 0;
            return false;
        }
        return ++idle >= REST / 2 && !mudback.broken(LandfallParts.CLAWS) && softGround(); // canUse runs every other tick
    }

    @Override
    public boolean canContinueToUse() {
        return mudback.buried() || digging > 0 || shiver > 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        if (!mudback.buried()) {
            digging = DIG;
            mudback.playSound(SoundEvents.SAND_BREAK, 1.0F, 0.6F);
        }
    }

    @Override
    public void tick() {
        mudback.getNavigation().stop();
        mudback.setTarget(null);
        if (digging > 0) {
            dust(4);
            if (--digging == 0) mudback.setBuried(true);
            return;
        }
        if (shiver > 0) {
            dust(2);
            if (--shiver == 0) heave(false);
            return;
        }
        if (mudback.tickCount % BUBBLE == 0 && mudback.level().isRainingAt(mudback.blockPosition().above())
                || mudback.tickCount % BUBBLE == 0 && mudback.isInWaterOrBubble()) {
            mudback.puff(ParticleTypes.BUBBLE_POP, mudback.position().add(0.0, 0.5, 0.0), 3, 0.2);
        }
        if (!softGround()) { // the ground went from under it
            heave(true);
            return;
        }
        if (!mudback.playersNear(mudback.position(), TREAD, 2.0).isEmpty()) shiver();
    }

    /** The mound shivers: the tell. Also the GameTests' way in. */
    void shiver() {
        shiver = SHIVER;
        mudback.tell();
        mudback.playSound(SoundEvents.SAND_STEP, 1.0F, 0.5F);
    }

    /** Comes up: a blow on everyone close, unless it was dug out ({@code dazed}). */
    void heave(boolean dazed) {
        mudback.setBuried(false);
        shiver = 0;
        idle = 0;
        mudback.act();
        mudback.playSound(SoundEvents.SAND_BREAK, 1.2F, 0.5F);
        dust(16);
        if (dazed) {
            mudback.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DAZE, 3));
            mudback.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, DAZE, 1));
            return;
        }
        for (Player near : mudback.playersNear(mudback.position(), HEAVE, 2.0)) {
            if (mudback.strike(near, 1.0F)) {
                Vec3 away = near.position().subtract(mudback.position()).multiply(1.0, 0.0, 1.0);
                Vec3 push = away.lengthSqr() < 1.0E-4 ? Vec3.ZERO : away.normalize().scale(0.5);
                near.push(push.x, 0.55, push.z);
                near.hurtMarked = true;
            }
        }
    }

    /** Struck while under: up early, and dazed. */
    void struck() {
        if (mudback.buried() || digging > 0) {
            digging = 0;
            heave(true);
        }
    }

    private void dust(int count) {
        BlockState ground = mudback.level().getBlockState(mudback.getBlockPosBelowThatAffectsMyMovement());
        if (!ground.isAir()) {
            mudback.puff(new BlockParticleOption(ParticleTypes.BLOCK, ground), mudback.position().add(0.0, 0.2, 0.0), count, 0.6);
        }
    }

    /** GameTests: whether the mound is shivering. */
    boolean shivering() {
        return shiver > 0;
    }
}
