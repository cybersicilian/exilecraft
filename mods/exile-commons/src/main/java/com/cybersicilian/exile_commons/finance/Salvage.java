package com.cybersicilian.exile_commons.finance;

import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;

import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static java.lang.Math.*;

/** One salvage writ buys three newly recovered units after the guild's cut.
 * The signed deal is the sole mandate. No pre-existing stock can prove a find. */
final class Salvage {
    private Salvage() {}
    static final int LOT=3;
    static boolean ore(Deal d) { return d.kind()==Kind.WRIT && d.asset().equals("ore"); }
    static Deal signed(Exchange b,String venture) {
        for(Deal d:b.deals.values()) if(ore(d) && d.holder().equals(venture)) return d;
        return null;
    }
    static boolean independent(Exchange b,Firm crew,String patron) {
        if(crew.key().equals(patron) || CorporateControl.officer(b,crew).equals(Banking.control(b,patron))) return false;
        if(!patron.startsWith("f")) return true;
        var other=b.firms.get(Integer.parseInt(patron.substring(1)));
        return other!=null && !other.failed;
    }
    static String terms(long award,long fee) {
        return "Lock "+amount(award)+". The venture pays "+amount(fee)+" on signing. Next staffed trip before expiry supplies "+
            LOT+" fresh ore after guild claims. Crew bonus "+amount(award/4)+". Venture keeps "+amount((award-award/4-fee))+
            " before shift costs. Loss or no trip refunds the bounty. The fee stays with the patron.";
    }
    static boolean commission(Exchange b,Firm forge,LocalLots lots) {
        if(forge.kind!=Trade.FACTORY || b.get(forge.key(),"ore")>0 || b.get(TOWN,"ore")>0 ||
                !b.quotes.containsKey("ore") || b.danger>65 || b.deals.values().stream().anyMatch(d->
                forge.key().equals(d.writer()) && ore(d) || forge.key().equals(d.holder()) &&
                d.asset().equals("ore") && (d.kind()==Kind.FORWARD || d.kind()==Kind.FUTURE))) return false;
        long each=min(lots.ask("ore"),lots.bid("ingots")-4);
        if(each<3 || each>1_000_000/LOT || Banking.liquid(b,forge)<each*LOT+6) return false;
        for(Firm crew:b.firms.values()) if(crew.kind==Trade.VENTURE && !crew.failed &&
                independent(b,crew,forge.key()) && !b.writs.busy(crew.key()) && signed(b,crew.key())==null) {
            offer(b,forge.key(),Kind.WRIT,"ore",1,each*LOT,1,4);
            return true;
        }
        return false;
    }
    /** Decide only after a fed crew has bought supplies and before drawing risk.
     * Compare the value of a buyer against real remaining local bids. */
    static Deal choose(Exchange b,Firm crew,LocalLots lots,long cost) {
        String who=crew.key();
        Deal live=signed(b,who);
        if(live!=null) return live.end()>b.day?live:null;
        if(!CorporateControl.resident(b,crew) || crew.missed>0 || b.danger>=80) return null;
        long paid=0,stock=b.get(TOWN,"ore"),budget=max(0,b.cash(TOWN)-due(b,TOWN));
        for(int i=0;i<LOT;i++) {
            long price=lots.unit("ore",stock+i,false);
            if(price<=0 || price>budget-paid) break;
            paid+=price;
        }
        long best=0,cash=min(Banking.liquid(b,crew),b.free(crew));
        Deal pick=null;
        for(Deal d:b.deals.values()) {
            if(!ore(d) || d.live() || d.end()<=b.day || !independent(b,crew,d.writer()) || cash<d.fee()) continue;
            long advantage=(d.face()-d.face()/4-max(paid,cost))*(100-b.danger)-100*d.fee();
            if(advantage>best) { pick=d; best=advantage; }
        }
        if(pick==null) return null;
        take(b,who,pick);
        return b.deals.get(pick.id());
    }
    static void close(Exchange b,Deal d,Firm crew,String worker,long fresh) {
        if(d==null) return;
        require(ore(d) && d.holder().equals(crew.key()) && d.equals(b.deals.get(d.id())) &&
                d.end()>b.day && crew.lastRun==b.day && worker.equals(crew.clerk),"Expired or unrelated ore writ");
        boolean delivered=fresh>=LOT;
        long award=delivered?d.face():0,bonus=award/4;
        if(delivered) {
            b.send(crew.key(),d.writer(),"ore",LOT);
            b.pay(lock(d.id()),crew.key(),award);
            income(b,crew.key(),award);
            b.pay(crew.key(),worker,bonus);
            crew.wages=addExact(crew.wages,bonus);
            if(d.writer().startsWith("f")) {
                var buyer=b.firms.get(Integer.parseInt(d.writer().substring(1)));
                buyer.inputs=addExact(buyer.inputs,award);
            }
            crew.report(News.WRIT,b.day);
        }
        String receipt="Ore writ #"+d.id()+(delivered?" · 3 ore delivered · award "+award+" · crew bonus "+bonus:
            " · no recovery · bounty returned. The guild disputes ownership of the teeth.");
        b.entry(crew.key(),receipt);
        b.entry(d.writer(),receipt);
        b.writs.record(crew.key(),new Expeditions.Return(delivered?Expeditions.Outcome.ASSAY:Expeditions.Outcome.LOST,
            b.day,award,bonus,0,d.fee()));
        BranchRecord.record(b,d,delivered?BranchRecord.Result.DELIVERED:BranchRecord.Result.LAPSED);
        finish(b,d);
    }
}
