package com.matthewperiut.clay.upgrade;

import net.minecraft.nbt.CompoundTag;

/** One soldier's data for one upgrade (its durability, for instance). */
public record UpgradeInstance(CompoundTag tag) {
}
