package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

public final class CheckWeek {
    private static void sell(Exchange b,String asset,long price) {
        b.order("n-holder",asset,false,1,price);
        b.order("p-client",asset,true,1,price);
    }
    private static void distribute(Exchange b) {
        offer(b,"f2",Kind.CREDIT,CASH,1,8,5,3);
        take(b,"p-client",b.deals.get(b.next-1));
        b.dividend(b.firm(2));
    }
    public static void main(String[] args) {
        var b=new Exchange();
        b.day=1;
        CheckControl.found(b,"n-holder",Trade.FUND,4);
        CheckControl.found(b,"n-holder",Trade.INDEX,4);
        b.change("p-client",CASH,90);
        b.order("p-client","p2",true,1,5);
        long total=b.census();
        distribute(b); // opening day distribution must not enter the measured interval
        b.perils.observe(b,true,false);
        b.day=4; settle(b);
        b.perils.measure(b,Map.of(),Map.of("ore",2.0));
        b.perils.observe(b,false,true);
        distribute(b);
        b=b.draft();
        b.day=8; settle(b);
        assert b.history.week(b,"c2")==null;
        sell(b,"c2",3);
        sell(b,"c5",2);
        b.order("p-client","p2",false,1,4);
        b.order("n-holder","p2",true,1,4);
        assert b.firm(2).paid==10 && b.census()==total;
        var fund=b.history.week(b,"c2");
        assert fund.equals(new TradingDesk.Week(4,3,2)) && fund.change().equals("+25.0%");
        assert b.history.week(b,"p2").equals(new TradingDesk.Week(5,4,1));
        assert b.history.week(b,"c5").change().equals("-50.0%");
        System.out.println("PASS exact same week, common and preferred distributions, loss without dividends, opening-day exclusion");
        var state=TradingDesk.read(TradingDesk.view(b,"p-client",0,"Salt Bay",0,List.of()).encode());
        assert state.stocks().stream().anyMatch(s->s.asset().equals("c2") && fund.equals(s.week()));
        var matched=state.stocks().stream().filter(s->s.asset().equals("c2")).findFirst().orElseThrow();
        String detail=state.weekDetails(matched);
        assert state.weekReports().size()==2 && detail.contains("Day 4 · Freight receipts · 2") && detail.contains("Mill recorded");
        assert !detail.contains("Lean season") && !detail.contains("n-holder") && !detail.contains("p-client");
        assert state.reports().stream().anyMatch(s->s.contains("Lean season"));
        System.out.println("PASS same-market week context, two dated sources, opening report stays only in News");
        assert !b.bulletin().contains("n-holder") && !b.bulletin().contains("p-client");
        if(args.length>0) System.out.println("WEEK "+b.bulletin());
        System.out.println("PASS matching public and private benchmarks without investor accounts or trading basis");
        var legacy=Exchange.load(b.save().replaceAll(",\"subsequent\":[0-9]+",""));
        assert legacy.history.week(legacy,"c2")==null;
        var failed=b.draft();
        failed.firm(2).failed=true;
        assert failed.history.week(failed,"c2")==null;
        b.day=9;
        assert b.history.week(b,"c2")==null;
        System.out.println("PASS absent endpoint, legacy close without payout history and failed issuer suppress returns");
    }
}
