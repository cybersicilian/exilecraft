package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.CheckCredit.start;
import static com.cybersicilian.exile_commons.finance.CheckFinance.reject;

/** A failed intermediary can have a perfectly good loan asset and no cash.
 * Liquidation needs an actual buyer, who may subsequently lose the purchase. */
public final class CheckEstateMarket {
    static final String SAVER="p-saver", JUNIOR="p-junior", VISITOR="p-visitor", SUPPLIER="n-supplier";
    static Exchange opening(Kind instrument) {
        var b=new Exchange();
        b.day=1;
        start(b,"n-clerk",Trade.BANK,2);
        start(b,"p-miller",Trade.FACTORY,3);
        start(b,"n-rival",Trade.BANK,30);
        for(String key:List.of(SAVER,JUNIOR,VISITOR,SUPPLIER)) b.change(key,CASH,20);
        offer(b,"f2",Kind.SAVINGS,CASH,1,8,1,1);
        take(b,SAVER,b.deals.get(b.next-1));
        offer(b,"f2",Kind.BOND,CASH,1,6,1,5);
        take(b,JUNIOR,b.deals.get(b.next-1));
        b.pay(SUPPLIER,"f5",4);
        income(b,"f5",4);
        b.firm(5).lastRun=1;
        if(instrument==Kind.CONVERTIBLE) b.cancel("f5",b.best("p5",false,"").id());
        offer(b,instrument==Kind.SOVEREIGN?TOWN:"f5",instrument,instrument==Kind.CONVERTIBLE?"p5":CASH,1,8,2,5);
        take(b,"f2",b.deals.get(b.next-1));
        b.pay("f2",SUPPLIER,10);
        expense(b,"f2",10);
        long total=b.census();
        b.day=2;
        settle(b);
        assert b.census()==total && b.firms.get(2).failed && b.estates.due(2)==16;
        assert b.resale.size()==1 && b.resale.values().iterator().next()==6;
        return b.draft();
    }
    static int claim(Exchange b) { return b.resale.keySet().iterator().next(); }
    static void morning(Exchange b,boolean open) {
        long total=b.census();
        var m=new MarketDay(b);
        m.local=true;
        m.treasury=40;
        m.run(new MarketDay.Conditions(3,95,false,!open,1,80));
        assert b.census()+m.treasury==total+40;
        String saved=b.save();
        m.run(new MarketDay.Conditions(3,95,false,!open,1,80));
        assert b.save().equals(saved) && saved.equals(b.draft().save());
    }
    static String bank(boolean lends,boolean defaulted) {
        var b=opening(Kind.BOND);
        int note=claim(b);
        if(!lends) b.firm(8).reserve=b.cash("f8");
        long total=b.census(), factory=b.cash("f5"),capital=b.cash("f8");
        var twin=b.draft();
        morning(b,true);
        morning(twin,true);
        assert b.save().equals(twin.save());
        assert b.cash("f5")==factory && b.census()==total;
        assert b.estates.due(2)==(lends?10:16) && b.cash(SAVER)==(lends?18:12);
        assert b.cash(JUNIOR)==14 && b.cash("f8")==capital-(lends?6:0);
        if(lends) {
            assert b.resale.isEmpty() && b.deals.get(note).holder().equals("f8");
            assert b.basis.get(note)==6 && b.firms.get(2).transfer.price()==6;
            assert b.firms.get(2).fees==12 && b.firms.get(2).income==0;
            assert Gazette.reports(b).stream().anyMatch(line->line.contains("sold BOND for 6"));
        } else assert b.resale.size()==1 && b.firms.get(2).transfer==null;
        String report=b.bulletin();
        for(String hidden:List.of(SAVER,JUNIOR,VISITOR,"n-clerk","p-miller","n-rival","creditor","holder","seller"))
            assert !report.contains(hidden):hidden;
        if(defaulted) {
            b.pay("f5",SUPPLIER,b.cash("f5"));
            expense(b,"f5",factory);
        }
        b.day=6;
        settle(b);
        assert b.census()==total && !b.deals.containsKey(note);
        assert b.cash("f8")==capital+(lends?(defaulted?-6:4):0);
        if(lends) {
            assert b.firm(8).fees==(defaulted?6:0);
            assert b.firm(8).income==(defaulted?0:4);
        } else if(!defaulted) {
            assert b.cash("f2")==10;
            b.day++;
            settle(b);
            assert b.cash(SAVER)==21 && b.cash(JUNIOR)==15;
        }
        assert b.save().equals(b.draft().save());
        return report;
    }
    static void desk(Kind kind) {
        var b=opening(kind);
        int id=claim(b);
        var view=TradingDesk.read(TradingDesk.view(b,VISITOR,0,"Forge",0,List.of()).encode());
        var quote=view.claims().stream().filter(d->d.id()==id).findFirst().orElseThrow();
        assert quote.receiver() && quote.terms().contains("Receiver sale") && quote.terms().contains("+66.67%");
        String order=CheckDesk.defaults(Products.actions(view,quote).getFirst());
        long total=b.census();
        var draft=b.draft();
        draft.act(VISITOR,0,b.revision,order);
        assert TradingDesk.review(b,draft,VISITOR,order,0,0).contains("No recourse");
        assert draft.cash(VISITOR)==14 && draft.census()==total && draft.cash("f2")==6;
        reject(()->draft.draft().act(VISITOR,0,b.revision,order));
        b.pay(VISITOR,"f2",12);
        reject(()->b.draft().act(VISITOR,0,b.revision,order));
        settle(b);
        assert b.resale.isEmpty() && b.estates.due(2)==4;
        if(kind==Kind.CONVERTIBLE) {
            draft.act(VISITOR,0,draft.revision,"exercise "+id);
            assert draft.get(VISITOR,"p5")==1 && draft.census()==total;
        }
    }
    static void refusal() {
        for(int scenario=0;scenario<3;scenario++) {
            var b=opening(Kind.BOND);
            if(scenario==1) b.firm(5).lastRun=-1;
            if(scenario==2) b.firm(5).director=b.firm(8).director;
            morning(b,scenario!=0);
            assert b.estates.due(2)==16 && b.cash("f8")==60;
        }
    }
    public static void main(String[] args) {
        String receipt=bank(true,false);
        bank(true,true);
        bank(false,false);
        bank(false,true);
        refusal();
        System.out.println("PASS failed holder sells without refinancing, depositor priority, solvent refusal, protected capital and real subsequent loss");
        for(Kind kind:List.of(Kind.BOND,Kind.SOVEREIGN,Kind.CONVERTIBLE)) desk(kind);
        System.out.println("PASS three receiver instruments through portfolio purchase, changed need, stale signature and conversion with asset custody");
        if(List.of(args).contains("--export")) System.out.println("ESTATE "+receipt);
    }
}
