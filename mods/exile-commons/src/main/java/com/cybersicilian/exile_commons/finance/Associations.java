package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.MarketDay.*;

/** Two independent subscriptions to one new primary issue. The charter records
 * the founding institution. Each share, vote and dividend stays with its owner. */
final class Associations {
    enum Charter {
        FAMILY(Trade.BANK,"Family Bank"), GUILD(Trade.COOP,"Craft Mutual"), ORDER(Trade.COOP,"Order of the Last Garnet"),
        CROWN(Trade.BANK,"Royal Bank of Last Resort");
        final Trade kind;
        final String title;
        Charter(Trade kind,String title) { this.kind=kind; this.title=title; }
    }
    private static final Set<String> crafts=Set.of("smith","smelter","weaver","carpenter","miner","baker","armorer","weaponsmith","tailor");
    private Associations() {}
    private static Charter shared(MarketDay m,Resident lead,Resident member) {
        String trade=lead.trade();
        if(m.households.partners(lead.id(),member.id()) && Set.of("trader","merchant").contains(trade)) return Charter.FAMILY;
        if(lead.regard()<=0 || member.regard()<=0) return null;
        if(trade.equals(member.trade()) && crafts.contains(trade)) return Charter.GUILD;
        if(m.shrine && trade.equals("cleric") && member.trade().equals("cleric")) return Charter.ORDER;
        return null;
    }
    static boolean mandate(Charter charter,Kind kind) {
        if(charter==null) return true;
        return switch(charter) {
            case FAMILY -> true;
            case CROWN -> kind==Kind.BOND;
            case ORDER -> kind==Kind.SOVEREIGN;
            case GUILD -> kind!=Kind.SOVEREIGN;
        };
    }
    static Set<String> organize(Exchange b,MarketDay m,List<Resident> candidates) {
        if(candidates.size()<2 || b.perils.unrest(b.day) || b.firms.size()>=32 ||
            b.orders.size()>=480 || b.deals.size()>=220) return Set.of();
        var demand=b.deals.values().stream().filter(d->!d.live() && d.debt() && d.kind()!=Kind.SAVINGS &&
            d.end()>b.day+1 && d.face()>=2 && d.face()<=10 && d.fee()<=d.face()/2).toList();
        if(demand.isEmpty()) return Set.of();
        var willing=candidates.stream().filter(p->p.mood()>=55 && p.regard()>=0 && m.budget(p)>=8 &&
            b.firms.values().stream().noneMatch(f->!f.failed && p.id().equals(f.director))).toList();
        for(var lead:willing) {
            if(m.budget(lead)<17) continue;
            for(var member:willing) {
                if(member.id().equals(lead.id())) continue;
                Charter charter=shared(m,lead,member);
                if(charter==null || b.firms.values().stream().anyMatch(f->!f.failed && f.association==charter)) continue;
                if(demand.stream().noneMatch(d->mandate(charter,d.kind()) && !d.writer().equals(lead.id()) &&
                    !d.writer().equals(member.id()) && b.firms.values().stream().noneMatch(f->!f.failed &&
                        isBank(b,f.key()) && Banking.accepts(b,f,d)))) continue;
                // Rehearse both signatures against a detached book. A rejected borrower
                // cannot lure the household into an otherwise unwanted subscription.
                Exchange trial=b.draft();
                Firm desk=subscribe(trial,lead,member,charter);
                if(demand.stream().noneMatch(d->Banking.accepts(trial,desk,d))) return Set.of();
                subscribe(b,lead,member,charter);
                m.purses.merge(lead.id(),-17L,Math::addExact);
                m.purses.merge(member.id(),-8L,Math::addExact);
                return Set.of(lead.id(),member.id());
            }
        }
        return Set.of();
    }
    /** The local treasury is the subscriber, never the realm simulation's
     * aggregate treasury. One founding per town, even after a failure. */
    static void charter(Exchange b,MarketDay m,List<Resident> candidates) {
        if(!m.crownSeat || m.shortage || candidates.isEmpty() || b.perils.unrest(b.day) ||
                b.perils.pressure(b.day) || b.projects.barredUntil>b.day || b.firms.size()>=32 ||
                b.orders.size()>=480 || b.deals.size()>=220 || due(b,TOWN)>0 ||
                b.firms.values().stream().anyMatch(f->f.association==Charter.CROWN)) return;
        long payroll=0;
        for(Resident worker:m.people) payroll=Math.addExact(payroll,Math.clamp(worker.wage(),1,10));
        if(b.cash(TOWN)<21+Math.max(100,7*payroll)) return;
        // Existing desks have already had their turn. A desk still able
        // to serve this application tomorrow makes a new charter redundant.
        var lenders=Banking.lenders(b);
        for(Deal d:b.deals.values()) {
            if(d.kind()!=Kind.BOND || d.live() || d.end()<=b.day+1 || d.opened()>=b.day ||
                    d.face()<2 || d.face()>9 || d.fee()>d.face()/2 ||
                    lenders.stream().anyMatch(f->Banking.accepts(b,f,d))) continue;
            Firm employer=b.firms.get(Integer.parseInt(d.writer().substring(1)));
            String good=InstitutionalOrders.input(employer.kind);
            if(good.isEmpty() || b.get(TOWN,good)==0 || employer.earnings()<=0 ||
                    employer.lastRun<0 || b.day-employer.lastRun>7) continue;
            long cost=m.lots.ask(good),sale=m.lots.bid(Founders.output(employer.kind));
            long wage=m.wage(employer,MarketDay.worker(employer,candidates));
            long shift=cost+wage+1,available=Banking.liquid(b,employer);
            if(wage==0 || cost<=0 || sale<shift+d.fee() || sale>b.cash(TOWN)-21 ||
                    available>=shift || available+d.face()<shift ||
                    employer.kind==Trade.VENTURE || employer.kind==Trade.TRADER) continue;
            int counter=Banking.counter(b,TOWN).id;
            Exchange draft=b.draft();
            Firm proposed=grant(draft,counter);
            if(!Banking.accepts(draft,proposed,d)) continue;
            // Include the new debt reserve before deciding this loan can cover a shift.
            take(draft,proposed.key(),draft.deals.get(d.id()));
            if(Banking.liquid(draft,draft.firm(employer.id))<shift) continue;
            Firm bank=grant(b,counter);
            take(b,bank.key(),d);
            b.entry(employer.key(),"Crown loan · "+d.face()+" for supplies and wages · "+d.balance()+" due day "+d.end());
            return;
        }
    }
    private static Firm grant(Exchange b,int counter) {
        Firm bank=b.firm(b.found(TOWN,Trade.BANK,10,counter));
        bank.association=Charter.CROWN;
        return bank;
    }
    private static Firm subscribe(Exchange b,Resident lead,Resident member,Charter charter) {
        b.change(lead.id(),CASH,17);
        b.change(member.id(),CASH,8);
        int desk=Banking.counter(b,lead.id()).id;
        int id=b.found(lead.id(),charter.kind,8,desk);
        b.order(member.id(),"c"+id,true,1,8,desk);
        Firm firm=b.firm(id);
        firm.association=charter;
        return firm;
    }
}
