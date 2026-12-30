package com.cybersicilian.exile_commons.finance;

import java.util.*;
import com.google.gson.JsonParser;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.MarketDay.*;

public final class CheckPaidShift {
    private static final UUID A=new UUID(103,9), B=new UUID(103,10), C=new UUID(103,11);
    private static Resident hand(UUID id) { return new Resident("n"+id,0,2,80,true,"smith",0); }

    static void assertPaid(Exchange b,long today,UUID id,boolean paid) {
        assert b.paidShift(id,today)==paid;
        assert !b.paidShift(id,today+1) && !b.paidShift(id,today-1);
        assert !b.paidShift(null,today) && !b.bulletin().contains(id.toString());
        assert !TradingDesk.view(b,"p-test",0,"Quay",0,List.of()).encode().contains(id.toString());
        var reloaded=Exchange.load(b.save());
        assert reloaded.paidShift(id,today)==paid && b.save().equals(reloaded.save());
    }
    static Exchange legacy(Exchange b) {
        var old=JsonParser.parseString(b.save()).getAsJsonObject();
        old.remove("paidHands");
        return Exchange.load(old.toString());
    }
    static void evening(boolean unavailable,boolean building) {
        var b=CheckCapital.found("p-chief");
        if(building) b.act("p-chief",0,b.revision,"expand 2");
        b.act("p-chief",0,b.revision,"manage 2 evening 10");
        long before=b.census();
        var m=new MarketDay(b);
        m.local=true; m.treasury=200; m.workshops=1;
        m.prices.putAll(Map.of("ore",4L,"ingots",11L));
        m.stock.putAll(Map.of("ore",10L,"ingots",1L));
        m.people.add(hand(A));
        m.people.add(hand(B));
        if(building) m.people.add(hand(C));
        if(unavailable) m.onDuty.add("n"+B);
        var day=new Conditions(2,90,false,false,1,3);
        m.run(day);
        assertPaid(b,2,A,true);
        assertPaid(b,2,B,!unavailable);
        assertPaid(b,2,C,building);
        assert m.purses.get("n"+A)==(building?4:2):m.purses;
        long lots=building?2:1;
        assert m.purses.get(b.firm(2).clerk)==2*lots:m.purses;
        if(unavailable) assert m.purses.get("n"+B)==0;
        long total=(building?4:0)+2*lots+(unavailable?0:2);
        assert b.firm(2).wages==total && m.stock.get("ore")==10-lots-(unavailable?0:1):m.purses;
        assert m.purses.values().stream().mapToLong(Long::longValue).sum()==total:m.purses;
        assert (b.firm(2).news==News.EVENING)==!unavailable;
        assert before+200==b.census()+m.treasury+m.purses.values().stream().mapToLong(Long::longValue).sum();
        var state=b.save();
        m.run(day);
        assert b.save().equals(state);
        CheckFinance.reject(()->b.payShift("f2","n"+A,1));
        assert b.save().equals(state);
        var previous=legacy(b);
        UUID primary=UUID.fromString(b.firm(2).clerk.substring(1));
        assertPaid(previous,2,primary,true);
        // Older registers have no named evening worker. Do not invent one.
        if(!building && !unavailable) assert !previous.paidShift(primary.equals(A)?B:A,2);
        var restored=b.draft();
        new MarketDay(restored).run(day);
        assert restored.save().equals(state);
        var quiet=new MarketDay(restored);
        quiet.local=true;
        quiet.run(new Conditions(3,90,false,true,0,3));
        for(UUID id:List.of(A,B,C)) assertPaid(restored,3,id,false);
    }

    public static void pools(boolean away) {
        var b=CheckStaff.town();
        CheckCredit.start(b,"n-chief",Trade.BANK,25);
        CheckCredit.start(b,"p-issuer",Trade.FACTORY,3);
        var m=CheckStaff.day(b,away,true);
        assert m.purses.get(CheckStaff.CLERK.id())==(away?0:1);
        assert m.purses.get(CheckStaff.SMITH.id())==(away?0:2);
        assertPaid(b,11,CheckStaff.EMPLOYEE,!away);
        assertPaid(legacy(b),11,CheckStaff.EMPLOYEE,!away);
        b=CheckFactoryFinance.factory(true,3);
        m=CheckFactoryFinance.hiring(b,500,0);
        m.people.removeIf(p->p.id().equals(CheckFactoryFinance.WORKER));
        m.people.add(hand(A));
        if(away) m.onDuty.add("n"+A);
        m.prices.putAll(Map.of("ore",8L,"ingots",21L));
        m.stock.putAll(Map.of("ore",1L,"ingots",0L));
        CheckFactoryFinance.close(b,m,7);
        assert m.purses.get("n"+A)==(away?0:2) && m.stock.get("ingots")== (away?0:1);
        assert b.census()+m.treasury+m.purses.get("n"+A)==519;
        assertPaid(b,7,A,!away);
    }
    public static void main(String[] args) {
        if(!CheckPaidShift.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions");
        for(boolean away:List.of(true,false)) {
            pools(away);
            for(boolean build:List.of(false,true)) evening(away,build);
        }
        System.out.println("PASS dated plant, desk, evening and construction wages, active absence, release, legacy receipts, privacy, replay and census");
    }
}
