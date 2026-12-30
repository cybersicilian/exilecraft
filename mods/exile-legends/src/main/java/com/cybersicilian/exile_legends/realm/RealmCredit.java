package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile_commons.finance.Perils.Cause;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.*;
import net.minecraft.server.MinecraftServer;

/** File on the lands under the disputed title, including vassals. A bank has no
 * standing to see secret plots, other parties, march orders or remote losses. */
final class RealmCredit {
    private RealmCredit() {}
    /** A kingdom's seat is a land, not a guess from the town name or size. */
    static boolean crownSeat(Index index, LandId land) {
        return index.barony(land).map(index::top)
                .filter(h -> h.rank()==Rank.KINGDOM && h.holder().isPresent())
                .map(h -> index.seat(h).equals(land)).orElse(false);
    }
    private record Notice(com.cybersicilian.exile.rules.realm.model.Ids.HoldingId title,Cause cause) {}
    static void file(MinecraftServer server,SimService.Season season) {
        var index=RealmTrade.index(server);
        if(index.isEmpty()) return;
        Map<LandId,EnumSet<Cause>> affected=new HashMap<>();
        for(RealmEvent event:season.events()) {
            var notice=switch(event) {
                case RealmEvent.WarDeclared e -> new Notice(e.war().goal(),Cause.WAR);
                case RealmEvent.Contested e -> new Notice(e.holding(),Cause.CONTEST);
                case RealmEvent.Revolted e -> new Notice(e.rebel(),Cause.REVOLT);
                case RealmEvent.TitleSplit e -> new Notice(e.holding(),Cause.PARTITION);
                default -> null;
            };
            if(notice==null) continue;
            var title=index.get().holding(notice.title);
            if(title==null) continue;
            for(var land:index.get().lands(title))
                affected.computeIfAbsent(land,k->EnumSet.noneOf(Cause.class))
                        .add(notice.cause);
        }
        if(affected.isEmpty()) return;
        var data=SettlementData.get(server);
        long day=server.overworld().getDayTime()/24000L;
        for(var town:data.towns()) {
            var land=RealmTrade.land(server,town.settlement.id);
            if(land.isEmpty() || !affected.containsKey(land.get())) continue;
            for(Cause cause:affected.get(land.get())) {
                String stamp="credit."+cause.name();
                if(town.lastDay.getOrDefault(stamp,-1L)>=season.turn()) continue;
                data.incident(town,cause,day,0);
                town.lastDay.put(stamp,(long)season.turn());
                data.setDirty();
            }
        }
    }
}
