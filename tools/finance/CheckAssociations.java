package com.cybersicilian.exile_commons.finance;

import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.Associations.Charter.*;
import java.util.*;

public final class CheckAssociations {
    static final String lead="n-first",partner="n-second";
    static void exercise(Associations.Charter type,String refusal,boolean export) {
        var b=new Exchange();
        b.day=10;
        var m=new MarketDay(b);
        m.local=true;
        m.shrine=type==ORDER && !refusal.equals("shrine");
        m.treasury=40;
        String job=type==ORDER?"cleric":type==GUILD?"smith":"merchant";
        if(type==FAMILY) {
            m.households.married(lead,partner);
            if(!refusal.equals("estranged")) m.households.married(partner,lead);
        }
        for(String name:List.of(lead,partner)) {
            boolean first=name.equals(lead);
            var reference=new MarketDay.Resident(name,0,3,70,true,job,4);
            int budget=first?18:9;
            long money=9+Math.ceilDiv(budget*100,m.households.risk(reference));
            m.people.add(new MarketDay.Resident(name,money,3,70,first||!refusal.equals("hungry"),job,4));
            m.onDuty.add(name);
        }
        if(type==GUILD) {
            b.change("n-maker",CASH,61);
            var shop=b.firm(b.found("n-maker",Trade.FACTORY,30));
            if(!refusal.equals("idle")) shop.lastRun=10;
            offer(b,shop.key(),Kind.BOND,CASH,1,10,2,6);
        } else offer(b,TOWN,Kind.SOVEREIGN,CASH,1,10,2,6);
        if(refusal.equals("incumbent")) b.change(HOARD,CASH,60);
        int id=b.next-1;
        long start=b.census()+m.treasury+m.people.stream().mapToLong(MarketDay.Resident::purse).sum();
        m.run(new MarketDay.Conditions(11,90,false,false,0,1));
        assert start==b.census()+m.treasury+m.purses.get(lead)+m.purses.get(partner);
        var lender=b.firms.values().stream().filter(f->f.association!=null).findFirst();
        if(!refusal.isEmpty()) {
            assert lender.isEmpty():refusal;
            return;
        }
        var bank=lender.orElseThrow();
        assert bank.association==type && b.deals.get(id).holder().equals(bank.key());
        assert b.cash(bank.key())==14 && b.get(lead,"c"+bank.id)==2 && b.get(partner,"c"+bank.id)==1;
        assert m.purses.get(lead)>=9 && m.purses.get(partner)>=9;
        assert m.purses.get(lead)==m.people.getFirst().purse()-17;
        assert m.purses.get(partner)==m.people.getLast().purse()-8;
        assert !b.bulletin().contains(lead) && !b.bulletin().contains(partner);
        if(export) System.out.println("CIRCLE "+b.bulletin());
        b=b.draft();
        assert b.firm(bank.id).association==type;
        b.inherit(lead,"n-heir");
        assert b.get("n-heir","c"+bank.id)==2 && b.firm(bank.id).director.equals("n-heir");
        b.day=16;
        b.change(TOWN,CASH,m.treasury);
        settle(b);
        assert b.firm(bank.id).income==2 && b.cash(bank.key())==26;
        assert b.census()+m.purses.get(lead)+m.purses.get(partner)==start;
        b.audit();
    }
    public static void main(String[] args) {
        for(var type:Associations.Charter.values()) {
            exercise(type,"",Arrays.asList(args).contains("--export"));
            exercise(type,"hungry",false);
            exercise(type,"incumbent",false);
        }
        exercise(ORDER,"shrine",false);
        exercise(GUILD,"idle",false);
        exercise(FAMILY,"estranged",false);
        System.out.println("PASS merchant kin, craft guild and shrine order jointly subscribe, lend and inherit, independent vetoes, incumbent and idle borrower");
    }
}
