package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

/** One lease per controller, scoped to a single core and fitting. Existing slot limits still apply. */
final class ServiceBoost {
    private static final String KEY = "exile_core.route_service";
    private ServiceBoost() {}

    private static BlockEntity controller(ServerLevel level, ServiceLink link) {
        var master = FormedParts.master(level, link.target());
        return master.isPresent() ? master.get() : level.getBlockEntity(link.target());
    }

    private static boolean scalable(ServiceBook.Module module) {
        var effect = module.upgrade().effect();
        return effect.speed() > 0 || effect.efficiency() > 0;
    }

    static long remaining(ServerLevel level, ServiceLink link, ServiceBook.Module module) {
        if (!scalable(module)) return 0;
        var be = controller(level, link);
        if (be == null || !be.getPersistentData().contains(KEY)) return 0;
        var lease = be.getPersistentData().getCompound(KEY);
        if (lease.getLong("core") != link.core().asLong() || !module.name().equals(lease.getString("module"))) return 0;
        return Math.max(0, lease.getLong("expires") - level.getGameTime());
    }

    static boolean apply(ServerPlayer player, ProductionRoutes.Route route, long[] cores) {
        var level = player.serverLevel();
        boolean changed = false;
        for (int i = 0; i < cores.length; i++) {
            var core = BlockPos.of(cores[i]);
            for (var side : ServiceLink.SIDES) {
                var link = ServiceLink.from(level, core, side);
                if (link == null || !route.matches(i, link.host()) || !RouteWork.available(player, link.target(), link.host())) continue;
                var module = link.module(level);
                if (module == null || !scalable(module)) continue;
                var be = controller(level, link);
                if (be == null || be.getPersistentData().getCompound(KEY).getLong("expires") > level.getGameTime()) continue;
                var lease = new CompoundTag();
                lease.putLong("expires", level.getGameTime() + 20L * route.amount());
                lease.putLong("core", core.asLong());
                lease.putString("module", module.name());
                be.getPersistentData().put(KEY, lease);
                be.setChanged();
                changed = true;
            }
        }
        return changed;
    }
}
