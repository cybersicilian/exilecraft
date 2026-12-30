package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Exchange.Trade.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static java.lang.Math.*;

/** A resident can walk away. Score only opportunities visible at this counter.
 * The founder pays two shares and the filing fee from the household risk budget. */
final class Founders {
    private Founders() {}
    private record Plan(Trade kind,int score,long price) {}
    static String output(Trade kind) {
        return switch(kind) {
            case VENTURE -> "ore";
            case WORKSHOP -> "furniture";
            case FACTORY -> "ingots";
            case SHOP,TRADER -> "meals";
            default -> "";
        };
    }
    static int skill(Trade kind,String job) {
        return switch(job) {
            case "miner","hunter","guard" -> kind==VENTURE?9:0;
            case "smith","smelter" -> kind==FACTORY?9:0;
            case "woodcutter","carpenter","weaver" -> kind==WORKSHOP?9:0;
            case "farmer","baker","cook" -> kind==SHOP?9:0;
            case "merchant","trader" -> kind==TRADER || kind==BROKER?9:0;
            default -> 0;
        };
    }
    static void consider(Exchange b,MarketDay m,MarketDay.Resident p,MarketDay.Conditions c,int risk) {
        if(c.shut() || p.mood()<45) return;
        var plans=new ArrayList<Plan>();
        Map<Trade,Integer> peers=new EnumMap<>(Trade.class);
        int investible=0,profitable=0;
        for(Firm f:b.firms.values()) if(!f.failed) {
            peers.merge(f.kind,1,Integer::sum);
            if(f.id==1 || f.missed>0 || b.best("c"+f.id,false,p.id())==null) continue;
            if(f.kind==FUND || f.kind==INDEX || f.kind==CORPORATION) continue;
            investible++;
            if(f.earnings()>0) profitable++;
        }
        for(Trade kind:List.of(SHOP,WORKSHOP,FACTORY,TRADER,VENTURE)) {
            if(kind==VENTURE && (m.shortage || risk+40<b.danger) || kind==TRADER && c.roads()==0) continue;
            String input=InstitutionalOrders.input(kind);
            long cost=m.lots.ask(input);
            long sale=m.lots.bid(output(kind));
            if(cost<=0 || sale<=0 || b.get(TOWN,input)<1 || b.cash(TOWN)<sale) continue;
            long proceeds=kind==VENTURE?sale*4*(100-b.danger)/100:sale;
            long charges=cost+clamp(p.wage(),1,10)+(kind==VENTURE?2:1);
            if(proceeds<=charges) continue;
            int skill=skill(kind,p.trade());
            if(peers.containsKey(kind) && (skill==0 || b.get(TOWN,input)<4 || peers.get(kind)>=2)) continue;
            plans.add(new Plan(kind,4+skill+(int)min(6,proceeds-charges)-10*peers.getOrDefault(kind,0),2));
        }
        // An advertised issue, never a private counteroffer or a mirror of another town.
        boolean seeking=b.deals.values().stream().anyMatch(d->!d.live() && d.debt() && d.kind()!=Kind.SAVINGS &&
            d.end()>b.day && d.face()<=10 && !d.writer().equals(p.id()));
        if(seeking && !b.perils.unrest(b.day)) {
            Trade lender=p.regard()>0 && risk<24?COOP:Trade.BANK;
            plans.add(new Plan(lender,16-6*peers.getOrDefault(lender,0),12));
        }
        if(b.danger>=35 && peers.containsKey(VENTURE) && risk>=20 && !peers.containsKey(INSURER))
            plans.add(new Plan(INSURER,12,6));
        if(investible>0 && !peers.containsKey(INDEX) && !peers.containsKey(FUND))
            plans.add(new Plan(profitable>0 && risk>25?FUND:INDEX,7,2));
        if(investible>=2 && profitable>0 && !peers.containsKey(FUND)) plans.add(new Plan(FUND,8,5));
        if(investible>=2 && profitable>=2 && risk>=24 && skill(TRADER,p.trade())>0 &&
                !peers.containsKey(CORPORATION) && !b.perils.unrest(b.day))
            plans.add(new Plan(CORPORATION,17,18));
        if(b.orders.size()>=8 && !peers.containsKey(BROKER)) plans.add(new Plan(BROKER,6+skill(BROKER,p.trade()),5));
        if(b.tape.size()>=12 && !peers.containsKey(EXCHANGE)) plans.add(new Plan(EXCHANGE,6,4));
        plans.stream().filter(plan->plan.score>0 && 2*plan.price+1<=b.cash(p.id()))
            .max(Comparator.comparingInt(Plan::score)).ifPresent(plan->
                b.found(p.id(),plan.kind,plan.price,Banking.counter(b,p.id()).id));
    }
}
