package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.MarketDay.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** Every candidate transaction refers to a real order or an advertised debt.
 * No fills at marks, no approach to an unknown town, no new counterparties. */
record Placements(Exchange b,MarketDay market,Conditions conditions,Firm desk,Resident clerk,long wage,long stake) {
    boolean fill(DeskStaff.Role role,List<Resident> hands) {
        if(role==DeskStaff.Role.BANKER) return finance();
        if(desk.association!=null || b.intelligence.exposed(b,desk.key())) return false;
        if(role==DeskStaff.Role.EDITOR) return stake>=1 && b.dispatches.publish(b,desk,wage,conditions.roads());
        if(role==DeskStaff.Role.BROKER) return cross();
        if(b.perils.unrest(b.day)) return false;
        return role==DeskStaff.Role.UNDERWRITER?subscribe(hands):analyse();
    }
    private boolean independent(String who) {
        String owner=Banking.control(b,who);
        return !who.equals(desk.key()) && !owner.equals(CorporateControl.officer(b,desk)) &&
            !owner.equals(clerk.id()) && !owner.equals(desk.key());
    }
    private boolean finance() {
        for(Deal d:Banking.requests(b)) {
            if(d.face()>stake || d.fee()<=wage || !independent(d.writer()) || !Banking.accepts(b,desk,d)) continue;
            boolean repeats=b.deals.values().stream().anyMatch(other->other.holder().equals(desk.key()) &&
                other.debt() && Banking.control(b,other.writer()).equals(Banking.control(b,d.writer())));
            if(repeats) continue;
            Banking.fund(b,desk,d);
            return true;
        }
        return false;
    }
    private boolean open(Firm issuer) {
        return !issuer.failed && issuer.missed==0 && issuer!=desk && independent(issuer.key()) &&
            !Founders.output(issuer.kind).isEmpty() && !b.writs.busy(issuer.key());
    }
    /** A desk will front the missing working capital for one productive lot.
     * Count both the remaining labour pool and the market's ability to buy.
     * The first outside buyer is not guaranteed a job, a sale or a dividend. */
    private boolean subscribe(List<Resident> hands) {
        if(hands.size()<2) return false;
        for(Firm issuer:b.firms.values()) {
            if(!open(issuer) || issuer.kind==Trade.TRADER && conditions.roads()==0 ||
                issuer.kind==Trade.VENTURE && b.danger>min(35,10+market.households.risk(clerk))) continue;
            String asset="c"+issuer.id;
            Order ask=b.best(asset,false,"");
            if(ask==null || !ask.who().equals(issuer.key()) || ask.price()>stake ||
                b.owners(asset).containsKey(desk.key())) continue;
            String input=InstitutionalOrders.input(issuer.kind);
            String output=Founders.output(issuer.kind);
            if(!b.quotes.containsKey(input) || !b.quotes.containsKey(output)) continue;
            long price=market.lots.ask(input),sale=market.lots.bid(output);
            if(price<=0 || sale<=0 || sale>b.cash(TOWN)-due(b,TOWN)) continue;
            boolean stored=b.get(issuer.key(),input)>0;
            if(!stored && b.get(TOWN,input)<1) continue;
            var crew=hands.stream().filter(p->!p.id().equals(clerk.id())).toList();
            long payroll=market.wage(issuer,MarketDay.worker(issuer,crew));
            boolean venture=issuer.kind==Trade.VENTURE;
            long costs=price+payroll+(venture?2:1);
            long gap=costs-(stored?price:0)-Banking.liquid(b,issuer);
            if(gap<=0) continue;
            long lots=ceilDiv(gap,ask.price());
            if(lots>min(2,ask.units()) || lots>stake/ask.price()) continue;
            long proceeds=venture?4*sale*(100-b.danger)/100:sale;
            long margin=proceeds-costs-ceilDiv(proceeds,10);
            // Discount expected profit. Require backing from real subscriptions
            // and at least a wage's worth of expected proceeds per new share.
            if(margin<=wage || b.cash(issuer.key())-due(b,issuer.key())+margin/2 <
                    ask.price()*b.issued(asset)) continue;
            b.order(desk.key(),asset,true,lots,ask.price(),ask.venue());
            b.entry(issuer.key(),"Underwritten by desk #"+desk.id+" · "+lots*ask.price()+
                " paid for "+lots+" new shares. The ink is dry. The expedition may yet get wet.");
            return true;
        }
        return false;
    }
    /** A secondary purchase changes the owner only. Avoid valuations based
     * on the outstanding asking price, or on a projected sale of inventory. */
    private boolean analyse() {
        for(Firm issuer:b.firms.values()) {
            if(!open(issuer) || issuer.lastRun<0 || issuer.lastRun>b.day || b.day-issuer.lastRun>7 ||
                issuer.earnings()<=issuer.paid || LabourMarket.unstaffed(b,issuer)) continue;
            String asset="c"+issuer.id;
            Order ask=b.best(asset,false,"");
            if(ask==null || ask.who().equals(issuer.key()) || ask.price()>stake ||
                !independent(ask.who()) || b.owners(asset).containsKey(desk.key())) continue;
            long backing=b.free(issuer);
            long value=(backing+min(backing,issuer.earnings()-issuer.paid)/2)/max(1,b.issued(asset));
            if(value<=ask.price()+wage) continue;
            b.order(desk.key(),asset,true,1,ask.price(),ask.venue());
            b.entry(desk.key(),"Analyst · "+asset+" estimated "+value+" on filed surplus. No buyer owes us that price.");
            return true;
        }
        return false;
    }
    /** Directed orders can cross between venues. Pay the posted fee and the
     * clerk. Require both best prices, no prior inventory and unrelated sides. */
    private boolean cross() {
        if(b.orders.size()<2) return false;
        var bids=new TreeMap<String,Order>();
        var asks=new TreeMap<String,Order>();
        for(Order o:b.orders.values()) (o.bid()?bids:asks).merge(o.asset(),o,
            (l,r)->Venues.priority(o.bid()).compare(l,r)<=0?l:r);
        for(Order ask:asks.values()) {
            String asset=ask.asset();
            Order bid=bids.get(asset);
            if(bid==null || bid.venue()==ask.venue() || ask.price()>stake || bid.price()<=ask.price()+wage ||
                !independent(ask.who()) || !independent(bid.who()) ||
                Banking.control(b,ask.who()).equals(Banking.control(b,bid.who()))) continue;
            Firm issuer=b.firms.get(Integer.parseInt(asset.substring(1)));
            if(issuer.failed || !independent(issuer.key()) || b.owners(asset).containsKey(desk.key())) continue;
            long fee=Venues.fee(b,bid,desk.key(),false,1);
            long spread=bid.price()-ask.price();
            if(spread<=fee+wage) continue;
            b.order(desk.key(),asset,true,1,ask.price(),ask.venue());
            b.order(desk.key(),asset,false,1,bid.price(),bid.venue());
            // Venues booked the commission as an expense already.
            income(b,desk.key(),spread);
            b.entry(desk.key(),"Crossed "+asset+" · spread "+spread+" less "+fee+" commission and "+wage+" wages.");
            return true;
        }
        return false;
    }
}
