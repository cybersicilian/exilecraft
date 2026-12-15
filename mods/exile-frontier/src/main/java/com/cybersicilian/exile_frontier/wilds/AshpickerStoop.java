package com.cybersicilian.exile_frontier.wilds;

import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Ashpicker's verb (#2487): <b>scavenge</b>. The flock circles {@link #HEIGHT} blocks over the weakest player in
 * {@link #SIGHT} blocks, and the circle tightens from {@link #WIDE} blocks across to {@link #TIGHT} as that player's
 * health falls: a warning anyone can read. It never comes down on someone at half health or better. On someone under
 * half ({@link #WEAK}) it hangs a moment, wing over ({@link #HANG} ticks, the tell), and stoops, strikes once and
 * climbs away to circle again.
 *
 * <p>Stay mended and they stay up; mend the one they are circling and they go back up.
 */
final class AshpickerStoop extends Goal {
    static final int HANG = 15, STOOP_LIMIT = 60, CLIMB = 40;
    static final double SIGHT = 24.0, HEIGHT = 7.0, WIDE = 6.0, TIGHT = 2.5, HIT = 1.6;
    static final float WEAK = 0.5F;

    private enum Stage { CIRCLING, HANGING, STOOPING, CLIMBING }

    private final KiteEntity picker;
    private @Nullable Player mark;
    private Stage stage = Stage.CIRCLING;
    private int ticks;
    private double angle;

    AshpickerStoop(KiteEntity picker) {
        this.picker = picker;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        angle = picker.getRandom().nextDouble() * Math.PI * 2.0;
    }

    /** The weakest player in sight (by share of health left), or null. */
    @Nullable Player weakest() {
        Vec3 at = picker.position();
        return picker.level().getEntitiesOfClass(Player.class, new AABB(at, at).inflate(SIGHT),
                        p -> p.isAlive() && !p.isSpectator() && !p.isCreative()).stream()
                .min(Comparator.comparingDouble(AshpickerStoop::share)).orElse(null);
    }

    static double share(Player p) {
        return p.getHealth() / p.getMaxHealth();
    }

    /** Whether {@code p} is weak enough to come down on. */
    static boolean weak(Player p) {
        return share(p) < WEAK;
    }

    /** How wide the circle is over a player with {@code share} of their health left. */
    static double circle(double share) {
        return TIGHT + (WIDE - TIGHT) * Math.max(0.0, Math.min(1.0, share));
    }

    @Override
    public boolean canUse() {
        mark = weakest();
        return mark != null;
    }

    @Override
    public boolean canContinueToUse() {
        return picker.isAlive() && mark != null && mark.isAlive() && picker.distanceTo(mark) <= SIGHT * 1.5;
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
    void over(Player prey) {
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
                if (ticks % 20 == 0) { // the flock follows whoever is weakest now
                    Player weakest = weakest();
                    if (weakest != null) mark = weakest;
                }
                double r = circle(share(mark));
                angle += 0.5 / r; // the same pace round a smaller ring: it visibly tightens
                picker.flyTo(mark.position().add(Math.cos(angle) * r, HEIGHT, Math.sin(angle) * r), 1.0);
                picker.getLookControl().setLookAt(mark);
                if (weak(mark) && picker.getY() > mark.getY() + 2.0) hang();
            }
            case HANGING -> {
                picker.flyTo(picker.position(), 0.1);
                picker.getLookControl().setLookAt(mark);
                if (!weak(mark)) { // mended in time: it goes back up
                    stage = Stage.CIRCLING;
                } else if (ticks >= HANG) {
                    stage = Stage.STOOPING;
                    ticks = 0;
                    picker.act();
                    picker.playSound(SoundEvents.PHANTOM_SWOOP, 1.0F, 1.5F);
                }
            }
            case STOOPING -> {
                picker.flyTo(mark.position().add(0.0, mark.getBbHeight() * 0.5, 0.0), 2.2);
                if (picker.distanceTo(mark) <= HIT) {
                    picker.strike(mark, 1.0F);
                    climb();
                } else if (ticks >= STOOP_LIMIT) {
                    climb();
                }
            }
            case CLIMBING -> {
                picker.flyTo(picker.position().add(0.0, 3.0, 0.0), 1.5);
                if (ticks >= CLIMB || picker.getY() >= mark.getY() + HEIGHT) {
                    stage = Stage.CIRCLING;
                    ticks = 0;
                }
            }
        }
    }

    private void hang() {
        stage = Stage.HANGING;
        ticks = 0;
        picker.tell();
        picker.playSound(SoundEvents.PHANTOM_AMBIENT, 1.0F, 1.8F);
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

    /** GameTests: whether it is circling, hanging before a stoop, or stooping. */
    boolean circling() {
        return stage == Stage.CIRCLING;
    }

    boolean hanging() {
        return stage == Stage.HANGING;
    }

    boolean stooping() {
        return stage == Stage.STOOPING;
    }

    boolean climbing() {
        return stage == Stage.CLIMBING;
    }
}
