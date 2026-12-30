package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.MarketDay.Resident;

/** After the town and charter day shifts, rent one evening per surveyed
 * workshop. A specialisation is already counted under its parent room. */
final class RoomHire {
    private RoomHire() {}
    record Mandate(long limit,long through,String officer) {}

    static boolean eligible(Trade kind) { return kind==Trade.FACTORY || kind==Trade.WORKSHOP; }
    static void mandate(Exchange b,Firm f,long limit) {
        require(eligible(f.kind),"Choose a factory or workshop");
        if(limit==0) {
            require(f.hire!=null,"No pending workshop request");
            f.hire=null;
            b.entry(f.key(),"Evening request withdrawn");
            return;
        }
        require(f.hire==null || f.hire.through<b.day || !f.hire.officer.equals(f.director),"Cancel the earlier request first");
        f.hire=new Mandate(limit,addExact(b.day,7),f.director);
        b.entry(f.key(),"Evening hire · up to "+limit+" through day "+f.hire.through);
    }
    static void expire(Exchange b,Firm f) {
        if(f.hire!=null && (f.failed || f.hire.through<b.day || !f.hire.officer.equals(f.director))) {
            f.hire=null;
            b.entry(f.key(),"Evening request lapsed. No charge.");
        }
    }
    static void close(Exchange b,MarketDay market,List<Firm> firms,List<Resident> crew) {
        int rooms=market.workshops;
        for(Firm f:firms) {
            if(rooms<=0 || crew.isEmpty()) return;
            if(!eligible(f.kind) || f.failed || f.missed>0 || f.lastRun!=b.day ||
                    f.hire==null && !CorporateControl.resident(b,f)) continue;
            String who=f.key(),input=InstitutionalOrders.input(f.kind),output=Founders.output(f.kind);
            if(b.get(who,output)>0 || b.get(TOWN,input)<1) continue;
            long cost=market.lots.ask(input),sale=market.lots.bid(output);
            if(cost<=0 || sale<=0 || sale>b.cash(TOWN)-Contracts.due(b,TOWN)) continue;
            long budget=min(b.free(f),Banking.liquid(b,f));
            if(f.hire!=null) budget=min(budget,f.hire.limit);
            long cap=min(sale-1,budget)-cost-1;
            long hazard=b.perils.active(b.day,Perils.Cause.PLAGUE)?2:0;
            var worker=crew.stream().filter(r->r.fed() && r.wage()<=cap-hazard && cap>hazard)
                .max(Comparator.comparingInt((Resident r)->Founders.skill(f.kind,r.trade()))
                        .thenComparingLong(r->-r.wage())).orElse(null);
            if(worker==null) continue;
            long wage=max(1,worker.wage())+hazard;
            b.change(TOWN,input,-1);
            b.pay(who,TOWN,addExact(cost,1));
            b.payShift(who,worker.id(),wage);
            f.wages=addExact(f.wages,wage);
            f.inputs=addExact(f.inputs,cost);
            f.fees=incrementExact(f.fees);
            b.change(who,output,1);
            require(market.lots.sell(f,output,1,Long.MAX_VALUE)==1,"Evening customer withdrew");
            crew.remove(worker);
            rooms--;
            f.hire=null;
            f.report(News.EVENING,b.day);
            b.entry(who,"Evening shift · "+input+" "+cost+" · room 1 · wages "+wage+" · sold "+output+" for "+sale);
        }
    }
}
