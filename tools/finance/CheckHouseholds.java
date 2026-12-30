package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

public final class CheckHouseholds {
    private static MarketDay budget(boolean local,boolean both) {
        var m=new MarketDay(new Exchange());
        m.local=local;
        m.prices.put("grain",3L);
        m.people.add(new MarketDay.Resident("n1",24,2,90,true,"baker",10));
        m.people.add(new MarketDay.Resident("n2",0,2,30,false,"miner",0));
        m.households.married("n1","n2");
        if(both) m.households.married("n2","n1");
        for(String parent:List.of("n1","n2")) m.households.dependent(parent);
        m.run(new MarketDay.Conditions(1,90,false,false,1,47));
        return m;
    }
    public static void main(String[] args) {
        if(!CheckHouseholds.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions");
        var m=budget(true,true);
        assert m.purses.get("n1")==15 && m.purses.get("n2")==9;
        assert budget(true,false).purses.get("n2")==0 && budget(false,true).purses.get("n2")==0;
        var owner=m.people.getFirst();
        int baseline=m.households.risk(owner);
        m.households.temperament("n1",-10);
        assert m.households.risk(owner)<baseline;
        m.households.temperament("n1",8);
        assert m.households.risk(owner)>baseline;

        var clearing=new Exchange();
        var households=new MarketDay(clearing);
        households.local=true;
        households.onDuty.add("n100"); // Isolate the untouched purse from a separate crew wage.
        households.treasury=60;
        households.stock.putAll(Map.of("grain",8L,"ore",0L));
        households.prices.putAll(Map.of("grain",2L,"ore",12L));
        for(int i=0;i<26;i++) households.people.add(new MarketDay.Resident("n"+(100+i),200,1,85,true,"worker",0));
        households.run(new MarketDay.Conditions(1,90,false,false,1,27));
        assert clearing.firms.values().stream().filter(f->f.kind==Trade.VENTURE).findFirst().orElseThrow().director.equals("n101");
        assert households.purses.get("n100")==200;
        long counted=households.purses.values().stream().mapToLong(Long::longValue).sum();
        assert counted+clearing.census()+households.treasury==5260;
        var b=new Exchange();
        b.day=1;
        for(String w:List.of("n1","n2","n3","p")) b.change(w,CASH,100);
        int first=b.found("n2",Trade.SHOP,2);
        int second=b.found("n3",Trade.WORKSHOP,2);
        b.firm(second).clerk="n1";
        var priority=m.households.choices(b,"n1");
        assert priority.getFirst().id==second && priority.getLast().id==first;
        b.order("n1","c"+second,true,1,2);
        b.order("p","c"+second,true,1,1);
        b.pay("n1","p",98);
        m.households.recover(b,owner);
        assert b.cash("n1")==1 && b.get("p","c"+second)==1 && b.census()==400;
        b.audit();
        String filing=b.bulletin();
        assert !filing.contains("n1") && !filing.contains("n2") && !filing.contains("baker");
        System.out.println("PASS spouse support, child reserves, temperament, employer priority, diversification and funded distress sale");
    }
}
