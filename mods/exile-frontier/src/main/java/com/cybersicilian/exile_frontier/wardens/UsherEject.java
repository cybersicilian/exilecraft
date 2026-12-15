package com.cybersicilian.exile_frontier.wardens;

import java.util.EnumSet;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Usher's verb (#3486): <b>eject</b>. Whoever stands within {@link #ROOM} blocks of its post is in its room. It
 * rings its bell once and waits {@link #RING} ticks (the tell), walks to its mark, takes hold at {@link #GRIP}
 * blocks, and carries them {@link #OUT} blocks from its post along the line they stood on when the bell rang: out by
 * the way they came. There it sets them down and goes back to its post. It never strikes.
 *
 * <p>The answer is the gripping arm: a blow that cracks it makes the Usher let go ({@link #letGo}), and with the
 * arm broken it carries nobody. Leaving the room before it reaches you ends the matter too.
 *
 * <p>The hold is a pull, not a mount: each tick whoever is held is drawn to a point before the Usher's chest, as the
 * Gloom Skink's tongue draws its mark.
 */
final class UsherEject extends Goal {
    static final int RING = 20, MAX_CARRY = 200, COOLDOWN = 100, FLINCH = 60;
    static final double ROOM = 10.0, GRIP = 2.2, OUT = 12.0, HOLD = 1.2, PULL = 0.6, LOSE = 5.0, SPEED = 1.15;

    private final WardenEntity usher;
    private @Nullable LivingEntity mark;
    private @Nullable Vec3 door;
    private int ring, carry, cooldown;
    private boolean gripped, over = true;

    UsherEject(WardenEntity usher) {
        this.usher = usher;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = usher.getTarget();
        return target != null && target.isAlive() && !usher.broken(WardenParts.ARM) && inRoom(target);
    }

    /** Whether {@code who} stands in the Usher's room. */
    boolean inRoom(LivingEntity who) {
        Vec3 post = Vec3.atBottomCenterOf(usher.post());
        return Math.hypot(who.getX() - post.x, who.getZ() - post.z) <= ROOM && Math.abs(who.getY() - post.y) <= 4.0;
    }

    @Override
    public boolean canContinueToUse() {
        return !over && usher.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        LivingEntity target = usher.getTarget();
        if (target != null) ring(target);
    }

    /** Rings at {@code target} and fixes the door it will carry them to. Also the GameTests' way in. */
    void ring(LivingEntity target) {
        mark = target;
        ring = RING;
        carry = 0;
        gripped = false;
        over = false;
        Vec3 post = Vec3.atBottomCenterOf(usher.post());
        Vec3 out = new Vec3(target.getX() - post.x, 0.0, target.getZ() - post.z);
        if (out.lengthSqr() < 1.0E-4) out = Vec3.directionFromRotation(0.0F, usher.getYRot());
        door = post.add(out.normalize().scale(OUT));
        usher.getNavigation().stop();
        usher.tell();
        usher.playSound(SoundEvents.BELL_BLOCK, 2.0F, 1.2F);
    }

    @Override
    public void tick() {
        if (mark == null || door == null || !mark.isAlive() || usher.broken(WardenParts.ARM) || usher.still()) {
            over = true;
            return;
        }
        if (ring > 0) {
            usher.face(mark.position());
            ring--;
            return;
        }
        if (!gripped) {
            if (!inRoom(mark)) {
                over = true; // they left of their own accord
                return;
            }
            usher.getNavigation().moveTo(mark, SPEED);
            if (usher.distanceTo(mark) > GRIP) return;
            gripped = true;
            usher.act();
            usher.playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.0F, 1.3F);
            return;
        }
        if (usher.distanceTo(mark) > LOSE) {
            over = true; // slipped the grip
            cooldown = FLINCH;
            return;
        }
        carry++;
        usher.getNavigation().moveTo(door.x, door.y, door.z, 1.0);
        hold(mark);
        if (Math.hypot(usher.getX() - door.x, usher.getZ() - door.z) <= 2.0 || carry >= MAX_CARRY) {
            over = true; // set down outside
            cooldown = COOLDOWN;
            usher.playSound(SoundEvents.BELL_BLOCK, 1.0F, 0.8F);
        }
    }

    /** Draws {@code held} to the point before its chest. */
    private void hold(LivingEntity held) {
        Vec3 at = usher.position().add(Vec3.directionFromRotation(0.0F, usher.yBodyRot).scale(HOLD)).add(0.0, 0.1, 0.0);
        Vec3 to = at.subtract(held.position());
        Vec3 pull = to.length() > PULL ? to.normalize().scale(PULL) : to;
        held.setDeltaMovement(pull);
        held.hasImpulse = true;
        held.hurtMarked = true;
        held.resetFallDistance();
    }

    /** A blow cracked or broke the gripping arm: it lets go of whoever it holds. */
    void letGo() {
        if (over || !gripped) return;
        over = true;
        cooldown = FLINCH;
        usher.playSound(SoundEvents.IRON_GOLEM_DAMAGE, 1.0F, 1.4F);
    }

    @Override
    public void stop() {
        mark = null;
        door = null;
        gripped = false;
        over = true;
        usher.getNavigation().stop();
    }

    /** GameTests: whether the bell's count is still running, whether it holds someone, where it carries them, and whether it is over. */
    boolean ringing() {
        return !over && ring > 0;
    }

    boolean holding() {
        return !over && gripped;
    }

    @Nullable Vec3 door() {
        return door;
    }

    boolean over() {
        return over;
    }
}
