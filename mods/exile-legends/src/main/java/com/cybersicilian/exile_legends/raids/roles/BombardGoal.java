package com.cybersicilian.exile_legends.raids.roles;

import com.cybersicilian.exile.rules.defence.Assault;
import com.cybersicilian.exile.rules.defence.RaidRole;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.phys.Vec3;

/**
 * A bombard (#1913, the Starfall Muster's): it marches toward the wall it shells (its aim, else its target) until it is
 * {@link Assault#BOMBARD_FAR} blocks off, keeps {@link Assault#BOMBARD_NEAR} to {@link Assault#BOMBARD_FAR} off, beyond
 * an arrow turret's reach, and lobs a shell at the wall every {@link #EVERY} ticks: a fused charge that bursts where it
 * lands, {@link Assault#SHELL_FLIGHT} ticks later. It calls the nearest idle shield bearer of its band to stand between
 * it and the town. A sortie, or a gun that outreaches the stand-off, answers it.
 */
final class BombardGoal extends Goal {
    static final int EVERY = 160;
    /** A shield bearer this near is called to stand in front of the bombard. */
    static final double GUARD_CALL = 16;
    /** The shield bearer stands this many blocks toward the town from the bombard. */
    static final double GUARD_AHEAD = 3;
    /** A shield bearer's persistent flag: it stands guard over a bombard and is called by no other. */
    static final String GUARDING = "exile_legends.guarding";
    private final Mob mob;
    @Nullable
    private Mob guard;
    private int cooldown = EVERY / 2;

    BombardGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** The spot it shells: outside the stretch of wall it was aimed at, else its target. */
    private BlockPos mark() {
        return RaiderRoles.aim(mob).or(() -> RaiderRoles.goal(mob)).orElse(mob.blockPosition());
    }

    @Override
    public boolean canUse() {
        return mob.getTarget() == null && RaiderRoles.goal(mob).isPresent()
                && flat(mob.position(), Vec3.atCenterOf(mark())) <= Assault.BOMBARD_FAR + 8;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (!(mob.level() instanceof ServerLevel level)) return;
        Vec3 at = Vec3.atCenterOf(mark());
        mob.getLookControl().setLookAt(at.x, at.y, at.z, 30F, 30F);
        double d = flat(mob.position(), at);
        switch (Assault.keep(d, Assault.BOMBARD_NEAR, Assault.BOMBARD_FAR)) {
            case -1 -> {
                if (mob.getNavigation().isDone()) {
                    Vec3 away = mob.position().subtract(at).multiply(1, 0, 1).normalize().scale(8);
                    mob.getNavigation().moveTo(mob.getX() + away.x, mob.getY(), mob.getZ() + away.z, 1.0);
                }
                return;
            }
            case 1 -> {
                if (mob.tickCount % 10 == 0) mob.getNavigation().moveTo(at.x, at.y, at.z, 1.0);
                return;
            }
            default -> mob.getNavigation().stop();
        }
        if (mob.tickCount % 20 == 0) guard(level, at);
        if (--cooldown > 0) return;
        cooldown = EVERY;
        shell(level, at);
    }

    /** Lobs one shell from over its head to land on {@code at}. */
    private void shell(ServerLevel level, Vec3 at) {
        double x = mob.getX(), y = mob.getEyeY() + 0.5, z = mob.getZ();
        PrimedTnt t = new PrimedTnt(level, x, y, z, mob);
        double[] v = Assault.lob(at.x - x, at.y - y, at.z - z, Assault.SHELL_FLIGHT);
        t.setDeltaMovement(v[0], v[1], v[2]);
        t.setFuse(Assault.SHELL_FLIGHT);
        level.addFreshEntity(t);
        level.playSound(null, mob.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2F, 1.6F);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 12, 0.3, 0.3, 0.3, 0.02);
    }

    /**
     * Calls the nearest shield bearer that isn't fighting or guarding already to stand between it and the wall: the
     * bearer's march is turned onto the spot, so its own goal walks it there and holds it.
     */
    private void guard(ServerLevel level, Vec3 at) {
        if (guard != null && guard.isAlive()) return;
        Vec3 ahead = at.subtract(mob.position()).multiply(1, 0, 1).normalize().scale(GUARD_AHEAD).add(mob.position());
        guard = level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(GUARD_CALL),
                        o -> o != mob && o.getTarget() == null && !o.getPersistentData().getBoolean(GUARDING)
                                && RaiderRoles.role(o).orElse(null) == RaidRole.SHIELD)
                .stream().min((a, b) -> Double.compare(a.distanceToSqr(mob), b.distanceToSqr(mob))).orElse(null);
        if (guard == null) return;
        guard.getPersistentData().putBoolean(GUARDING, true);
        RaiderRoles.reached(guard);
        RaiderRoles.retarget(guard, BlockPos.containing(ahead));
    }

    private static double flat(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }
}
