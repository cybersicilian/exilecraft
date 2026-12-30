package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** The guild matches numbered seals against later share executions. The public
 * register may record an audit, never the stolen price, origin or customer. */
final class Intelligence {
    static final String TERMS="Pay a broker 2 and lodge 6 until publication by courier or newspaper. New venture share trades before then forfeit the 6, including orders through managed accounts. Read the report in Portfolio → News after signing.";
    private record Seal(String reader,String origin,long observed,long published,long ore,boolean loss,boolean dealt) {}
    private Map<Integer,Seal> seals=new TreeMap<>();
    private Map<Integer,List<Integer>> watch=new TreeMap<>();
    private int cases;
    void restore() { seals=new TreeMap<>(seals); watch=new TreeMap<>(watch); }
    void audit(Exchange b) {
        for(var e:watch.entrySet()) {
            var o=b.orders.get(e.getKey());
            require(o!=null && e.getValue().size()<=128 && e.getValue().stream().allMatch(id->
                    id<o.id() && seals.containsKey(id)),"Orphaned trading investigation");
        }
        require(seals.size()<=128 && cases>=0,"Invalid audit register");
        for(var e:seals.entrySet()) {
            var s=e.getValue();
            int id=e.getKey();
            require(id>0 && id<b.next && !b.deals.containsKey(id) && !b.orders.containsKey(id)
                && b.cash(lock(id))==6 && s.ore>0 && s.ore<=1_000_000 && s.observed>=0 &&
                s.observed<=b.day && s.published>s.observed && s.published-s.observed<=10,"Invalid reader seal");
        }
    }
    void inherit(String dead,String heir) {
        seals.replaceAll((id,s)->s.reader.equals(dead)?new Seal(heir,s.origin,s.observed,s.published,s.ore,s.loss,s.dealt):s);
    }
    private Seal held(String who) {
        for(var s:seals.values()) if(s.reader.equals(who)) return s;
        return null;
    }
    private Firm seller(Exchange b,String reader) {
        if(seals.size()>=128 || b.holdings.size()>=4090 || held(reader)!=null || exposed(b,reader) ||
                b.firms.get(1).missed>0 || Banking.liquid(b,b.firms.get(1))<1) return null;
        String director=principal(b,reader);
        for(var f:b.firms.values()) if(f.kind==Trade.BROKER && CorporateControl.resident(b,f) && !f.failed &&
                f.missed==0 && !reader.equals(f.key()) && !director.equals(CorporateControl.officer(b,f)) &&
                f.earnings()<=f.paid && Banking.liquid(b,f)>0) return f;
        return null;
    }
    private Seal buy(Exchange b,String who) {
        Firm broker=seller(b,who);
        var copy=b.dispatches.leak(b.day);
        if(broker==null || copy==null) return null;
        require(b.cash(who)>=8,"Need eight free beads");
        int id=b.serial();
        b.pay(who,broker.key(),2);
        income(b,broker.key(),2);
        expense(b,who,2);
        b.pay(who,lock(id),6);
        var privateCopy=copy.secret();
        var s=new Seal(who,privateCopy.origin(),privateCopy.observed(),copy.publicDay(),privateCopy.ore(),privateCopy.loss(),false);
        seals.put(id,s);
        b.entry(who,"Six under seal to day "+s.published+" or earlier publication. Read Portfolio → News.");
        b.entry(broker.key(),"Two beads for a misplaced envelope. Our filing system regrets its good fortune.");
        return s;
    }
    void subscribe(Exchange b,String who) {
        require(buy(b,who)!=null,"No independent broker has an unpublished dispatch to sell");
    }
    // Freeze the mandate when a new instruction is placed. A later vote
    // cannot implicate the incoming director or erase the original decision.
    private static String principal(Exchange b,String key) {
        for(int i=0;i<2 && key.startsWith("f");i++) {
            var f=b.firms.get(Integer.parseInt(key.substring(1)));
            if(f==null || f.failed) break;
            key=f.director;
        }
        return key;
    }
    void submit(Exchange b,Firm issuer,int order,String who) {
        if(issuer.kind!=Trade.VENTURE || seals.isEmpty() || issuer.key().equals(who)) return;
        String actor=principal(b,who);
        for(var e:seals.entrySet()) {
            Seal s=e.getValue();
            if(!s.dealt && order>e.getKey() && b.day<s.published && actor.equals(principal(b,s.reader)))
                watch.computeIfAbsent(order,k->new ArrayList<>()).add(e.getKey());
        }
    }
    void cancel(int order) { watch.remove(order); }
    void fill(int order) {
        var evidence=watch.remove(order);
        if(evidence==null) return;
        for(int id:evidence) {
            var s=seals.get(id);
            seals.put(id,new Seal(s.reader,s.origin,s.observed,s.published,s.ore,s.loss,true));
        }
    }
    boolean exposed(Exchange b,String reader) {
        return seals.values().stream().anyMatch(s->!s.dealt && principal(b,reader).equals(principal(b,s.reader)));
    }
    void dawn(Exchange b) {
        for(var it=seals.entrySet().iterator();it.hasNext();) {
            var e=it.next();
            var s=e.getValue();
            // The same observation can become public first by another road.
            // Old seals without provenance retain their recorded courier day.
            if(s.published>b.day && (s.origin==null || b.dispatches.paper.publicDay(s.origin,s.observed,b.day)>b.day)) continue;
            b.pay(lock(e.getKey()),s.dealt?TOWN:s.reader,6);
            if(s.dealt) {
                expense(b,s.reader,6);
                cases=incrementExact(cases);
                b.firms.get(1).report(News.AUDIT,b.day);
            }
            b.entry(s.reader,s.dealt?"Trading under seal · six forfeited to the town. The witness was the envelope.":
                "Report published · seal released · six returned.");
            watch.values().removeIf(ids->{ ids.remove(e.getKey()); return ids.isEmpty(); });
            it.remove();
        }
    }
    List<String> reports(Exchange b,String who) {
        var lines=Gazette.reports(b);
        if(cases>0) lines.add("Trading under seal · "+cases+" forfeitures. The guild has subpoenaed the stationery.");
        for(var s:seals.values()) if(s.reader.equals(who)) lines.addFirst("Sealed · ore "+s.ore+
            " observed day "+s.observed+(s.loss?" · expedition lost":"")+" · courier due day "+s.published+
            (s.dealt?" · trade on file, six forfeit.":" · six at risk until publication."));
        return lines;
    }

