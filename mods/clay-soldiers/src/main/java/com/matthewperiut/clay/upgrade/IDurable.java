package com.matthewperiut.clay.upgrade;

import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import net.minecraft.nbt.CompoundTag;

/** An upgrade that wears out: its uses left are kept in the soldier's {@link UpgradeInstance}. */
public interface IDurable extends ISoldierUpgrade {
    String NBT_KEY = "durable";

    @Override
    default boolean needsCustomData() {
        return true;
    }

    default short getDurability(SoldierDollEntity soldier) {
        UpgradeInstance instance = soldier.upgradeInstance(this);
        return instance == null ? 0 : instance.tag().getShort(NBT_KEY);
    }

    default void setDurability(SoldierDollEntity soldier, short durability) {
        UpgradeInstance instance = soldier.upgradeInstance(this);
        if (instance != null) {
            instance.tag().putShort(NBT_KEY, durability);
        }
    }

    /** Uses one up; when none are left the upgrade is queued for removal. */
    default void wear(SoldierDollEntity soldier) {
        short left = (short) (getDurability(soldier) - 1);
        setDurability(soldier, left);
        if (left <= 0) {
            soldier.queueUpgradeRemoval(this);
        }
    }

    @Override
    default void writeCustomNBTData(SoldierDollEntity soldier, CompoundTag tag) {
        tag.putShort(NBT_KEY, getDurability(soldier));
    }

    @Override
    default void readCustomNBTData(SoldierDollEntity soldier, CompoundTag tag) {
        setDurability(soldier, tag.getShort(NBT_KEY));
    }
}
