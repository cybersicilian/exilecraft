package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.upgrade.MountedStats;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.multiblock.service.ServiceLink;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** The host consumes a bounded histogram per attached network, not every address.
 * No capability, inventory or pending transaction is stored in a histogram. */
public final class RackBanks {
    private RackBanks() {}

    static Map<FrameTool,Integer> stock(ServerLevel level,BlockPos root) {
        var view=RackGrid.view(level,root);
        var totals=new LinkedHashMap<FrameTool,Integer>();
        for (var row:view.direct) if (row.online()) totals.merge(row.tool().value(),1,Integer::sum);
        for (var c:view.circuits) c.totals().forEach((tool,count)->totals.merge(tool,count,Integer::sum));
        return totals;
    }
    public static UpgradeStats apply(ServerLevel level,BlockPos root,UpgradeStats base) {
        var tools=stock(level,root);
        if (tools.isEmpty() || RackGrid.serviceFamily(level,root)!=null) return base;
        var family=ServiceLink.host(level,root);
        if (family==null) return base;
        var bank=new MountedStats();
        for (var entry:tools.entrySet()) {
            var tool=entry.getKey();
            if (tool.spec.bay() || tool.capacitor() || !RackFit.accepts(level,root,tool)) continue;
            bank.add(tool.effect(family),entry.getValue());
        }
        return bank.addTo(base);
    }

    public static UpgradeSearch.Result apply(FormedMachine machine,UpgradeSearch.Result legacy) {
        if (!(machine.level() instanceof ServerLevel level)) return legacy;
        return apply(level,machine.controllerPos(),legacy);
    }
    public static UpgradeSearch.Result apply(ServerLevel level,BlockPos owner,UpgradeSearch.Result legacy) {
        var stats=apply(level,owner,legacy.stats());
        return stats==legacy.stats()?legacy:new UpgradeSearch.Result(legacy.found(),stats,legacy.open(),legacy.overGrade());
    }

    public static boolean electrical(FormedMachine machine) {
        if (!machine.definition().getNamespace().equals("exile_core")) return false;
        return switch (RackFit.family(machine).getPath()) {
            case "machine_shop","lumber_factory","sintering_furnace","latex_works",
                 "dissolving_plant","gas_wash_plant","catalytic_plant" -> true;
            default -> false;
        };
    }

    /** A paid capacitor increases the buffer, never the inlet's rate or existing
     * charge. When detached, any remaining excess can be spent but not refilled. */
    public static int energyLimit(FormedMachine machine,int base) {
        if (!(machine.level() instanceof ServerLevel level) || !electrical(machine)) return base;
        double factor=1;
        for (var e:stock(level,machine.controllerPos()).entrySet()) {
            var tool=e.getKey();
            if (tool.capacitor()) factor+=e.getValue()*tool.rating.capacity()*(tool.series.equals("buffer_connector")?.5:1);
        }
        return (int)Math.min(Integer.MAX_VALUE,Math.floor(base*factor));
    }
}
