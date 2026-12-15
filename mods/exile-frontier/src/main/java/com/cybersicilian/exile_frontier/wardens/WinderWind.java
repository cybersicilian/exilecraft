package com.cybersicilian.exile_frontier.wardens;

import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jetbrains.annotations.Nullable;

/**
 * The Winder's verb (#3486): <b>wind</b>. It ignores whoever is in the hall and runs for the nearest sleeping warden
 * within {@link #SEEK} blocks, ticking faster as it nears. Beside the sleeper it turns its key in it for
 * {@link #WIND} ticks (the tell), and then the sleeper begins to wake ({@link WardenEntity#wake}, which is a further
 * {@link WardenEntity#WAKE_TICKS} ticks of warning).
 *
 * <p>The answer is the key in its own back: one good blow there and it runs down where it stands. Each Winder
 * stopped on the way is a warden that never rises. With nobody left to wind it goes for the ankles, feebly.
 */
final class WinderWind extends Goal {
    static final int WIND = 30, COOLDOWN = 20;
    static final double SEEK = 24.0, REACH = 1.8, SPEED = 1.25;

    private final WardenEntity winder;
    private @Nullable WardenEntity sleeper;
    private int wind, cooldown;
    private boolean over = true;

    WinderWind(WardenEntity winder) {
        this.winder = winder;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        if (winder.broken(WardenParts.KEY)) return false;
        sleeper = nearest();
        return sleeper != null;
    }

    /** The nearest warden that can be wound, or null. */
    @Nullable WardenEntity nearest() {
        return winder.level().getEntitiesOfClass(WardenEntity.class, winder.getBoundingBox().inflate(SEEK),
                        w -> w != winder && w.isAlive() && w.sleeping()).stream()
                .min(Comparator.comparingDouble((WardenEntity w) -> winder.distanceToSqr(w))).orElse(null);
    }

    @Override
    public boolean canContinueToUse() {
        return !over && winder.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        if (sleeper != null) seek(sleeper);
    }

    /** Runs for {@code target} to wind it. Also the GameTests' way in. */
    void seek(WardenEntity target) {
        sleeper = target;
        wind = 0;
        over = false;
    }

    @Override
    public void tick() {
        if (sleeper == null || !sleeper.isAlive() || !sleeper.sleeping() || winder.still()) {
            over = true; // wound by another, run down, or itself run down
            return;
        }
        double d = winder.distanceTo(sleeper);
        if (wind == 0 && d > REACH + sleeper.getBbWidth() * 0.5) {
            winder.getNavigation().moveTo(sleeper, SPEED);
            if (winder.tickCount % Mth.clamp((int) d, 3, 20) == 0) {
                winder.playSound(SoundEvents.COMPARATOR_CLICK, 1.0F, 2.0F - (float) Math.min(d, 20.0) * 0.04F);
            }
            return;
        }
        if (wind == 0) {
            winder.getNavigation().stop();
            winder.tell();
        }
        winder.face(sleeper.position());
        if (wind % 5 == 0) {
            winder.playSound(SoundEvents.LEVER_CLICK, 1.0F, 0.8F + wind * 0.03F);
            winder.puff(ParticleTypes.CRIT, sleeper.position().add(0.0, sleeper.getBbHeight() * 0.6, 0.0), 3, 0.2);
        }
        if (++wind < WIND) return;
        winder.act();
        sleeper.wake();
        over = true;
        cooldown = COOLDOWN;
    }

    @Override
    public void stop() {
        sleeper = null;
        over = true;
        winder.getNavigation().stop();
    }

    /** GameTests: whether its key is turning in a sleeper, and whether the winding is over. */
    boolean winding() {
        return !over && wind > 0;
    }

    boolean over() {
        return over;
    }
}
