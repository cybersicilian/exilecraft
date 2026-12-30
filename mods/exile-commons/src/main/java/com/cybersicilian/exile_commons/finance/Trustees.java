package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** A revocable instruction, not an assignment of the property to the bank.
 * The one-bead fee stays in segregated custody until an actual succession. */
final class Trustees {
    static final String TERMS="Reserve 1 vault bead. Name an heir separately. On succession the bank cancels open orders and unsigned offers. Signed debts and collateral pass together. Revoke for a full refund. If the bank cannot serve, ordinary inheritance applies and the bead returns.";
    private static final String ESCROW="escrow:probate";
    private Map<String,Integer> appointed=new TreeMap<>();
    void restore() { appointed=new TreeMap<>(appointed); }
    void audit(Exchange b) {
        require(b.cash(ESCROW)==appointed.size() && appointed.size()<=1024,"Unbalanced trustee fees");
        appointed.forEach((who,id)->{
            Firm bank=b.firms.get(id);
            require(individual(who) && bank!=null && bankKind(bank),"Unknown trustee");
        });
    }
    private static boolean individual(String who) { return who.startsWith("p") || who.startsWith("n"); }
    private static boolean bankKind(Firm bank) {
        return bank.kind==Trade.BANK || bank.kind==Trade.COOP || bank.kind==Trade.HOARD;
    }
    private static boolean accepts(Exchange b,Firm bank,String who) {
        return bankKind(bank) && !bank.failed && bank.missed==0 && !who.equals(bank.director)
            && !who.equals(CorporateControl.officer(b,bank)) && b.estates.due(bank.id)==0
            && Banking.liquid(b,bank)>0;
    }
    int selected(String who) { return appointed.getOrDefault(who,0); }
    List<Integer> candidates(Exchange b,String who) {
        if(!individual(who) || appointed.size()>=1024 || selected(who)!=0) return List.of();
        return b.firms.values().stream().filter(f->accepts(b,f,who))
            .sorted(Comparator.comparingLong((Firm f)->Banking.liquid(b,f)).reversed().thenComparingInt(f->f.id))
            .map(f->f.id).toList();
    }
    void appoint(Exchange b,String who,int id) {
        require(candidates(b,who).contains(id),"Select an independent, liquid bank or revoke the existing trustee");
        require(Remittances.free(b,who)>0,"Reserve 1 free bead after commitments");
        b.pay(who,ESCROW,1);
        appointed.put(who,id);
        b.entry(who,"Trustee #"+id+" · 1 bead held until succession");
    }
    void revoke(Exchange b,String who) {
        require(appointed.remove(who)!=null,"No trustee appointed");
        b.pay(ESCROW,who,1);
        b.entry(who,"Trustee released · 1 bead returned");
    }
    private static boolean unsigned(Exchange b,Deal d,String who) {
        return !d.live() && (who.equals(d.writer()) || who.equals(b.invited.get(d.id())));
    }
    void consider(MarketDay day,Exchange b,MarketDay.Resident p,int risk) {
        String who=p.id();
        var kin=day.households.partner(who);
        if(selected(who)!=0 || !who.startsWith("n") || day.shortage || risk>30 || kin==null ||
           !day.households.partners(who,kin) || Remittances.free(b,who)<3) return;
        if(b.orders.values().stream().noneMatch(o->who.equals(o.who())) &&
           b.deals.values().stream().noneMatch(d->unsigned(b,d,who))) return;
        var options=candidates(b,who);
        if(!options.isEmpty()) appoint(b,who,options.getFirst());
    }
    void protect(Exchange b,MarketDay day,MarketDay.Resident p,long needs) {
        int id=selected(p.id());
        if(id==0 || !p.id().startsWith("n")) return;
        if(p.fed() && day.purses.get(p.id())>=needs && accepts(b,b.firms.get(id),p.id())) return;
        revoke(b,p.id());
        b.change(p.id(),CASH,-1);
        day.purses.merge(p.id(),1L,Math::addExact);
    }
    void execute(Exchange b,String dead,String heir) {
        int id=selected(dead);
        if(id==0) return;
        var bank=b.firms.get(id);
        if(!accepts(b,bank,dead)) {
            revoke(b,dead);
            b.entry(heir,"Trustee #"+id+" unavailable · fee returned · open orders pass with the estate");
            return;
        }
        int released=0;
        for(Order order:List.copyOf(b.orders.values())) if(dead.equals(order.who())) {
            b.cancel(dead,order.id());
            released++;
        }
        for(Deal d:List.copyOf(b.deals.values())) if(unsigned(b,d,dead)) {
            if(b.invited.containsKey(d.id())) dueNotice(b,d,"withdrawn · collateral returned");
            finish(b,d);
            released++;
        }
        appointed.remove(dead);
        b.pay(ESCROW,bank.key(),1);
        income(b,bank.key(),1);
        bank.probate=Math.incrementExact(bank.probate);
        b.entry(heir,"Trustee #"+id+" · 1 bead paid · "+released+" instructions cancelled · signed obligations inherited");
    }
}
