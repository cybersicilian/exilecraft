package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.MarketDay.*;

/** One local hiring round after creditors have advanced real cash. A bid uses
 * just the next executable lot. Requote after each hire as stores run down. */
final class LabourMarket {
    private LabourMarket() {}
    record Match(Firm firm,Resident worker,long premium) {}
    static Match bid(Exchange b,MarketDay day,Conditions c,Firm f,List<Resident> hands) {
        if(f.kind==Trade.TRADER && c.roads()==0 || f.kind==Trade.VENTURE && day.shortage) return null;
        String input=InstitutionalOrders.input(f.kind),output=Founders.output(f.kind);
        if(!b.quotes.containsKey(input) || !b.quotes.containsKey(output)) return null;
        boolean stored=b.get(f.key(),input)>0;
        if(!stored && b.get(TOWN,input)<1) return null;
        long purchase=stored?0:day.lots.ask(input);
        long sale=day.lots.bid(output);
        if(!stored && purchase<1 || sale<1 || sale>b.cash(TOWN)-Contracts.due(b,TOWN)) return null;
        boolean expedition=f.kind==Trade.VENTURE;
        long afterCosts=Banking.liquid(b,f)-purchase-(expedition?2:1);
        if(afterCosts<1) return null;
        var person=hands.stream().filter(p->day.wage(f,p)<=afterCosts)
            .max(Comparator.comparingInt((Resident p)->skill(f,p)).thenComparingLong(p->-day.wage(f,p))).orElse(null);
        if(person==null) return null;
        long wage=day.wage(f,person);
        // Keep half the anticipated operating surplus and the bank's full
        // reserve. The actual selling price and expedition outcome can differ.
        long expected=expedition?4*sale*(100-b.danger)/100:sale;
        long margin=expected-day.lots.ask(input)-(expedition?2:1)-wage;
        long premium=min(2,min(afterCosts-wage,max(0,margin/2)));
        return new Match(f,person,premium);
    }

    static int skill(Firm f,Resident person) {
        return Founders.skill(f.kind,person.trade())+(person.id().equals(f.clerk)?3:0);
    }

    static Match next(Exchange b,MarketDay day,Conditions c,List<Firm> remaining,List<Resident> hands) {
        // Retain the ordinary least-recently-employed order unless there are
        // more funded shifts than workers. Stable ties keep that same rotation.
        if(remaining.size()>hands.size()) {
            int openings=0;
            Match best=null;
            for(Firm f:remaining) {
                var bid=bid(b,day,c,f,hands);
                if(bid==null) continue;
                openings++;
                if(best==null || bid.premium>best.premium || bid.premium==best.premium &&
                        skill(f,bid.worker)>skill(best.firm,best.worker)) best=bid;
            }
            if(openings>hands.size()) return best;
        }
        var first=remaining.getFirst();
        return new Match(first,MarketDay.worker(first,hands),0);
    }

    static void vacancies(Exchange b,MarketDay day,Conditions c,List<Firm> remaining) {
        if(remaining.isEmpty()) return;
        // Only a funded vacancy at a known local wage counts. Absent supplies
        // and unstaffed ghost towns cannot manufacture a labour shock.
        var local=day.people.stream().filter(Resident::fed).toList();
        if(local.isEmpty()) return;
        int missed=0;
        for(Firm f:remaining) {
            var bid=bid(b,day,c,f,local);
            if(bid==null) continue;
            f.vacancy=b.day;
            Recruitment.missed(b,day,c,bid);
            b.entry(f.key(),"Shift unfilled · all available hands engaged. No wages drawn.");
            missed++;
        }
        if(missed>0) Perils.record(b,Perils.Cause.LABOUR,b.day,missed);
    }

    static boolean unstaffed(Exchange b,Firm f) {
        return f.vacancy!=null && f.vacancy>f.lastRun && f.vacancy<=b.day && b.day-f.vacancy<3;
    }
}
