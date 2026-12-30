package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile_commons.economy.*;
import com.cybersicilian.exile_commons.room.RoomType;
import java.util.*;

/** Uses the actual Commons room types resource and room-only mill recipe. */
public final class WorkshopCrewCheck {
    private static void harvest() {
        var town=new Settlement(new UUID(0,8),"The Weighhouse",0);
        var jobs=Profession.defaults();
        var goods=CommodityRegistry.defaults();
        String grain=jobs.get("farmer").product();
        var farmer=new Townsperson(new UUID(0,9),null);
        farmer.profession="farmer";
        town.rooms.put(jobs.get("farmer").workRoom(),1);
        assert !WorkshopDay.run(town,goods,jobs,town.market,null).containsKey(grain);
        town.people.add(farmer);
        var work=Settlement.WORK;
        var physical=Settlement.REAL_WORK;
        try {
            Settlement.WORK=(s,p)->0;
            var made=WorkshopDay.run(town,goods,jobs,town.market,null);
            assert made.containsKey(grain) && made.get(grain)==0 && !town.workedToday(farmer.id);
            Settlement.REAL_WORK=(s,job)->true;
            assert !WorkshopDay.run(town,goods,jobs,town.market,null).containsKey(grain);
            Settlement.REAL_WORK=physical;
            Settlement.WORK=work;
            assert WorkshopDay.run(town,goods,jobs,town.market,null).get(grain)>0;
        } finally {
            Settlement.WORK=work;
            Settlement.REAL_WORK=physical;
        }
        System.out.println("PASS actual farmer, unstaffed trade and physical job distinguish missing from observed zero");
    }
    public static void main(String[] args) {
        harvest();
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
