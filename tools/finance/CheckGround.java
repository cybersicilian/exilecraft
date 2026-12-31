package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.CheckCredit.start;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** Independent commercial lease, sale, daily service and real collateral. */
public final class CheckGround {
    static final MarketGround.Site SITE=new MarketGround.Site(47,-337,915);
    static final String BUYER="p-landlord",OTHER="p-new";
    static Exchange book() {
        var b=new Exchange();
        b.day=1;
        b.ground.survey(b,SITE);
        start(b,"n-kitchen",Trade.SHOP,6);
        start(b,"n-bank",Trade.BANK,20);
        b.act(BUYER,50,b.revision,"deposit 50");
        b.act(OTHER,10,b.revision,"deposit 10");
        return b;
    }
    static void sell(Exchange b,long gross) {
        b.quotes.put("meals",gross);
        b.change("f2","meals",1);
        assert new LocalLots(b).sell(b.firm(2),"meals",1,Long.MAX_VALUE)==1;
    }
    static void reject(Runnable action) {
        try { action.run(); throw new AssertionError("Expected refusal"); }
        catch(IllegalArgumentException expected) { /* draft discarded */ }
    }
    static TradingDesk.Statement desk(Exchange b,String who) {
        return TradingDesk.read(TradingDesk.view(b,who,0,"Long Quay",0,List.of()).encode());
    }
    static void forms() {
        var b=book();
        var ready=desk(b,BUYER);
        var grant=Products.ground(ready).getFirst().instruction(new int[0]);
        assert grant.equals("buyground 8");
        reject(()->b.ground.validate(b,grant,()->null));
        reject(()->b.ground.validate(b,grant,()->new MarketGround.Site(47,-336,915)));
        b.ground.validate(b,grant,()->SITE);
        long all=b.census();
        var trial=b.tradingDraft(1,false);
        trial.act(BUYER,0,b.revision,grant);
        String review=TradingDesk.review(b,trial,BUYER,grant,0,0);
        assert review.contains("Pay "+DeskMoney.amount(8)) && review.contains("to day 29") && review.contains("No refund");
        assert b.cash(BUYER)==50 && trial.cash(TOWN)==8 && trial.census()==all;
        b.act(BUYER,0,b.revision,grant);
        var lease=desk(b,BUYER).ground();
        var forged=b.draft();
        forged.change(OTHER,lease.asset(),1);
        reject(forged::audit);
        var wiped=b.draft();
        wiped.change(BUYER,lease.asset(),-1);
        reject(wiped::audit);
        assert lease.owner() && !lease.pledged() && b.get(BUYER,lease.asset())==1;
        var forms=Products.ground(desk(b,BUYER));
        String order=forms.get(1).instruction(new int[]{3,1,4,1});
        assert order.equals("offer mortgage "+lease.asset()+" 1 3 1 4 Daily");
        reject(()->b.draft().act(BUYER,0,b.revision,order.replace(" 4 "," 28 ")));
        reject(()->b.draft().act(BUYER,0,b.revision,order.replace("mortgage","loan")));
        String list=forms.getFirst().instruction(new int[]{5});
        b.act(BUYER,0,b.revision,list);
        reject(()->b.draft().act(BUYER,0,b.revision,order));
        reject(()->b.draft().act(OTHER,0,b.revision,"buyground 6"));
        b.act(BUYER,0,b.revision,Products.ground(desk(b,BUYER)).getFirst().instruction(new int[0]));
        int id=b.next;
        b.act(BUYER,0,b.revision,order);
        assert desk(b,BUYER).ground().pledged() && Products.ground(desk(b,BUYER)).isEmpty();
        var quote=desk(b,OTHER).claims().stream().filter(d->d.id()==id).findFirst().orElseThrow();
        assert quote.terms().contains("Ground mortgage") && quote.terms().contains("Until default");
        assert !Banking.accepts(b,b.firm(5),b.deals.get(id));
        reject(()->b.draft().act(BUYER,0,b.revision,list));
        b.act(OTHER,0,b.revision,quote.instruction());
        var next=b.draft();
        next.day=3;
        settle(next);
        assert next.deals.get(id).prepaid()==1;
        next.act(BUYER,0,next.revision,"repay "+id);
        assert next.cash(OTHER)==11 && next.get(BUYER,lease.asset())==1;
        next.act(BUYER,0,next.revision,list);
        next.act(OTHER,0,next.revision,"buyground 5");
        next.inherit(OTHER,"p-heir");
        assert next.get("p-heir",lease.asset())==1 && next.census()==all && next.ground.view(next,BUYER).ask()==0;
        next.day=29;
        next.ground.survey(next,SITE);
        next.ground.expire(next);
        assert next.total(lease.asset())==0 && next.census()==all;
        next.act(BUYER,0,next.revision,grant);
        assert !next.ground.view(next,BUYER).asset().equals(lease.asset());
        next.audit();
        var oldJson=com.google.gson.JsonParser.parseString(new Exchange().save()).getAsJsonObject();
        oldJson.remove("ground");
        var old=Exchange.load(oldJson.toString());
        assert old.ground.view(old,BUYER)==null;
        System.out.println("PASS graphical ground grant, survey change, unique pledge, daily repayment, resale, estate and expiry");
    }
    static void foreclosure() {
        var b=book();
        b.change(TOWN,CASH,160);
        b.act(BUYER,0,b.revision,"buyground 8");
        String title=b.ground.view(b,BUYER).asset();
        long total=b.census();
        sell(b,6);
        assert b.cash(BUYER)==42;
        b=b.draft();
        sell(b,24);
        sell(b,40);
        assert b.cash(BUYER)==49 && b.firm(2).fees==7;
        assert b.ground.report(b).gross()==70 && b.ground.report(b).rent()==7;
        int id=b.next;
        b.act(BUYER,0,b.revision,"offer mortgage "+title+" 1 4 1 3");
        Banking.lend(b);
        assert b.deals.get(id).holder().equals("f5");
        sell(b,10);
        assert b.cash(BUYER)==54;
        var jumped=b.draft();
        jumped.day=60;
        jumped.ground.survey(jumped,SITE);
        settle(jumped);
        jumped.ground.expire(jumped);
        assert jumped.total(title)==0 && jumped.census()==total;
        long ledger=b.act(BUYER,0,b.revision,"withdraw 54");
        b.day=4;
        settle(b);
        assert b.get("f5",title)==1 && b.total(title)==1;
        long old=b.cash("f5");
        b.ground.survey(b,null);
        sell(b,10);
        assert b.cash("f5")==old;
        b.ground.survey(b,SITE);
        sell(b,10);
        assert b.cash("f5")==old+1;
        b.ground.manage(b);
        long ask=b.ground.view(b,OTHER).ask();
        assert ask>0;
        b.act(OTHER,0,b.revision,"buyground "+ask);
        assert b.get(OTHER,title)==1 && b.census()+ledger==total;
        b.audit();
        System.out.println("PASS rent across split receipts and reload, real bank seizes title, suspension and funded sale after default");
    }
    static void merchant(boolean revenue,boolean hungry) {
        var b=book();
        b.change(TOWN,CASH,100);
        if(revenue) sell(b,60);
        String person="n-factor";
        var m=new MarketDay(b);
        m.local=true;
        m.square=SITE;
        long all=b.census()+200;
        m.people.add(new MarketDay.Resident(person,200,2,95,!hungry,"merchant",20));
        m.run(new MarketDay.Conditions(2,90,false,false,1,12));
        assert b.ground.view(b,person).owner()==(revenue&&!hungry);
        assert b.census()+m.treasury+m.purses.get(person)==all;
    }
    static void productive(boolean funded,boolean export) {
        var b=book();
        var forge=start(b,"n-forge",Trade.FACTORY,6);
        forge.lastRun=1;
        b.ground.buy(b,forge.key(),8);
        b.change(TOWN,CASH,180);
        sell(b,60);
        if(!funded) b.firm(5).reserve=b.cash("f5");
        long all=b.census();
        var m=new MarketDay(b);
        m.square=SITE;
        m.local=true;
        m.prices.putAll(Map.of("ore",7L,"ingots",19L));
        m.stock.putAll(Map.of("ore",1L,"ingots",0L));
        m.people.add(new MarketDay.Resident("n-smith",0,2,40,true,"smith",0));
        m.run(new MarketDay.Conditions(2,92,false,false,1,13));
        var mortgage=b.deals.values().stream().filter(d->d.kind()==Kind.MORTGAGE).findFirst().orElseThrow();
        assert mortgage.live()==funded && mortgage.face()==3;
        assert m.stock.get("ingots")== (funded?1:0) && m.purses.get("n-smith")== (funded?2:0);
        assert b.census()+m.treasury+m.purses.get("n-smith")==all;
        String report=b.bulletin();
        assert !report.contains("n-forge") && !report.contains("ground-") && !report.contains("district") && !report.contains("-337");
        if(export) System.out.println("GROUND "+report);
    }
    public static void main(String[] args) {
        forms();
        foreclosure();
        merchant(true,false);
        merchant(false,false);
        merchant(true,true);
        System.out.println("PASS absent players, merchant bids only with known sales and protected subsistence");
        productive(false,false);
        productive(true,args.length>0);
        System.out.println("PASS real collateral buys ore, employs smith and produces ingots only with a willing lender");
    }
}
