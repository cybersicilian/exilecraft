package com.cybersicilian.exile_core.compat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Extra local pattern storage on an assembler, separate from network jobs. */
public interface PatternSlot {
    boolean exile$pattern(ServerPlayer player, ItemStack hand);
}
