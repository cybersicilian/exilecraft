package com.cybersicilian.exile_frontier.wilds;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.LightLayer;
import org.jetbrains.annotations.Nullable;

/**
 * The Duskwing's verb (docs/plans/mob-rosters.md): <b>dive</b>. It circles its target {@link #RING} blocks out and
 * {@link #HEIGHT} up, at the edge of the firelight, and comes down only on someone standing in the dark: where the
 * light of fires and torches at their feet is under {@link #LIT} (the sky's light does not count, so the moon is no
 * help). It hangs and shrieks first ({@link #HANG} ticks, the tell), folds its wings, strikes once and climbs away.
 * A target who steps into the light during the shriek is spared: it goes back to circling.
 *
 * <p>So the answer is to keep the fire and stand by it, which the Cindermoths are there to prevent. With torn wings
 * it cannot dive at all ({@link MothEntity#grounded}).
 */
final class DuskwingDive extends Goal {
    static final int HANG = 20, DIVE_LIMIT = 60, CLIMB = 40, LIT = 8;
    static final double RING = 8.0, HEIGHT = 5.0, HIT = 1.5;

    private enum Stage { CIRCLING, HANGING, DIVING, CLIMBING }

    private final MothEntity wing;
    private @Nullable LivingEntity mark;
    private Stage stage = Stage.CIRCLING;
    private int ticks;
    private double angle;

    DuskwingDive(MothEntity wing) {
        this.wing = wing;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        angle = wing.getRandom().nextDouble() * Math.PI * 2.0;
    }

    /** Whether {@code who} stands in the dark: no fire or torch lights their feet. */
    static boolean inDark(LivingEntity who) {
        return who.level().getBrightness(LightLayer.BLOCK, who.blockPosition()) < LIT;
    }

    @Override
    public boolean canUse() {
        mark = wing.getTarget();
        return mark != null && mark.isAlive() && !wing.grounded();
    }

    @Override
    public boolean canContinueToUse() {
        return wing.isAlive() && !wing.grounded() && mark != null && mark.isAlive() && wing.distanceTo(mark) <= 40.0F;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        stage = Stage.CIRCLING;
        ticks = 0;
    }

    /** Circles {@code prey} from now on. The GameTests' way in. */
    void over(LivingEntity prey) {
        mark = prey;
        stage = Stage.CIRCLING;
        ticks = 0;
    }

    @Override
    public void tick() {
        if (mark == null) return;
        ticks++;
        switch (stage) {
            case CIRCLING -> {
                angle += 0.06;
                wing.flyTo(mark.position().add(Math.cos(angle) * RING, HEIGHT, Math.sin(angle) * RING), 1.0);
                wing.getLookControl().setLookAt(mark);
                if (ticks >= 40 && inDark(mark) && wing.getY() > mark.getY() + 2.0) {
                    stage = Stage.HANGING;
                    ticks = 0;
                    wing.tell();
                    wing.playSound(SoundEvents.PHANTOM_AMBIENT, 1.0F, 1.7F);
                }
            }
            case HANGING -> {
                wing.flyTo(wing.position(), 0.1);
                wing.getLookControl().setLookAt(mark);
                if (!inDark(mark)) { // stepped into the light in time
                    stage = Stage.CIRCLING;
                    ticks = 0;
                } else if (ticks >= HANG) {
                    stage = Stage.DIVING;
                    ticks = 0;
                    wing.act();
                    wing.playSound(SoundEvents.PHANTOM_SWOOP, 1.0F, 1.4F);
                }
            }
            case DIVING -> {
                wing.flyTo(mark.position().add(0.0, mark.getBbHeight() * 0.5, 0.0), 2.2);
                if (wing.distanceTo(mark) <= HIT) {
                    wing.strike(mark, 1.0F);
                    climb();
                } else if (ticks >= DIVE_LIMIT) {
                    climb();
                }
            }
            case CLIMBING -> {
                wing.flyTo(wing.position().add(0.0, 3.0, 0.0), 1.5);
                if (ticks >= CLIMB || wing.getY() >= mark.getY() + HEIGHT) {
                    stage = Stage.CIRCLING;
                    ticks = 0;
                }
            }
        }
    }

    private void climb() {
        stage = Stage.CLIMBING;
        ticks = 0;
    }

    @Override
    public void stop() {
        mark = null;
        stage = Stage.CIRCLING;
    }

    /** GameTests: where in its dive it is. */
    boolean circling() {
        return stage == Stage.CIRCLING;
    }

    boolean hanging() {
        return stage == Stage.HANGING;
    }

    boolean diving() {
        return stage == Stage.DIVING;
    }
}