    /** A speculative fund may pay to research a profitable venture whose ask
     * exceeds its public valuation. It must spend before learning the price. */
    boolean research(Exchange b,Firm fund) {
        if(fund.kind!=Trade.FUND || !CorporateControl.resident(b,fund) || fund.missed>0 ||
                b.danger>35 || b.orders.size()>=490 || b.quotes.getOrDefault("ore",0L)<=0) return false;
        long liquid=min(Banking.liquid(b,fund),b.free(fund));
        String reader=fund.key();
        long value=b.dispatches.estimate(b.day,b.quotes.get("ore"),false,false)/2;
        for(var crew:b.firms.values()) {
            if(crew.failed || crew.kind!=Trade.VENTURE || crew.earnings()<=0 || CorporateControl.officer(b,crew).equals(CorporateControl.officer(b,fund))) continue;
            String asset="c"+crew.id;
            var ask=b.best(asset,false,"");
            if(ask==null || ask.who().equals(reader) || b.get(reader,asset)>0 || ask.price()<=value ||
                    ask.price()+8>liquid/2 || ask.price()>value+10) continue;
            Seal s=held(reader);
            if(s==null) s=buy(b,reader);
            if(s!=null && !s.loss && s.ore/2>ask.price()+8) b.order(reader,asset,true,1,ask.price());
            return true;
        }
        return false;
    }
}
