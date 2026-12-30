package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** A resident files a change of address to collect free balances elsewhere.
 * Letters carry no money. Only a paired close can debit and credit the two vaults. */
public final class Remittances {
    private record Notice(UUID destination,long sent,long arrives,boolean express) {}
    private Map<String,Notice> letters=new TreeMap<>();
    void restore() { letters=new TreeMap<>(letters); }
    void expire(long day) { letters.values().removeIf(n->day>n.arrives+7); }
    void revoke(String who) { letters.remove(who); }
    void audit(Exchange b) {
        require(letters.size()<=256,"Too many forwarding addresses");
        for(var e:letters.entrySet()) {
            var n=e.getValue();
            require(e.getKey().startsWith("n") && n.destination!=null && n.sent>=0 && n.sent<=b.day &&
                n.arrives>n.sent && n.arrives-n.sent<=120,"Invalid forwarding notice");
        }
    }
    static long free(Exchange b,String who) {
        if(b.projects.mandates.containsKey(who) || b.deals.values().stream().anyMatch(d->
            who.equals(d.holder()) && (d.kind()==Kind.SHORT || d.kind()==Kind.FUTURE))) return 0;
        return max(0,b.cash(who)-due(b,who));
    }
    private static boolean funded(Exchange b,Firm f) {
        return !f.failed && f.missed==0 && isBank(b,f.key()) && Banking.liquid(b,f)>0;
    }
    // Source and destination resident sets come only from the local settlement registry.
    public static Correspondents.Pair route(UUID source,Exchange from,Set<UUID> former,UUID destination,
            Exchange to,Set<UUID> current,int travel,boolean open) {
        if(!open || source.equals(destination) || from==to || from.day!=to.day || from.day<0 || travel<1) return null;
        var eligible=new ArrayList<String>();
        for(UUID id:current) if(!former.contains(id) && from.cash("n"+id)>1) eligible.add("n"+id);
        if(eligible.isEmpty()) return null;
        Collections.sort(eligible);
        var primary=from.firms.get(1);
        boolean express=funded(from,primary) && funded(to,to.firms.get(1));
        long delay=express?1:2L*travel;
        if(delay>120 && from.remittances.letters.isEmpty()) return null;
        Firm bank=express?primary:from.firms.values().stream().filter(f->funded(from,f))
            .max(Comparator.comparingLong(f->Banking.liquid(from,f))).orElse(null);
        if(bank==null || to.firms.values().stream().noneMatch(f->funded(to,f))) return null;
        Exchange a=null,b=null;
        long delivered=0;
        int actions=0;
        for(String who:eligible) {
            long cash=free(from,who);
            if(cash<2) continue;
            Notice old=from.remittances.letters.get(who);
            if(old!=null && (!old.destination.equals(destination) || from.day<old.arrives || old.express && !express)) continue;
            if(old==null && (delay>120 || from.remittances.letters.size()+actions>=256)) continue;
            if(a==null) a=from.draft();
            if(old==null) {
                a.remittances.letters.put(who,new Notice(destination,a.day,addExact(a.day,delay),express));
            } else {
                if(b==null) b=to.draft();
                a.remittances.letters.remove(who);
                a.pay(who,bank.key(),1);
                income(a,bank.key(),1);
                var desk=a.firm(bank.id);
                desk.postage=incrementExact(desk.postage);
                a.change(who,CASH,1-cash);
                b.change(who,CASH,cash-1);
                delivered=addExact(delivered,cash-1);
            }
            if(++actions==16) break;
        }
        if(a==null) return null;
        a.revision=incrementExact(a.revision);
        a.audit();
        if(b==null) b=to;
        else { b.revision=incrementExact(b.revision); b.audit(); }
        require(addExact(from.census(),to.census())==addExact(a.census(),b.census()),"Unbalanced household remittance");
        return new Correspondents.Pair(a,b,delivered,0);
    }
}
