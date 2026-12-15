package com.cybersicilian.exile_frontier.wilds;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Wall Skink's verb (#2487): <b>climb</b>, and drop. It scales the wall after its mark as any skink does; once it
 * is {@link #ABOVE} blocks or more over a target within {@link #NEAR} of the wall, it hisses for {@link #HISS} ticks
 * (the tell: a dry hiss from overhead), then lets go and falls on where the target stood. Whoever is within
 * {@link #HIT} of where it lands takes a heavy blow ({@link #WEIGHT} times its bite), so looking up and stepping off
 * the spot is the answer.
 */
final class SkinkDrop extends Goal {
    static final int HISS = 15, COOLDOWN = 80, FALL_LIMIT = 100;
    static final double ABOVE = 3.0, NEAR = 3.0, HIT = 1.5;
    static final float WEIGHT = 1.5F;

    private final SkinkEntity skink;
    private int hiss, falling, cooldown;
    private boolean released, landed = true;

    SkinkDrop(SkinkEntity skink) {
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
        return skink.getY() - target.getY() >= ABOVE
                && Math.hypot(target.getX() - skink.getX(), target.getZ() - skink.getZ()) <= NEAR;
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
        hiss();
    }

    /** Hisses: the start of a drop. Also the GameTests' way in. */
    void hiss() {
        hiss = HISS;
        falling = 0;
        released = landed = false;
        skink.getNavigation().stop();
        skink.tell();
        skink.playSound(SoundEvents.CAT_HISS, 1.2F, 0.6F);
    }

    @Override
    public void tick() {
        if (!released) {
            LivingEntity target = skink.getTarget();
            if (target != null) skink.getLookControl().setLookAt(target);
            if (--hiss > 0) return;
            released = true;
            skink.letGo(FALL_LIMIT);
            Vec3 push = target == null ? Vec3.ZERO
                    : new Vec3(target.getX() - skink.getX(), 0.0, target.getZ() - skink.getZ()).scale(0.12);
            skink.setDeltaMovement(push.x, 0.0, push.z);
            skink.hasImpulse = true;
            skink.act();
            return;
        }
        if (++falling > 2 && skink.onGround() || falling > FALL_LIMIT) land();
    }

    private void land() {
        landed = true;
        skink.letGo(0);
        skink.playSound(SoundEvents.FROG_LONG_JUMP, 1.0F, 0.6F);
        for (Player p : skink.playersNear(skink.position(), HIT, 1.5)) skink.strike(p, WEIGHT);
    }

    @Override
    public void stop() {
        landed = true;
        cooldown = COOLDOWN;
    }

    /** GameTests: whether it is still hissing, and whether the drop is over. */
    boolean hissing() {
        return !landed && !released;
    }

    boolean over() {
        return landed;
    }
}
