package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

/** A charter buys display space for a staffed shop. The town owns all goods
 * and takes every sale first. Commissions accrue only against settled receipts. */
public final class Concessions {
    private record Lease(int issuer,String shop,String keeper,long end,long gross,long earned) {}
    record Report(String shop,long end,long gross,long earned) {}
    private Map<String,String> counters=new TreeMap<>();
    private Map<Integer,Lease> leases=new TreeMap<>();
    void restore() {
        counters=new TreeMap<>(counters);
        leases=new TreeMap<>(leases);
    }
    void audit(Exchange b) {
        require(counters.size()<=32 && leases.size()<=64,"Too many counters");
        Set<String> staffed=new HashSet<>();
        for(var e:leases.entrySet()) {
            Lease l=e.getValue();
            require(e.getKey()==l.issuer && b.firms.containsKey(l.issuer) && l.gross>=0 && l.earned==l.gross/20 &&
                    l.end>=7 && l.keeper.startsWith("n") && l.shop.matches("[a-z_]{1,32}"),"Invalid counter agreement");
            if(l.end>b.day) require(staffed.add(l.shop),"Counter already financed");
        }
    }
    private boolean open(Exchange b,String name) {
        return counters.containsKey(name) && leases.values().stream().noneMatch(l->l.shop.equals(name)&&l.end>b.day);
    }
    private static boolean eligible(Firm f) {
        return !f.failed && switch(f.kind) {
            case SHOP,WORKSHOP,FACTORY,TRADER,CORPORATION -> true;
            default -> false;
        };
    }
    void sign(Exchange b,Firm f,String name) {
        require(eligible(f) && b.free(f)>=6,"A trading or producing firm needs six uncommitted beads");
        Lease prior=leases.get(f.id);
        require((prior==null || prior.end<=b.day) && open(b,name),"Choose an unfinanced local counter");
        String keeper=counters.get(name);
        b.pay(f.key(),TOWN,4);
        b.pay(f.key(),keeper,2);
        f.fees=addExact(f.fees,4);
        f.wages=addExact(f.wages,2);
        leases.put(f.id,new Lease(f.id,name,keeper,addExact(b.day,7),0,0));
    }
    void staff(Exchange b,Map<String,String> current) {
        counters=new TreeMap<>(current);
        for(var f:b.firms.values()) {
            if(!eligible(f) || !CorporateControl.resident(b,f) || b.free(f)<12 || b.perils.unrest(b.day)) continue;
            Lease old=leases.get(f.id);
            if(old!=null && (old.end>b.day || old.earned<6)) continue;
            // A resident invests first in their own shop. Other directors can still bid by instruction.
            for(var shop:counters.entrySet()) if(shop.getValue().equals(CorporateControl.officer(b,f))&&open(b,shop.getKey())) {
                sign(b,f,shop.getKey());
                break;
            }
        }
    }
    public boolean expanded(Exchange b,String shop) {
        for(Lease l:leases.values()) if(l.shop.equals(shop) && l.end>b.day && !b.firms.get(l.issuer).failed &&
                l.keeper.equals(counters.get(shop))) return true;
        return false;
    }
    /** Called once at the common shop receipt, including bulk purchases.
     * The caller applies the returned debit to the selling treasury on commit. */
    public long sale(Exchange b,String keeper,long gross,long treasury) {
        if(gross<=0 || treasury<gross) return 0;
        for(Lease l:leases.values()) {
            if(!keeper.equals(l.keeper) || l.end<=b.day || !expanded(b,l.shop)) continue;
            long total=addExact(l.gross,gross);
            long commission=total/20-l.earned;
            String issuer=b.firm(l.issuer).key();
            long before=b.census();
            b.change(issuer,CASH,commission);
            Contracts.income(b,issuer,commission);
            leases.put(l.issuer,new Lease(l.issuer,l.shop,l.keeper,l.end,total,total/20));
            b.revision=incrementExact(b.revision);
            b.audit();
            require(addExact(before,commission)==b.census(),"Unbalanced counter sale");
            return commission;
        }
        return 0;
    }
    public boolean hasKeeper(String who) {
        return leases.values().stream().anyMatch(l->l.keeper.equals(who));
    }
    Report report(int id) {
        Lease l=leases.get(id);
        return l==null?null:new Report(l.shop,l.end,l.gross,l.earned);
    }
    List<String> available(Exchange b) { return counters.keySet().stream().filter(s->open(b,s)).toList(); }
    void describe(Exchange b,List<String> rows) {
        var free=counters.keySet().stream().filter(s->open(b,s)).toList();
        if(!free.isEmpty()) rows.add("Open counters · "+String.join(", ",free));
        for(Lease l:leases.values()) rows.add("№"+l.issuer+" · "+l.shop+" · "+l.earned+" on "+l.gross+
                (l.end<=b.day?" · expired":" · ends day "+l.end));
    }
}
