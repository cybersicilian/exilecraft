package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/**
 * A receiver can sell one performing security at a time for cash. Once
 * bought, the entire issuer risk leaves the estate. The sale itself never
 * debits, refinances or guarantees the issuer.
 */
final class EstateMarket {
    private EstateMarket() {}
    record Receipt(long day,Kind kind,long principal,long price,long promised) {}
    static boolean bond(Kind kind) {
        return kind==Kind.BOND || kind==Kind.SOVEREIGN || kind==Kind.CONVERTIBLE;
    }
    static Firm seller(Exchange b,Deal d) {
        if(!d.live() || !d.holder().startsWith("f")) return null;
        Firm f=b.firms.get(Integer.parseInt(d.holder().substring(1)));
        return f!=null && f.failed?f:null;
    }
    private static long gap(Exchange b,Firm f) {
        return max(0,b.estates.due(f.id)-b.cash(f.key()));
    }
    /** Three quarters of principal, rounded up. An indivisible claim cannot
     * be cut down to the size of the gap. Hold larger lots to maturity. */
    static long ask(Deal d) { return ceilDiv(3*d.face(),4L); }
    static boolean valid(Exchange b,Firm f,Deal d,long price) {
        return d.live() && d.end()>b.day && bond(d.kind()) && f.key().equals(d.holder()) &&
            price==ask(d) && price<=1_000_000 && price<=gap(b,f);
    }
    static void list(Exchange b) {
        if(b.deals.isEmpty()) return;
        // Pick the largest useful recovery and break ties in deed order.
        Map<Integer,Deal> best=new TreeMap<>();
        for(Deal d:b.deals.values()) {
            Firm f=seller(b,d);
            if(f==null) continue;
            b.resale.remove(d.id());
            if(valid(b,f,d,ask(d))) best.merge(f.id,d,(x,y)->ask(y)>ask(x)?y:x);
        }
        for(var d:best.values()) b.resale.put(d.id(),ask(d));
    }
    /** Do not sell a claim already covered by another payment. Rechecked on
     * the signing draft even if the old quote is still visible in a window. */
    static void check(Exchange b,Deal d,long price) {
        Firm f=seller(b,d);
        if(f!=null) require(valid(b,f,d,price),"The receiver no longer needs this sale");
    }
    static void record(Exchange b,Deal d,long price,String buyer) {
        Firm f=seller(b,d);
        if(f==null) return;
        f.transfer=new Receipt(b.day,d.kind(),d.face(),price,d.balance());
        b.entry(buyer,"Receiver #"+f.id+" · paid "+price+" for "+d.kind()+" #"+d.id()+
            ". "+d.balance()+" due day "+d.end()+". The debtor has not changed.");
        b.entry(f.key(),"Receiver · sold #"+d.id()+" for "+price+" to meet outstanding claims.");
    }
    static void audit(Exchange b,Firm f) {
        var r=f.transfer;
        if(r==null) return;
        require(f.failed && f.missed>0 && r.day>=0 && r.day<=b.day && bond(r.kind) &&
            r.principal>=1 && r.principal<=1_000_000_000_000L && r.price==ceilDiv(r.principal*3,4L) &&
            r.price<=1_000_000 && r.promised>r.principal && r.promised-r.principal<=1_000_000,
            "Invalid receiver sale");
    }
    /**
     * Screen new holdings against the same exposures as a fresh advance.
     * Banks require a cushion, a current income source and an unrelated
     * issuer. No standing promise to bid, even for a heavily marked-down lot.
     */
    static void invest(Exchange b) {
        if(b.resale.isEmpty() || b.perils.unrest(b.day)) return;
        List<Firm> buyers=Banking.lenders(b);
        Set<Integer> spent=new HashSet<>();
        for(int id:List.copyOf(b.resale.keySet())) {
            Deal d=b.deals.get(id);
            Firm estate=seller(b,d);
            if(estate==null || !valid(b,estate,d,b.resale.get(id))) continue;
            for(Firm buyer:buyers) {
                if(spent.contains(buyer.id) || buyer.missed>0 || buyer.id!=1 && !CorporateControl.resident(b,buyer) ||
                        buyer.association!=null && !Associations.mandate(buyer.association,d.kind())) continue;
                String owner=CorporateControl.officer(b,buyer);
                if(owner.equals(CorporateControl.officer(b,estate)) || owner.equals(Banking.control(b,d.writer())) ||
                        buyer.key().equals(d.writer())) continue;
                long price=b.resale.get(id);
                if(price>min(b.free(buyer),Banking.headroom(b,buyer))/4) continue;
                if(d.kind()==Kind.SOVEREIGN) {
                    if(b.cash(TOWN)<due(b,TOWN) || b.projects.barredUntil>b.day) continue;
                } else {
                    Firm issuer=b.firms.get(Integer.parseInt(d.writer().substring(1)));
                    if(issuer.failed || issuer.missed>0 || issuer.lastRun<0 || issuer.lastRun>b.day ||
                            b.day-issuer.lastRun>7 || issuer.earnings()<=issuer.paid ||
                            LabourMarket.unstaffed(b,issuer) || b.cash(d.writer())<due(b,d.writer()) ||
                            issuer.kind==Trade.TRADER && b.perils.active(b.day,Perils.Cause.FREIGHT)) continue;
                }
                boolean concentrated=b.deals.values().stream().anyMatch(other->other.debt() &&
                    other.holder().equals(buyer.key()) && Banking.control(b,other.writer()).equals(Banking.control(b,d.writer())));
                if(concentrated) continue;
                purchase(b,buyer.key(),d);
                spent.add(buyer.id);
                break;
            }
        }
    }
}
