package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.MarketDay.Resident;

/** One close only. Private family relationships come from the resident registry,
 * never from a public ownership filing. Aid is a purse transfer, not income. */
public final class Households {
    private final Map<String,String> spouse=new HashMap<>();
    private final Map<String,Integer> dependents=new HashMap<>(), appetite=new HashMap<>();
    private long staple;
    public void married(String person,String partner) { spouse.put(person,partner); }
    boolean mobile(String who) { return !spouse.containsKey(who) && !dependents.containsKey(who); }
    String partner(String who) { return spouse.get(who); }
    boolean partners(String a,String b) { return b.equals(spouse.get(a)) && a.equals(spouse.get(b)); }
    public void dependent(String parent) { dependents.merge(parent,1,Integer::sum); }
    public void temperament(String person,int preference) { appetite.put(person,clamp(preference,-10,10)); }
    int risk(Resident p) {
        return clamp(10+floorMod(p.id().hashCode()+p.trade().hashCode()+p.regard(),31)
                +appetite.getOrDefault(p.id(),0)-3*min(5,dependents.getOrDefault(p.id(),0)),5,45);
    }
    /** The protected balance after local food pricing and household support. */
    public long reserve(Resident p) {
        long basic=max(6,3*max(staple,min(1_000_000,p.wage())));
        return addExact(basic,multiplyExact(3*staple,dependents.getOrDefault(p.id(),0)));
    }
    void priceFood(MarketDay day) {
        staple=List.of("grain","produce","meat","meals","fish").stream()
                .map(day.prices::get).filter(Objects::nonNull).filter(p->p>0).mapToLong(p->p).min().orElse(2);
    }
    void support(MarketDay day) {
        if(!day.local) return;
        Map<String,Resident> here=new HashMap<>();
        for(var p:day.people) here.put(p.id(),p);
        for(var p:day.people) {
            String who=p.id(),other=spouse.get(who);
            Resident q=here.get(other);
            if(q==null || !who.equals(spouse.get(other)) || !p.fed()) continue;
            long surplus=day.purses.get(who)-reserve(p);
            long needed=reserve(q)-day.purses.get(other);
            long gift=min(surplus,needed);
            if(gift<=0) continue;
            day.purses.merge(who,-gift,Math::addExact);
            day.purses.merge(other,gift,Math::addExact);
        }
    }
    private int rank(Exchange b,String who,Firm f) {
        String partner=spouse.get(who);
        if(partner!=null && (b.get(partner,"c"+f.id)>0 || b.get(partner,"p"+f.id)>0)) return 2;
        return who.equals(f.clerk)?0:1;
    }
    List<Firm> choices(Exchange b,String who) {
        List<Firm> choices=new ArrayList<>(b.firms.values());
        choices.sort(Comparator.comparingInt(f->rank(b,who,f)));
        return choices;
    }
    /** A distressed resident can cancel cash bids and seek an actual buyer.
     * No new borrowing, speculative offers or sales of pledged securities. */
    void recover(Exchange b,Resident p) {
        for(var order:List.copyOf(b.orders.values()))
            if(order.bid() && p.id().equals(order.who())) b.cancel(p.id(),order.id());
        if(b.cash(p.id())>=reserve(p) || b.orders.size()>=490) return;
        for(var f:b.firms.values()) {
            String asset="c"+f.id;
            if(f.failed || b.get(p.id(),asset)==0) continue;
            var bid=b.best(asset,true,p.id());
            if(bid==null) continue;
            b.order(p.id(),asset,false,1,bid.price());
            break;
        }
    }
}
