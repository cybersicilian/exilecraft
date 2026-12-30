package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile_commons.economy.*;
import com.cybersicilian.exile_commons.room.RoomType;
import java.util.*;

/** Uses the actual Commons room types resource and room-only mill recipe. */
public final class WorkshopCrewCheck {
    public static void main(String[] args) {
        var s=new Settlement(new UUID(0,55),"Mill",0);
        s.rooms.put(RoomType.STAMP_MILL,1);
        var worker=new Townsperson(new UUID(1,55),null);
        worker.profession="miner";
        s.people.add(worker);
        var goods=CommodityRegistry.defaults();
        var preview=new Market(0);
        preview.setStock("ore",10);
        var forecast=RoomVerbs.work(s,goods,Map.of(),preview,new WorkshopDay.Forecast());
        assert forecast.getOrDefault("gems",0.0)>0 && !s.workedToday(worker.id);
        assert RoomVerbs.work(s,goods,Map.of()).isEmpty() && !s.workedToday(worker.id);
        s.market.setStock("ore",10);
        var output=RoomVerbs.work(s,goods,Map.of());
        assert output.equals(forecast) && s.workedToday(worker.id);
        System.out.println("PASS actual stamp mill worker occupied only on production, neither forecast nor missing input consumes a shift");
    }
}
