package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

/** One layer of delegated management. An election changes signing authority,
 * never the ownership of a subsidiary's stores, wage fund or debts. */
final class CorporateControl {
    private CorporateControl() {}

    static Firm parent(Exchange b,Firm f) {
        if(!f.director.startsWith("f")) return null;
        Firm office=b.firms.get(Integer.parseInt(f.director.substring(1)));
        return office!=null && office.kind==Trade.CORPORATION && !office.failed?office:null;
    }
    static String officer(Exchange b,Firm f) {
        Firm office=parent(b,f);
        return office==null?f.director:office.director;
    }
    static boolean resident(Exchange b,Firm f) {
        return officer(b,f).startsWith("n");
    }
    static boolean eligible(Firm f) {
        return !f.failed && f.kind!=Trade.HOARD && f.kind!=Trade.CORPORATION;
    }
    /** New signatories must renew discretionary instructions, including
     * those left with a controlled desk. Signed loans remain enforceable. */
    static void revoke(Exchange b,Firm f) {
        b.branches.revoke(f.id);
        f.hire=null; f.staff=null;
        if(f.kind==Trade.CORPORATION) for(Firm child:b.firms.values()) {
            if(!child.director.equals(f.key())) continue;
            b.branches.revoke(child.id);
            child.hire=null; child.staff=null;
        }
    }

    private static boolean active(Exchange b,Firm target) {
        if(target.lastRun>=0 && target.lastRun<=b.day && b.day-target.lastRun<=7) return true;
        // Banks have no workshop shifts. A borrower actually servicing a
        // loan is stronger evidence of a functioning desk than an offer.
        return target.kind==Trade.BANK && target.events.stream().anyMatch(e->
            !e.writer() && e.result()==BranchRecord.Result.REPAID && e.day()<=b.day && b.day-e.day()<=7);
    }
    private record Bid(Firm target,Order ask,long units,long surplus) {}

    /** Price one controlling block at the front of the local book. Issuance
     * enlarges the voting denominator. A resale leaves it unchanged. */
    private static Bid value(Exchange b,Firm buyer,Firm target,long budget) {
        if(!eligible(target) || target.missed>0 || target.earnings()<=0 ||
                officer(b,target).equals(buyer.director) || !active(b,target)) return null;
        String asset="c"+target.id;
        Order ask=b.best(asset,false,"");
        if(ask==null || Banking.control(b,ask.who()).equals(buyer.director)) return null;
        boolean issue=ask.who().equals(target.key());
        long votes=b.issued(asset),held=b.owners(asset).getOrDefault(buyer.key(),0L);
        long need=issue?votes-2*held+1:votes/2-held+1;
        if(need<=0 || need>ask.units() || ask.price()>budget/need) return null;
        // One additional turn of recorded profit at most. No assumed resale
        // of inventory and no access to the town's or a director's purse.
        long backing=b.free(target)+min(target.earnings(),b.cash(target.key()));
        long surplus=backing-ask.price()*votes;
        return surplus>0?new Bid(target,ask,need,surplus):null;
    }

    static void invest(Exchange b) {
        if(b.orders.size()>=490 || b.perils.unrest(b.day)) return;
        for(Firm buyer:b.firms.values()) {
            if(buyer.failed || buyer.kind!=Trade.CORPORATION || buyer.missed!=0 ||
                    !resident(b,buyer)) continue;
            long budget=b.free(buyer)/2;
            if(budget==0) continue;
            Bid best=null;
            for(Firm target:b.firms.values()) {
                Bid bid=value(b,buyer,target,budget);
                if(bid!=null && (best==null || bid.surplus>best.surplus)) best=bid;
            }
            if(best==null) continue;
            b.order(buyer.key(),best.ask.asset(),true,best.units,best.ask.price());
            b.elect(buyer.key(),best.target,buyer.key());
        }
    }
}
