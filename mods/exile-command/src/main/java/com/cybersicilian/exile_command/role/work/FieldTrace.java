package com.cybersicilian.exile_command.role.work;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;

/** Optional local receipts for the hand, the tool and the exact cell. Never query storage or load a chunk here. */
final class FieldTrace {
    static final boolean ENABLED = Boolean.getBoolean("exile.command.fieldTrace");

    private FieldTrace() {}

    static void walk(PathfinderMob worker, BlockPos to, boolean loaded, boolean blocked) {
        if (!ENABLED) return;
        var p = worker.blockPosition();
        LogUtils.getLogger().info("SupplyWalk tick={} npc={} age={} at={},{},{} to={},{},{} loaded={} blocked={}",
                worker.level().getGameTime(), worker.getUUID(), worker.tickCount, p.getX(), p.getY(), p.getZ(),
                to.getX(), to.getY(), to.getZ(), loaded, blocked);
    }

    static void record(PathfinderMob worker, String event, BlockPos at, ItemStack item, int units) {
        if (!ENABLED) return;
        LogUtils.getLogger().info("FieldWork tick={} npc={} event={} at={},{},{} item={} units={} wear={}/{}",
                worker.level().getGameTime(), worker.getUUID(), event, at.getX(), at.getY(), at.getZ(),
                BuiltInRegistries.ITEM.getKey(item.getItem()), units, item.getDamageValue(), item.getMaxDamage());
    }
}
