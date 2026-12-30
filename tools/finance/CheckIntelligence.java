package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

public final class CheckIntelligence {
    static final String client="p-client",heir="p-heir";
    static Exchange market(boolean courier,boolean funded,long ore) {
        var source=new Exchange();
        source.day=1;
        source.change(HOARD,CASH,funded?12:0);
        source.quotes.put("ore",ore);
        var b=new Exchange();
        b.day=2;
        b.quotes.put("ore",4L);
        b.change(HOARD,CASH,20);
        b.change(client,CASH,50);
        for(var kind:List.of(Trade.VENTURE,Trade.FUND,Trade.BROKER)) {
            String founder="n-"+kind;
            b.change(founder,CASH,81);
            b.found(founder,kind,kind==Trade.VENTURE?7:30);
        }
        b.pay("n-VENTURE","f2",4);
        Contracts.income(b,"f2",4);
        b.dispatches.carry("private-origin",source,2,300,100,courier);
        b.audit();
        return b;
    }
    static boolean sealed(Exchange b,String actor) {
        var view=TradingDesk.view(b,actor,0,"Port",0,List.of());
        return view.reports().stream().anyMatch(row->row.contains("Sealed · ore 173"));
    }
    static void day(Exchange b,int day) {
        var m=new MarketDay(b);
        m.local=true;
        m.prices.put("ore",4L);
        m.run(new MarketDay.Conditions(day,95,false,false,0,21));
        b.change(TOWN,CASH,m.treasury);
    }
    public static void main(String[] args) {
        for(var blind:List.of(market(true,true,173),market(false,false,173))) {
            long before=blind.census();
            try { blind.act(client,0,blind.revision,"dispatch sealed"); throw new AssertionError(); }
            catch(IllegalArgumentException expected) { assert blind.cash(client)==50 && blind.census()==before; }
        }
        var b=market(false,true,173);
        long before=b.census();
        var order=Products.create(TradingDesk.view(b,client,0,"Port",0,List.of()),"c2").stream()
            .filter(f->f.label().equals("Sealed Dispatch")).findFirst().orElseThrow().instruction(new int[]{});
        b.order(client,"c2",true,1,2);
        int old=b.next-1;
        var preview=b.draft();
        preview.act(client,0,b.revision,order);
        String note=TradingDesk.review(b,preview,client,order,0,0);
        assert !note.contains("173") && note.contains("lodge 6") && !sealed(b,client);
        assert !preview.page(client).toString().contains("173");
        b=preview.draft();
        assert sealed(b,client) && !sealed(b,heir) && !b.bulletin().contains("private-origin");
        assert b.cash(client)==40 && b.cash("f8")==62;
        b.order("n-VENTURE","c2",false,1,2);
        assert !b.orders.containsKey(old);
        var noViolation=b.draft();
        noViolation.inherit(client,heir);
        noViolation.day=4;
        noViolation.intelligence.dawn(noViolation);
        assert noViolation.cash(heir)==46 && noViolation.cash(TOWN)==0 && noViolation.census()==before;
        var indirect=b.draft();
        indirect.firm(5).director=client;
        int bid=indirect.next;
        indirect.act(client,0,indirect.revision,"manage 5 buy c2 1 3");
        var cancelled=indirect.draft();
        cancelled.cancel("f5",bid);
        cancelled.audit();
        var unfilled=indirect.draft();
        unfilled.day=4;
        unfilled.intelligence.dawn(unfilled);
        unfilled.audit();
        assert unfilled.cash(client)==46 && unfilled.cash(TOWN)==0;
        indirect=indirect.draft();
        indirect.firm(5).director="n-new";
        indirect.order("n-VENTURE","c2",false,1,3);
        indirect.day=4;
        indirect.intelligence.dawn(indirect);
        assert indirect.cash(TOWN)==6 && indirect.census()==before;
        indirect.audit();
        System.out.println("PASS managed order attribution survives change of director, unfilled and cancelled bids exempt");
        var fill=b.draft();
        fill.act(client,0,b.revision,"buy c2 1 7");
        assert TradingDesk.review(b,fill,client,"buy c2 1 7",0,0).contains("forfeits");
        fill.inherit(client,heir);
        fill=fill.draft();
        fill.day=4;
        fill.intelligence.dawn(fill);
        fill.intelligence.dawn(fill);
        assert fill.cash(TOWN)==6 && fill.cash(heir)==33 && fill.census()==before;
        assert fill.firm(1).news==News.AUDIT && !fill.bulletin().contains(client);
        fill.audit();
        System.out.println("PASS paid private dispatch, public twin and unfunded refusal, preview secrecy, old bid exempt, succession, one forfeiture and census");
        var fund=market(false,true,173);
        var control=market(false,false,173);
        var cheap=market(false,true,3);
        for(var x:List.of(fund,control,cheap)) { x.day=1; day(x,2); }
        assert fund.get("f5","c2")==1 && control.get("f5","c2")==0 && cheap.get("f5","c2")==0;
        assert fund.cash("f5")==45 && control.cash("f5")==60 && cheap.cash("f5")==52;
        day(fund,4); day(cheap,4);
        assert fund.cash(TOWN)==6 && cheap.cash(TOWN)==0 && fund.census()==before && cheap.census()==before;
        System.out.println("PASS independent fund buys only on a favourable leaked observation, abstains on poor news and no dispatch, settlement feeds the town");
    }
}
