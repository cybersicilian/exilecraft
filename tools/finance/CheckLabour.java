package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.CheckCredit.start;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** Same purse, labour pool, stock, orders and deposits. The maximum bank
 * advance alone determines which employer can bid for the only hand. */
public class CheckLabour {
    record Result(Exchange book,MarketDay close,int kitchen,int forge,int lender,long total) {}
    static Result close(boolean credit,boolean spare,boolean working,boolean ore,boolean shut) {
        var b=new Exchange();
        b.day=10;
        var kitchen=start(b,"n-baker",Trade.SHOP,18);
        kitchen.lastRun=9;
        var forge=start(b,"n-maker",Trade.FACTORY,9);
        forge.lastRun=10;
        b.change("n-customer",CASH,8);
        b.pay("n-customer",forge.key(),8);
        income(b,forge.key(),8);
        var bank=start(b,"n-lender",Trade.BANK,25);
        if(!credit) bank.reserve=b.cash(bank.key());
        String asset="c"+kitchen.id;
        b.order(forge.key(),asset,true,1,18);
        b.change("n-outside",CASH,144);
        b.order("n-outside",asset,true,8,18);
        long supply=b.census()+100;
        var m=new MarketDay(b);
        m.local=true;
        m.treasury=100;
        m.stock.putAll(Map.of("ore",ore?1L:0L,"ingots",0L,"produce",1L,"meals",0L));
        m.prices.putAll(Map.of("ore",5L,"ingots",13L,"produce",4L,"meals",8L));
        m.people.add(new MarketDay.Resident("n-hand",0,2,40,true,"smith",0));
        if(working) m.onDuty.add("n-hand");
        if(spare) m.people.add(new MarketDay.Resident("n-help",0,2,40,true,"cook",0));
        m.run(new MarketDay.Conditions(11,90,false,shut,1,42));
        assert b.census()+m.treasury+m.purses.values().stream().mapToLong(Long::longValue).sum()==supply;
        assert !b.bulletin().contains("n-hand") && !b.bulletin().contains("n-baker");
        b.audit();
        return new Result(b,m,kitchen.id,forge.id,bank.id,supply);
    }
    static void verify(Result r,boolean loan,long wages,long meals,long ingots,int vacancies) {
        var b=r.book;
        assert r.close.purses.values().stream().mapToLong(Long::longValue).sum()==wages:r.close.purses;
        assert r.close.stock.get("meals")==meals && r.close.stock.get("ingots")==ingots:r.close.stock;
        assert b.firm(r.kitchen).wages+b.firm(r.forge).wages==wages;
        assert b.deals.values().stream().anyMatch(d->d.kind()==Kind.MORTGAGE && d.live() &&
            d.writer().equals("f"+r.forge) && d.holder().equals("f"+r.lender))==loan;
        assert b.perils.filings(b.day).stream().filter(a->a.cause()==Perils.Cause.LABOUR)
            .mapToLong(Perils.Entry::lost).sum()==vacancies;
        assert b.draft().bulletin().equals(b.bulletin());
    }
    public static void main(String[] args) {
        var funded=close(true,false,false,true,false);
        var denied=close(false,false,false,true,false);
        assert funded.total==denied.total;
        verify(funded,true,4,0,1,1);
        verify(denied,false,2,1,0,0);
        var b=funded.book;
        assert b.save().equals(close(true,false,false,true,false).book.save());
        assert b.statements.get("f"+funded.forge).stream().anyMatch(s->s.contains(DeskMoney.amount(2)+" hiring premium"));
        assert Gazette.reports(b).stream().anyMatch(s->s.contains("Hiring hall"));
        if(args.length>0) System.out.println("LABOUR "+b.bulletin());
        System.out.println("PASS same household and cash supply, secured bank advance wins smith, doubles wages and replaces meals with ingots");
        verify(close(true,true,false,true,false),true,4,1,1,0);
        verify(close(true,false,true,true,false),true,0,0,0,2);
        verify(close(true,false,false,false,false),true,2,1,0,0);
        verify(close(true,false,false,true,true),false,0,0,0,0);
        System.out.println("PASS idle day jobs cannot work twice, spare cook removes premium, missing inputs and closed halls create no false claims");

        b=b.draft();
        var kitchen=b.firm(funded.kitchen);
        var lender=b.firm(funded.lender);
        offer(b,kitchen.key(),Kind.BOND,CASH,1,4,1,6);
        var request=b.deals.get(b.next-1);
        assert !Banking.accepts(b,lender,request);
        b.day=13;
        assert !Banking.accepts(b,lender,request);
        kitchen.lastRun=13;
        assert Banking.accepts(b,lender,request);
        kitchen.lastRun=9;
        b.day=14;
        assert Banking.accepts(b,lender,request);
        assert !Perils.record(b,Perils.Cause.LABOUR,14,0);
        assert !Perils.record(b,Perils.Cause.LABOUR,14,64);
        System.out.println("PASS worker shortage delays unsecured credit after reload, a staffed shift or three days restores eligibility");
    }
}
