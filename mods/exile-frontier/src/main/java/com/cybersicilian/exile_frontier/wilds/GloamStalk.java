package com.cybersicilian.exile_frontier.wilds;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Gloamhound's verb (docs/plans/mob-rosters.md): <b>stalk</b>.
 * <ul>
 *   <li><b>Shadowing.</b> It holds {@link #KEEP} blocks off its quarry and moves only as they move: it walks when
 *   they walk and stands when they stand, always facing them.</li>
 *   <li><b>What sets it off.</b> Running (sprinting), or showing it your back for {@link #BACK} ticks (your look
 *   turned more than a quarter-turn away from it). It lowers its head and growls for {@link #GROWL} ticks (the
 *   tell), and a quarry who has turned to face it and is not running by the end of the growl is let be.</li>
 *   <li><b>The charge.</b> It comes at {@link #RUSH} times its pace and bites as often as it can for
 *   {@link #CHARGE} ticks, then falls back to shadowing.</li>
 *   <li><b>Firelight.</b> It will not set foot where fires and torches give {@link #LIT} or more light, and breaks
 *   off a charge at the edge of it. A quarry who stays in the light for {@link #GIVE_UP} ticks is given up on.</li>
 * </ul>
 * A blow from a player ({@link #provoked}) makes it charge with no growl. So the answer for a new exile is to back
 * away, facing it, to a fire; the answer later is to stand, face it and strike the head.
 */
final class GloamStalk extends Goal {
    static final int BACK = 40, GROWL = 25, CHARGE = 160, GIVE_UP = 600, LIT = 8;
    static final double KEEP = 11.0, RUSH = 1.7, BITE = 2.2, MOVING = 0.02;

    private enum Stage { SHADOWING, GROWLING, CHARGING }

    private final GloamhoundEntity hound;
    private @Nullable LivingEntity quarry;
    private Stage stage = Stage.SHADOWING;
    private int ticks, backTurned, inLight, biteWait;
    private Vec3 lastSeen = Vec3.ZERO;
    private boolean provoked;

    GloamStalk(GloamhoundEntity hound) {
        this.hound = hound;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Whether fires or torches light {@code at} too well for it. */
    boolean lit(BlockPos at) {
        return hound.level().getBrightness(LightLayer.BLOCK, at) >= LIT;
    }

    /** Whether {@code who} has their back to the hound: their look points more than a quarter-turn away from it. */
    boolean backTo(LivingEntity who) {
        Vec3 toHound = hound.position().subtract(who.position()).multiply(1.0, 0.0, 1.0);
        Vec3 look = who.getLookAngle().multiply(1.0, 0.0, 1.0);
        if (toHound.lengthSqr() < 1.0E-4 || look.lengthSqr() < 1.0E-4) return false;
        return toHound.normalize().dot(look.normalize()) < 0.0;
    }

    @Override
    public boolean canUse() {
        quarry = hound.getTarget();
        return quarry != null && quarry.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return hound.isAlive() && quarry != null && quarry.isAlive() && hound.distanceTo(quarry) <= 48.0F;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        stage = Stage.SHADOWING;
        ticks = backTurned = inLight = biteWait = 0;
        if (quarry != null) lastSeen = quarry.position();
    }

    /** Struck by a player: it charges with no growl. */
    void provoked() {
        provoked = true;
    }

    @Override
    public void tick() {
        if (quarry == null) return;
        ticks++;
        hound.getLookControl().setLookAt(quarry, 30.0F, 30.0F);
        boolean quarryLit = lit(quarry.blockPosition());
        inLight = quarryLit ? inLight + 1 : 0;
        if (inLight >= GIVE_UP && stage != Stage.CHARGING) { // it will not wait out a fire
            hound.setTarget(null);
            quarry = null;
            return;
        }
        if (provoked) {
            provoked = false;
            if (stage != Stage.CHARGING) charge();
        }
        switch (stage) {
            case SHADOWING -> shadow(quarryLit);
            case GROWLING -> {
                hound.getNavigation().stop();
                if (ticks >= GROWL) {
                    if (quarry.isSprinting() || backTo(quarry)) {
                        charge();
                    } else { // turned and stood: it is let be, this time
                        stage = Stage.SHADOWING;
                        ticks = backTurned = 0;
                    }
                }
            }
            case CHARGING -> {
                if (lit(hound.blockPosition()) || ticks >= CHARGE) { // the edge of the firelight, or it is spent
                    stage = Stage.SHADOWING;
                    ticks = backTurned = 0;
                    hound.getNavigation().stop();
                    return;
                }
                if (ticks % 5 == 0) hound.getNavigation().moveTo(quarry, RUSH);
                if (biteWait > 0) biteWait--;
                if (biteWait == 0 && hound.distanceTo(quarry) <= BITE && hound.hasLineOfSight(quarry)) {
                    hound.strike(quarry, 1.0F);
                    hound.playSound(SoundEvents.WOLF_GROWL, 1.0F, 0.6F);
                    biteWait = 20;
                }
            }
        }
    }

    private void shadow(boolean quarryLit) {
        Vec3 now = quarry.position();
        boolean moving = now.subtract(lastSeen).multiply(1.0, 0.0, 1.0).lengthSqr() > MOVING * MOVING;
        lastSeen = now;
        backTurned = backTo(quarry) ? backTurned + 1 : 0;
        if (!quarryLit && (quarry.isSprinting() || backTurned >= BACK)) {
            growl();
            return;
        }
        double gap = hound.distanceTo(quarry);
        if (!moving && gap <= KEEP + 3.0 && gap >= KEEP - 3.0) { // they stand, so it stands
            hound.getNavigation().stop();
            return;
        }
        if (ticks % 10 != 0) return;
        Vec3 off = hound.position().subtract(now).multiply(1.0, 0.0, 1.0);
        if (off.lengthSqr() < 1.0E-4) off = new Vec3(1.0, 0.0, 0.0);
        Vec3 spot = now.add(off.normalize().scale(KEEP));
        if (lit(BlockPos.containing(spot))) { // never into the light: it waits where it is
            hound.getNavigation().stop();
            return;
        }
        hound.getNavigation().moveTo(spot.x, spot.y, spot.z, moving ? 1.0 : 0.7);
    }

    /** Lowers its head and growls: the tell. Also the GameTests' way in. */
    void growl() {
        stage = Stage.GROWLING;
        ticks = 0;
        hound.tell();
        hound.playSound(SoundEvents.WOLF_GROWL, 1.4F, 0.5F);
    }

    private void charge() {
        stage = Stage.CHARGING;
        ticks = 0;
        biteWait = 0;
        hound.act();
    }

    @Override
    public void stop() {
        quarry = null;
        stage = Stage.SHADOWING;
        hound.getNavigation().stop();
    }

    /** GameTests: what it is doing. */
    boolean shadowing() {
        return stage == Stage.SHADOWING;
    }

    boolean growling() {
        return stage == Stage.GROWLING;
    }

    boolean charging() {
        return stage == Stage.CHARGING;
    }
}
