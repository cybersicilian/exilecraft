package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** Private books retain parties. A public institutional receipt has only a day,
 * kind, side and outcome. It cannot name a customer, asset, price or order. */
final class BranchRecord {
    enum Result { SIGNED, EXERCISED, DELIVERED, REPAID, DEFAULT, CLAIM, DENIED, LAPSED, RETURNED, FIXED }
    record Entry(long day,Kind kind,boolean writer,Result result) {}
    static void record(Exchange b,Deal d,Result result) {
        if(!d.live() || b.invited.containsKey(d.id())) return;
        record(b,d.writer(),new Entry(b.day,d.kind(),true,result));
        record(b,d.holder(),new Entry(b.day,d.kind(),false,result));
    }
    private static void record(Exchange b,String party,Entry entry) {
        if(!party.startsWith("f")) return;
        Firm f=b.firms.get(Integer.parseInt(party.substring(1)));
        if(f==null) return;
        f.events.addFirst(entry);
        if(f.events.size()>5) f.events.removeLast();
    }

    /** The spirits own distinct shares. Their private investments can spend only
     * cash received from earlier distributions. No capital appears on a run. */
    static void council(Exchange b,Firm bank) {
        long debt=due(b,HOARD);
        boolean strained=b.cash(HOARD)<debt+6 || bank.missed>0 && b.day-bank.newsDay<7 ||
            b.perils.unrest(b.day) || b.danger>55;
        long ore=b.quotes.getOrDefault("ore",0L);
        long estimate=b.dispatches.estimate(b.day,ore,true,false);
        boolean prospect=b.firms.values().stream().anyMatch(f->!f.failed && f.kind==Trade.VENTURE &&
            b.best("c"+f.id,false,HOARD)!=null && b.best("c"+f.id,false,HOARD).price()<=estimate/2);
        bank.director=!strained && prospect?"Tithe":"Vellum";
        bank.reserve=bank.director.equals("Vellum")?6:2;
        if(b.orders.size()>=480 || b.deals.size()>=220) return;
        // Vellum lends to a solvent rival rather than a distressed branch, and
        // shuns even a good yield if the borrower's public default count rises.
        if(b.cash("Vellum")>=4) {
            Deal safe=Banking.savings(b,b.cash("Vellum")/2);
            if(safe!=null && !safe.writer().equals(HOARD) && !strained) take(b,"Vellum",safe);
        }
        if(strained || b.cash("Tithe")<2 || !prospect) return;
        for(Firm f:b.firms.values()) {
            if(f.failed || f.kind!=Trade.VENTURE) continue;
            String asset="c"+f.id;
            Order ask=b.best(asset,false,"");
            if(ask==null || ask.who().equals("Tithe") || ask.price()>b.cash("Tithe")/2 ||
                ask.price()>estimate/2 || b.get("Tithe",asset)>=3) continue;
            b.order("Tithe",asset,true,1,ask.price());
            break;
        }
    }
    static String voice(Firm bank) {
        if(bank.missed>0) return "Vellum · We honour all withdrawals in the order in which we can afford them.";
        return bank.director.equals("Tithe")
            ?"Tithe · Vellum counts the living. I prefer to count the insured."
            :"Vellum · Six crowns have fallen. Their debts are standing.";
    }
}
