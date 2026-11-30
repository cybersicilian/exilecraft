package com.matthewperiut.clay.entity.ai.goal;

import com.matthewperiut.clay.entity.horse.HorseDollEntity;
import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import com.matthewperiut.clay.upgrade.Upgrades;
import java.util.EnumSet;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** Walks to what {@link SoldierFindTarget} picked and, in reach, mounts it or takes it as an upgrade. */
public abstract class SoldierFollowTarget extends Goal {
    private static final double REACH_SQR = 2.0;
    protected final SoldierDollEntity soldier;
    private final double speed;

    protected SoldierFollowTarget(SoldierDollEntity soldier, double speed) {
        this.soldier = soldier;
        this.speed = speed;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        Entity target = soldier.getFollowingEntity();
        return target != null && target.isAlive() && hasValidTarget(target);
    }

    @Override
    public void tick() {
        Entity target = soldier.getFollowingEntity();
        if (target == null) {
            return;
        }
        soldier.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (soldier.getRandom().nextFloat() < 0.25F) {
            soldier.getNavigation().moveTo(target, speed);
        }
        if (soldier.distanceToSqr(target) <= REACH_SQR) {
            reached(target);
        }
    }

    @Override
    public void stop() {
        soldier.setFollowingEntity(null);
    }

    protected abstract boolean hasValidTarget(Entity target);

    protected abstract void reached(Entity target);

    public static class Mount extends SoldierFollowTarget {
        public Mount(SoldierDollEntity soldier, double speed) {
            super(soldier, speed);
        }

        @Override
        protected boolean hasValidTarget(Entity target) {
            return target instanceof HorseDollEntity && !target.isVehicle();
        }

        @Override
        protected void reached(Entity target) {
            if (target.tickCount > 20) {
                soldier.startRiding(target);
                soldier.setFollowingEntity(null);
            }
        }
    }

    public static class Upgrade extends SoldierFollowTarget {
        public Upgrade(SoldierDollEntity soldier, double speed) {
            super(soldier, speed);
        }

        @Override
        protected boolean hasValidTarget(Entity target) {
            return target instanceof ItemEntity item && !item.getItem().isEmpty();
        }

        @Override
        protected void reached(Entity target) {
            ItemEntity item = (ItemEntity) target;
            ItemStack stack = item.getItem();
            if (Upgrades.apply(soldier, stack)) {
                stack.shrink(1);
                float pitch = ((soldier.getRandom().nextFloat() - soldier.getRandom().nextFloat()) * 0.7F + 1.0F) * 2.0F;
                soldier.level().playSound(null, soldier.getX(), soldier.getY(), soldier.getZ(), SoundEvents.ITEM_PICKUP,
                        SoundSource.PLAYERS, 0.2F, pitch);
                if (stack.isEmpty()) {
                    item.discard();
                }
            }
            soldier.setFollowingEntity(null);
        }
    }
}
