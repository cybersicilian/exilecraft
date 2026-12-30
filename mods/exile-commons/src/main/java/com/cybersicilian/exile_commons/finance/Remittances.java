package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** A resident files a change of address to collect free balances elsewhere.
 * Letters carry no money. Only a paired close can debit and credit the two vaults. */
public final class Remittances {
    private record Notice(UUID destination,long sent,long arrives,boolean express,PostalNetwork.Route path) {}
    record Request(String sender,PostalNetwork.Route path,long sent,long amount) {}
    Map<String,Request> asks=new TreeMap<>();
    private Map<String,Notice> letters=new TreeMap<>();
    void restore() { asks=new TreeMap<>(asks); letters=new TreeMap<>(letters); }
    void expire(long day) { asks.values().removeIf(n->day>n.sent+n.path.days()+7); letters.values().removeIf(n->day>n.arrives+7); }
    void revoke(String who) {
        letters.remove(who);
        asks.remove(who);
        asks.values().removeIf(n->n.sender.equals(who));
    }
    void audit(Exchange b) {
        require(asks.size()<=128,"Too many requests for support");
        for(var e:asks.entrySet()) {
            var r=e.getValue();
            require(e.getKey().startsWith("n") && r.sender.startsWith("n") && !e.getKey().equals(r.sender)
                && r.sent>=0 && r.sent<=b.day && r.amount>0 && r.path.valid(),"Invalid support letter");
        }
        require(letters.size()<=256,"Too many forwarding addresses");
        for(var e:letters.entrySet()) {
            var n=e.getValue();
            require(e.getKey().startsWith("n") && n.destination!=null && n.sent>=0 && n.sent<=b.day &&
                (n.path==null || n.path.valid() && n.path.end().equals(n.destination) && n.path.days()==n.arrives-n.sent) &&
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
    static Firm counter(Exchange b) {
        if(funded(b,b.firms.get(1))) return b.firms.get(1);
        return b.firms.values().stream().filter(f->funded(b,f))
            .max(Comparator.comparingLong(f->Banking.liquid(b,f))).orElse(null);
    }
    static void postage(Exchange b,String who,int id) {
        var desk=b.firm(id);
        b.pay(who,desk.key(),1);
        income(b,desk.key(),1);
        desk.postage=incrementExact(desk.postage);
    }
    // Source and destination resident sets come only from the local settlement registry.
    public static Correspondents.Pair route(UUID source,Exchange from,Set<UUID> former,UUID destination,
            Exchange to,Set<UUID> current,int travel,boolean open) {
        if(!open || source.equals(destination) || from==to || from.day!=to.day || from.day<0 || travel<1) return null;
        var eligible=new TreeSet<String>();
        for(UUID id:current) if(!former.contains(id) && from.cash("n"+id)>1) eligible.add("n"+id);
        boolean express=funded(from,from.firms.get(1)) && funded(to,to.firms.get(1));
        return forward(from,to,eligible,new PostalNetwork.Route(List.of(source,destination),express?1:2L*travel));
    }
    static Correspondents.Pair forward(Exchange from,Exchange to,Set<String> eligible,PostalNetwork.Route path) {
        if(!path.valid() || from.day!=to.day || from==to || from.day<0) return null;
        UUID destination=path.end();
        long delay=path.days();
        boolean express=delay==1;
        Firm bank=counter(from);
        if(bank==null || counter(to)==null) return null;
        Exchange a=null,b=null;
        long delivered=0;
        int actions=0;
        for(String who:eligible) {
            long cash=free(from,who);
            if(cash<2) continue;
            Notice old=from.remittances.letters.get(who);
            if(old!=null && (!old.destination.equals(destination) || old.path!=null && !old.path.equals(path)
                    || old.path==null && (path.stops().size()!=2 || old.express && !express))) old=null;
            if(old!=null && from.day<old.arrives) continue;
            if(old!=null && from.day>old.arrives+7) old=null;
            if(old==null && (delay>120 || from.remittances.letters.size()+actions>=256)) continue;
            if(a==null) a=from.draft();
            if(old==null) {
                a.remittances.letters.put(who,new Notice(destination,a.day,addExact(a.day,delay),express,path));
            } else {
                if(b==null) b=to.draft();
                a.remittances.letters.remove(who);
                postage(a,who,bank.id);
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
