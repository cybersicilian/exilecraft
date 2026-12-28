package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.crafting.GrandAssemblyForm;
import com.cybersicilian.exile_core.crafting.Observatory;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Read on the machine's normal work boundary. No tick listener or second upgrade ledger. */
public final class ServiceWork {
    private ServiceWork() {}

    public static UpgradeStats stats(FormedMachine m) {
        return m instanceof FormedMasterBlockEntity master && m.level() instanceof ServerLevel && master.knownLayout().isPresent()
                ? MachinePanels.upgrades(m).stats() : UpgradeStats.NONE;
    }

    public static double rate(FormedMachine m) { return Math.min(2, 1 / stats(m).workTime()); }
    public static double costFactor(FormedMachine m) { return Math.max(.5, stats(m).fuel()); }
    public static long cost(FormedMachine m, long base) { return Math.max(1L, Math.round(base * costFactor(m))); }

    /** Keep the Cairn's zero machine slots. A single strongest external vessel holds a timed blessing longer.
     * Look only at arms facing one of this circle's own cells, once on successful channel completion. */
    public static int ritualDuration(FormedMachine m, int ticks) {
        if (!(m.level() instanceof ServerLevel level) || ticks <= 0) return ticks;
        double extra = 0;
        for (var at : m.signalCells()) for (var side : ServiceLink.SIDES) {
            var core = at.relative(side, 2);
            var link = ServiceLink.from(level, core, side);
            if (link == null || !link.host().equals(m.definition())) continue;
            var module = link.module(level);
            if (module != null) extra = Math.max(extra, module.at(link.effectiveTier(level, module)).effect().capacity());
        }
        return (int) Math.min(Integer.MAX_VALUE, Math.round(ticks * (1 + Math.min(.5, extra))));
    }

    /** Reach along four lines beyond the station's normal cube, retaining its own source order and deduplication. */
    public static void shelves(ServerLevel level, BlockPos table, int reach, Set<BlockPos> places) {
        for (var side : ServiceLink.SIDES) {
            var cell = table.relative(side);
            if (!level.isLoaded(cell) || !(level.getBlockEntity(cell) instanceof FormedMasterBlockEntity m)
                    || !GrandAssemblyForm.ID.equals(m.definition()) || m.knownLayout().isEmpty()
                    || !KeptUse.pos(m, GrandAssemblyForm.TABLE).filter(table::equals).isPresent()) continue;
            int extra = Math.clamp(stats(m).scaled(8) - 8, 0, 8);
            for (var d : ServiceLink.SIDES) for (int i = 1; i <= extra; i++) {
                var at = table.relative(d, reach + i);
                if (!level.isLoaded(at)) break;
                if (level.getBlockEntity(at) != null) places.add(at);
            }
            return;
        }
    }

    /** A counted chamber on an observatory drives adjacent redstone only under an open local night sky. */
    static int nightSignal(ServerLevel level, ServiceLink link) {
        if (!Observatory.ID.equals(link.host())) return 0;
        var master = FormedParts.master(level, link.target()).orElse(null);
        if (master == null || Observatory.refusal(master).isPresent()) return 0;
        var eye = link.target().relative(link.side());
        for (var found : MachinePanels.upgrades(master).found()) {
            var p = found.pos();
            if (eye.getX() == p.x() && eye.getY() == p.y() && eye.getZ() == p.z())
                return Math.min(15, 5 * found.upgrade().effect().chambers());
        }
        return 0;
    }
}
