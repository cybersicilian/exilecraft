package com.matthewperiut.clay.entity.ai.goal;

import com.matthewperiut.clay.entity.horse.HorseDollEntity;
import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import com.matthewperiut.clay.upgrade.Upgrades;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;

/** Once a second, picks something nearby (8 blocks across, 4 up and down) for the soldier to walk to. */
public abstract class SoldierFindTarget<T extends Entity> extends Goal {
    protected final SoldierDollEntity soldier;
    private final Class<T> type;
    private int tickDelay = 20;

    protected SoldierFindTarget(SoldierDollEntity soldier, Class<T> type) {
        this.soldier = soldier;
        this.type = type;
    }

    @Override
    public boolean canUse() {
        return soldier.getFollowingEntity() == null;
    }

    @Override
    public void tick() {
        if (tickDelay-- > 0) {
            return;
        }
        tickDelay = 20;
        AABB box = new AABB(soldier.position().subtract(8, 4, 8), soldier.position().add(8, 4, 8));
        List<T> found = soldier.level().getEntitiesOfClass(type, box, this::isTargetable);
        if (!found.isEmpty()) {
            soldier.setFollowingEntity(found.get(soldier.getRandom().nextInt(found.size())));
        }
    }

    protected abstract boolean isTargetable(T candidate);

    /** A free doll horse in sight. */
    public static class Mount extends SoldierFindTarget<HorseDollEntity> {
        public Mount(SoldierDollEntity soldier) {
            super(soldier, HorseDollEntity.class);
        }

        @Override
        protected boolean isTargetable(HorseDollEntity horse) {
            return horse.isAlive() && !horse.isVehicle() && horse.hasLineOfSight(soldier);
        }

        @Override
        public boolean canUse() {
            return !soldier.isPassenger() && super.canUse();
        }
    }

    /** An item on the ground the soldier can take as an upgrade. */
    public static class Upgrade extends SoldierFindTarget<ItemEntity> {
        public Upgrade(SoldierDollEntity soldier) {
            super(soldier, ItemEntity.class);
        }

        @Override
        protected boolean isTargetable(ItemEntity item) {
            return Upgrades.canApply(soldier, item.getItem());
        }

        @Override
        public boolean canUse() {
            return !soldier.maxedOutUpgrades() && super.canUse();
        }
    }
}
