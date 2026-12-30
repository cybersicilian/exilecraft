package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.finance.Harvests;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** The production run and the district job are the sources of gross output.
 * A difference between two inventory snapshots includes sales, theft and meals. */
public final class HarvestReceipts {
    private HarvestReceipts() {}

    /** The optional column is a snapshot. Bind all rows to the captured roster
     * and the same completed day. A malformed appendix cannot block a valid
     * economy checkpoint, invent an observation or advance its date. */
    static Map<UUID,Map<String,Double>> production(Object rows,long time,Set<UUID> captured) {
        if(time<24_000 || !(rows instanceof List<?> list) || list.size()>captured.size()) return Map.of();
        Map<UUID,Map<String,Double>> result=new HashMap<>();
        Set<UUID> seen=new HashSet<>();
        for(Object raw:list) {
            if(!(raw instanceof Map<?,?> row) || !(row.get("town") instanceof String name) ||
                    !(row.get("day") instanceof Number date) || date.doubleValue()!=time/24_000-1 ||
                    !(row.get("made") instanceof Map<?,?> quantities)) return Map.of();
            UUID id;
            try { id=UUID.fromString(name); } catch(IllegalArgumentException ignored) { return Map.of(); }
            if(!id.toString().equals(name) || !captured.contains(id) || !seen.add(id)) return Map.of();
            Map<String,Double> crops=new TreeMap<>();
            for(String crop:Harvests.CROPS) if(quantities.containsKey(crop)) {
                if(!(quantities.get(crop) instanceof Number n) ||
                        !(n.doubleValue()>=0 && n.doubleValue()<=1_000_000_000)) return Map.of();
                crops.put(crop,n.doubleValue());
            }
            if(!crops.isEmpty()) result.put(id,Map.copyOf(crops));
        }
        return Map.copyOf(result);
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
