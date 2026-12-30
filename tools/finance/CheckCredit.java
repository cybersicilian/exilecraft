package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** Same residents, demand, collateral and money supply. Only the lender's mandate changes. */
public final class CheckCredit {
    private static Firm start(Exchange b,String director,Trade trade,int price) {
        b.change(director,CASH,2L*price+1);
        return b.firm(b.found(director,trade,price));
    }
    private static MarketDay shift(Exchange b,int day,long chest,long ore,long ingots) {
        var m=new MarketDay(b);
        m.local=true;
        m.treasury=chest;
        m.stock.put("ore",ore);
        m.stock.put("ingots",ingots);
        m.prices.putAll(Map.of("grain",3L,"produce",4L,"meals",8L));
        m.prices.put("ore",5L);
        m.prices.put("ingots",13L);
        m.people.add(new MarketDay.Resident("n-worker",0,2,40,true,"smith",0));
        m.run(new MarketDay.Conditions(day,90,false,false,1,42));
        return m;
    }
    private static void loan(boolean financed,boolean export,boolean tight) {
        var b=new Exchange();
        b.day=4;
        b.perils.prices(b,Map.of("grain",3L,"produce",4L,"meals",tight && !financed?5L:8L));
        b.day=10;
        b.perils.prices(b,Map.of("grain",3L,"produce",4L,"meals",5L));
        // An older shop without produce must not strand the only smith.
        var shop=start(b,"n-shop",Trade.SHOP,18);
        var mill=start(b,"n-smith",Trade.FACTORY,8);
        b.change("n-customer",CASH,8);
        b.pay("n-customer",mill.key(),8);
        income(b,mill.key(),8);
        var bank=start(b,"n-banker",Trade.BANK,25);
        String asset="c"+shop.id;
        b.order(mill.key(),asset,true,1,18);
        b.change("n-outside",CASH,144);
        b.order("n-outside",asset,true,8,18);
        mill.lastRun=10;
        // The control has the same assets but all the bank's cash stays in reserve.
        if(tight) bank.reserve=b.cash(bank.key())-14;
        else if(!financed) bank.reserve=b.cash(bank.key());
        long supply=b.census()+100;
        var replay=b.draft();
        var m=shift(b,11,100,1,0);
        shift(replay,11,100,1,0);
        assert b.save().equals(replay.save());
        assert b.census()+m.treasury+m.purses.get("n-worker")==supply;
        var deed=b.deals.values().stream().filter(d->d.kind()==Kind.MORTGAGE).findFirst().orElseThrow();
        assert deed.daily() && deed.live()==financed;
        assert m.purses.get("n-worker")== (financed?2:0);
        assert m.stock.get("ingots")== (financed?1:0);
        assert m.stock.get("ore")== (financed?0:1);
        assert !b.bulletin().contains("n-worker");
        assert b.perils.pressure(11)==(tight && !financed);
        if(!financed) return;
        assert deed.holder().equals(bank.key()) && deed.face()==6;
        assert mill.wages==2 && mill.inputs==5 && mill.fees==1;
        assert b.statements.get(mill.key()).stream().anyMatch(text->text.contains("Funded by desk #"+bank.id));
        long bankIncome=bank.income;
        long bankCash=b.cash(bank.key());
        for(int i=12;i<=17;i++) {
            b=b.draft();
            m=shift(b,i,m.treasury,0,1);
            assert b.census()+m.treasury+2==supply;
            assert b.cash(bank.key())==bankCash+(i-11)+(i==17?1:0);
        }
        assert !b.deals.containsKey(deed.id()) && b.get(mill.key(),asset)==1;
        assert b.firm(bank.id).income==bankIncome+1;
        assert b.perils.pressure(17) && !b.perils.pressure(20);
        if(export) System.out.println("CREDIT "+b.bulletin());
    }
    private static void savings(long price) {
        var b=new Exchange();
        b.day=1;
        b.perils.prices(b,Map.of("grain",1L,"produce",1L,"meals",1L));
        b.day=2;
        b.perils.prices(b,Map.of("grain",1L,"produce",1L));
        b.day=7;
        b.change(HOARD,CASH,24);
        b.change("n-saver",CASH,8);
        offer(b,HOARD,Kind.SAVINGS,CASH,1,8,1,7);
        int id=b.next-1;
        take(b,"n-saver",b.deals.get(id));
        b=b.draft();
        long supply=b.census()+8;
        MarketDay m=new MarketDay(b);
        m.local=true;
        m.prices.putAll(Map.of("grain",price,"produce",5L,"meals",8L));
        m.people.add(new MarketDay.Resident("n-saver",8,2,20,false,"smith",0));
        m.run(new MarketDay.Conditions(9,90,false,true,1,42));
        assert !b.perils.pressure(9) && !b.bulletin().contains("BASKET");
        assert b.deals.containsKey(id)==(price==2);
        assert m.purses.get("n-saver")== (price==2?8:16);
        assert b.census()+m.treasury+m.purses.get("n-saver")==supply;
        b.audit();
    }
    private static void rivals() {
        var b=new Exchange();
        b.day=4;
        var bank=start(b,"n-banker",Trade.BANK,30);
        b.change(HOARD,CASH,40);
        offer(b,TOWN,Kind.SOVEREIGN,CASH,1,10,1,6);
        var request=b.deals.get(b.next-1);
        assert Banking.accepts(b,b.firm(1),request) && Banking.accepts(b,bank,request);
        var distressed=b.draft();
        distressed.firm(bank.id).missed++;
        Banking.lend(b);
        Banking.lend(distressed);
        assert b.deals.get(request.id()).holder().equals(bank.key());
        assert distressed.deals.get(request.id()).holder().equals(HOARD);
        assert b.cash(TOWN)==10 && distressed.cash(TOWN)==10;
        assert b.census()==distressed.census();
        b.audit();
        distressed.audit();
    }
    public static void main(String[] args) {
        loan(false,false,false); loan(true,Arrays.asList(args).contains("--export"),false);
        loan(false,false,true); loan(true,false,true);
        System.out.println("PASS same 14 liquid, weekly basket 12 to 15 blocks six for ore and wages, 15 to 15 keeps the shift");
        savings(2); savings(3);
        System.out.println("PASS adult food floor drives an actual early withdrawal, no claim for missing or stale weekly evidence");
        System.out.println("PASS competing autonomous bank funds six, pays for a real smith and ore, collects daily principal and one interest vs no output");
        rivals();
        System.out.println("PASS stronger private bank wins treasury business, payment failure shifts it to The Eternal Hoard without changing supply");
    }
}
