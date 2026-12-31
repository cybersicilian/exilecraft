package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeEffect;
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

    /** Only the strongest vessel applies. Channel time locks at start, while
     * blessing duration still uses the live fitting on successful completion. */
    public static double ritualCapacity(FormedMachine m) {
        if (m == null || !(m.level() instanceof ServerLevel level)) return 0;
        double extra = 0;
        for (var at : m.signalCells()) for (var side : ServiceLink.SIDES) {
            var core = at.relative(side, 2);
            var link = ServiceLink.from(level, core, side);
            if (link == null || !link.host().equals(m.definition())) continue;
            var module = link.module(level);
            if (module != null) extra = Math.max(extra, module.at(link.effectiveTier(level, module)).effect().capacity());
        }
        return extra;
    }

    public static int ritualDuration(FormedMachine m, int ticks) {
        if (ticks <= 0) return ticks;
        return (int) Math.min(Integer.MAX_VALUE, Math.round(ticks * (1 + Math.min(.5, ritualCapacity(m)))));
    }

    public static int channelReduction(double capacity) {
        return (int) Math.round(Math.clamp((capacity - .5) * 80, 0, 20));
    }

    /** Response after three chambers: halve the sampling period twice.
     * No extra bottles, redstone strength, transfers or machine slots. */
    public static int responseTicks(int units) {
        return units <= 3 ? 20 : units == 4 ? 10 : 5;
    }

    /** Extra checks use the existing fitted-part cache as a cheap negative filter.
     * Revalidate a live admitted arm before doing any work. */
    public static boolean refillDue(FormedMachine m) {
        int phase = Math.floorMod(m.level().getGameTime() + m.controllerPos().asLong(), 20);
        if (phase == 0) return true;
        if (phase % 5 != 0 || !(m instanceof FormedMasterBlockEntity master)
                || master.body().upgrades() == null) return false;
        for (var found : master.body().upgrades().found()) {
            if (rapid(found.upgrade().effect(), phase))
                return MachinePanels.upgrades(master).found().stream()
                        .anyMatch(active -> rapid(active.upgrade().effect(), phase));
        }
        return false;
    }

    /** Recheck only fast eyes. A shared core still combines all live signals and
     * its normal transfer, trace and capability schedule is never rescheduled. */
    public static void sampleSky(FormedMachine m) {
        if (!(m instanceof FormedMasterBlockEntity master) || !(m.level() instanceof ServerLevel level)) return;
        int phase = Math.floorMod(level.getGameTime() + m.controllerPos().asLong(), 20);
        if (phase % 5 != 0 || master.body().upgrades() == null) return;
        for (var found : master.body().upgrades().found()) {
            if (!rapid(found.upgrade().effect(), phase)) continue;
            var p = found.pos();
            var eye = new BlockPos(p.x(), p.y(), p.z());
            if (!level.isLoaded(eye)) continue;
            var into = ServiceEye.target(level.getBlockState(eye));
            if (into == null) continue;
            var link = ServiceLink.from(level, eye.relative(into.getOpposite()), into.getOpposite());
            if (link == null || !Observatory.ID.equals(link.host())
                    || FormedParts.master(level, link.target()).orElse(null) != master) continue;
            if (ServiceCore.signalMatches(level, link.core(), Observatory.refusal(master).isEmpty())) continue;
            for (var active : MachinePanels.upgrades(master).found())
                if (active.pos().equals(p) && rapid(active.upgrade().effect(), phase)) {
                    ServiceCore.refreshSky(level, link.core());
                    break;
                }
        }
    }

    static boolean rapid(UpgradeEffect effect, int phase) {
        return effect.chambers() >= 4 && phase % responseTicks(effect.speed() > 0 ? 5 : 4) == 0;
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
