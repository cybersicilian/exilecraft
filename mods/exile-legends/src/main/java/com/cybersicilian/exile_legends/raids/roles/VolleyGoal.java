package com.cybersicilian.exile_legends.raids.roles;

import com.cybersicilian.exile.rules.defence.Assault;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * An archer of any kind (a mob that doesn't shoot its own way): it keeps {@link Assault#NEAR} to {@link Assault#FAR}
 * blocks from what it fights ({@link Assault#keep}) and looses an arrow every {@link #EVERY} ticks it can see it. Guns
 * that outrange it answer it. Its arrows can't be picked up.
 */
final class VolleyGoal extends Goal {
    static final int EVERY = 40;
    private final Mob mob;
    private int cooldown;

    VolleyGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity t = mob.getTarget();
        return t != null && t.isAlive();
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
        LivingEntity t = mob.getTarget();
        if (t == null || !(mob.level() instanceof ServerLevel level)) return;
        mob.getLookControl().setLookAt(t, 30F, 30F);
        double d = mob.distanceTo(t);
        switch (Assault.keep(d)) {
            case -1 -> {
                if (mob.getNavigation().isDone()) {
                    Vec3 away = mob.position().subtract(t.position()).multiply(1, 0, 1).normalize().scale(6);
                    mob.getNavigation().moveTo(mob.getX() + away.x, mob.getY(), mob.getZ() + away.z, 1.1);
                }
            }
            case 1 -> {
                if (mob.tickCount % 10 == 0) mob.getNavigation().moveTo(t, 1.0);
            }
            default -> mob.getNavigation().stop();
        }
        if (--cooldown > 0 || d > Assault.FAR + 2 || !mob.getSensing().hasLineOfSight(t)) return;
        cooldown = EVERY;
        Arrow a = new Arrow(level, mob, new ItemStack(Items.ARROW), null);
        a.pickup = AbstractArrow.Pickup.DISALLOWED;
        double dx = t.getX() - mob.getX(), dy = t.getY(0.3333) - a.getY(), dz = t.getZ() - mob.getZ();
        a.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.2, dz, 1.6F, 14 - level.getDifficulty().getId() * 4);
        mob.playSound(SoundEvents.SKELETON_SHOOT, 1F, 1F / (mob.getRandom().nextFloat() * 0.4F + 0.8F));
        level.addFreshEntity(a);
    }
}
