package com.cybersicilian.exile_frontier.galerider;

import java.util.EnumSet;
import org.jetbrains.annotations.Nullable;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Gale-rider's verb (#2702): <b>dive</b>, answered by taking cover. It circles {@link #ALOFT} blocks over its
 * target at {@link #ORBIT}. When the target stands in the open it <b>marks</b> them: it stalls in the air for
 * {@link #TELL} ticks, wings thrown up over its back, with a shriek and a burst of cloud off its wings (the tell). At
 * the end of the tell it fixes the spot the target stands on and <b>stoops</b> at it in a straight line at
 * {@link #STOOP} blocks a tick, so a step aside in the stoop's half-second makes it miss. A hit strikes and throws the
 * target back; a miss into the ground leaves it <b>floundering</b> there for {@link #FLOUNDER} ticks, the archers'
 * window. Then it climbs back up and circles again after {@link #REST}.
 * <p>
 * The answers: a target that can't see the sky (a roof, a canopy) is not marked, and a stoop whose line a block cuts
 * is called off at the tell's end (it pulls up); a target that stays under cover {@link #GIVE_UP} ticks is let go.
 * With its wings broken it circles only {@link #LOW} over its target and stoops at half speed.
 */
final class GaleDive extends Goal {
    private static final BossParticles.Set FX = BossParticles.of("gale_rider");
    static final int TELL = 20, STOOP_MAX = 30, FLOUNDER = 40, CLIMB = 30, REST = 40, GIVE_UP = 200;
    static final double ALOFT = 12.0, LOW = 4.0, ORBIT = 9.0, STOOP = 1.1, REACH = 1.2, THROW = 0.9;
    private static final double TURN = Math.toRadians(4.0);

    enum Phase { CIRCLE, MARK, STOOP, FLOUNDER, CLIMB }

    private final GaleRiderEntity rider;
    private Phase phase = Phase.CIRCLE;
    private int ticks = REST, covered;
    private double angle;
    private @Nullable Vec3 mark;
    private boolean struck;

    GaleDive(GaleRiderEntity rider) {
        this.rider = rider;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = rider.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return phase != Phase.CIRCLE || canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        LivingEntity target = rider.getTarget();
        if (target != null) angle = Math.atan2(rider.getZ() - target.getZ(), rider.getX() - target.getX());
        enter(Phase.CIRCLE, REST);
    }

    @Override
    public void stop() {
        rider.setNoGravity(true);
        enter(Phase.CIRCLE, REST);
    }

    @Override
    public void tick() {
        LivingEntity target = rider.getTarget();
        switch (phase) {
            case CIRCLE -> {
                if (target == null) return;
                circle(target);
                covered = GaleRiderEntity.exposed(target) ? 0 : covered + 1;
                if (covered >= GIVE_UP) {
                    rider.setTarget(null); // it gave up on someone who stayed under cover
                    covered = 0;
                } else if (--ticks <= 0 && covered == 0) {
                    markTell(target);
                }
            }
            case MARK -> {
                if (target != null) rider.face(target.getEyePosition());
                rider.setDeltaMovement(rider.getDeltaMovement().scale(0.5)); // it stalls
                tellFx();
                if (--ticks <= 0) stoopOrPull(target);
            }
            case STOOP -> stoopTick(target);
            case FLOUNDER -> {
                if (--ticks <= 0) {
                    rider.setNoGravity(true);
                    enter(Phase.CLIMB, CLIMB);
                }
            }
            case CLIMB -> {
                if (target != null) rise(target);
                if (--ticks <= 0) enter(Phase.CIRCLE, REST);
            }
        }
    }

    /** The tell: it stalls, throws its wings up and shrieks, {@link #TELL} ticks before it stoops. */
    void markTell(LivingEntity target) {
        enter(Phase.MARK, TELL);
        mark = null;
        struck = false;
        rider.face(target.getEyePosition());
        rider.getNavigation().stop();
        rider.tell();
        rider.playSound(SoundEvents.PHANTOM_AMBIENT, 2.5F, 0.6F);
    }

    /** At the tell's end: fixes the mark and stoops, or pulls up when the target took cover or a block cuts the line. */
    private void stoopOrPull(@Nullable LivingEntity target) {
        if (target == null || !target.isAlive() || !GaleRiderEntity.exposed(target) || blocked(target.getEyePosition())) {
            rider.playSound(SoundEvents.PHANTOM_FLAP, 1.5F, 0.8F);
            enter(Phase.CLIMB, CLIMB / 2);
            return;
        }
        mark = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        enter(Phase.STOOP, STOOP_MAX);
        rider.act();
        rider.playSound(SoundEvents.PHANTOM_SWOOP, 2.0F, 1.0F);
    }

    private void stoopTick(@Nullable LivingEntity target) {
        if (mark == null) {
            flounder();
            return;
        }
        Vec3 to = mark.subtract(rider.position());
        double speed = STOOP * (rider.grounded() ? 0.5 : 1.0);
        if (to.lengthSqr() > 1.0E-3) {
            rider.setDeltaMovement(to.normalize().scale(Math.min(speed, to.length())));
            rider.face(mark);
        }
        if (target != null && !struck && rider.getBoundingBox().inflate(REACH).intersects(target.getBoundingBox())) {
            struck = rider.strike(target, 1.0F);
            if (struck) {
                Vec3 away = target.position().subtract(rider.position()).multiply(1.0, 0.0, 1.0);
                if (away.lengthSqr() > 1.0E-4) away = away.normalize().scale(THROW * (rider.grounded() ? 0.5 : 1.0));
                target.push(away.x, 0.35, away.z);
                target.hurtMarked = true;
                enter(Phase.CLIMB, CLIMB);
                return;
            }
        }
        boolean landed = rider.position().distanceToSqr(mark) < 1.0;
        if (rider.verticalCollision || rider.horizontalCollision || landed || --ticks <= 0) flounder();
    }

    /** A miss: it hits the ground and flounders there, open to every blow. */
    private void flounder() {
        enter(Phase.FLOUNDER, FLOUNDER);
        rider.setNoGravity(false);
        rider.setDeltaMovement(Vec3.ZERO);
        rider.playSound(SoundEvents.PARROT_HURT, 1.5F, 0.6F);
        if (rider.level() instanceof ServerLevel level) {
            level.sendParticles(FX.get("puff"), rider.getX(), rider.getY() + 0.3, rider.getZ(), 10, 0.5, 0.2, 0.5, 0.05);
            level.sendParticles(FX.get("feather"), rider.getX(), rider.getY() + 0.8, rider.getZ(), 6, 0.6, 0.3, 0.6, 0.02);
        }
    }

    /** Whether a block stands between it and {@code at}: a roof over the target turns the stoop. */
    private boolean blocked(Vec3 at) {
        Vec3 from = rider.position().add(0.0, rider.getBbHeight() * 0.5, 0.0);
        return rider.level().clip(new ClipContext(from, at, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, rider)).getType() != HitResult.Type.MISS;
    }

    private void circle(LivingEntity target) {
        angle += TURN;
        double x = target.getX() + Math.cos(angle) * ORBIT, z = target.getZ() + Math.sin(angle) * ORBIT;
        rider.getMoveControl().setWantedPosition(x, target.getY() + height(), z, 1.0);
    }

    private void rise(LivingEntity target) {
        rider.getMoveControl().setWantedPosition(rider.getX(), target.getY() + height(), rider.getZ(), 1.0);
    }

    private double height() {
        return rider.grounded() ? LOW : ALOFT;
    }

    private void tellFx() {
        if (!(rider.level() instanceof ServerLevel level)) return;
        float yaw = rider.getYRot() * ((float) Math.PI / 180.0F);
        double sx = Math.cos(yaw) * 1.2, sz = Math.sin(yaw) * 1.2;
        for (int side = -1; side <= 1; side += 2) {
            double x = rider.getX() + side * sx, y = rider.getY() + 0.8, z = rider.getZ() + side * sz;
            level.sendParticles(FX.get("puff"), x, y, z, 2, 0.15, 0.1, 0.15, 0.02);
            level.sendParticles(FX.get("streak"), x, y, z, 2, 0.4, 0.15, 0.4, 0.03);
        }
    }

    private void enter(Phase next, int length) {
        phase = next;
        ticks = length;
    }

    /** GameTests: where it is in its dive, and the spot it marked. */
    Phase phase() {
        return phase;
    }

    @Nullable Vec3 mark() {
        return mark;
    }
}
