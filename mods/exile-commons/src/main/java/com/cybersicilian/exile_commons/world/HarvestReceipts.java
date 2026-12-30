package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.finance.Harvests;
import com.cybersicilian.exile_commons.town.Profession;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** The production run and the district job are the sources of gross output.
 * A difference between two inventory snapshots includes sales, theft and meals. */
public final class HarvestReceipts {
    private HarvestReceipts() {}

    static Map<String,Double> local(Map<String,Double> made,Collection<Profession> jobs,
                                    Predicate<Profession> physical) {
        Map<String,Double> totals=new TreeMap<>();
        for(String crop:Harvests.CROPS) {
            double units=made.getOrDefault(crop,0.0);
            if(units>0 || jobs.stream().anyMatch(job->job.product().equals(crop) && !physical.test(job)))
                totals.put(crop,units);
        }
        return totals;
    }

    public static void gathered(ServerLevel level,BlockPos hall,Map<String,Long> items) {
        if(!EconomyLink.financeAccess().localEvidence()) return;
        var data=SettlementData.get(level.getServer());
        long day=level.getServer().overworld().getDayTime()/24000L;
        data.townAt(level,hall).filter(t->t.center.equals(hall)).ifPresent(t->{
            if(t.finance.day>day) return;
            items.forEach((item,count)->EconomySteps.good(item).ifPresent(crop->{
                if(t.finance.harvests.gathered(day,crop,count)) data.setDirty();
            }));
        });
    }
}
