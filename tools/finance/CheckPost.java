package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

public final class CheckPost {
    static final UUID a=new UUID(1,1),relay=new UUID(2,2),z=new UUID(3,3);
    static final String migrant="n-migrant",parent="n-parent",partner="n-partner";
    static Map<UUID,Exchange> towns(boolean spirits) {
        var map=new TreeMap<UUID,Exchange>();
        for(UUID id:List.of(a,relay,z)) {
            var b=new Exchange();
            b.day=10;
            if(!spirits && id.equals(relay)) {
                b.change("n-banker",CASH,21);
                b.found("n-banker",Trade.BANK,10);
            } else b.change(HOARD,CASH,21);
            map.put(id,b);
        }
        return map;
    }
    static PostalNetwork network(boolean open) {
        var p=new PostalNetwork();
        p.connect(a,relay,2); p.connect(relay,a,2);
        p.connect(relay,z,3); if(open) p.connect(z,relay,3);
        p.register(migrant,new PostalNetwork.Home(z,null,0,6,false));
        return p;
    }
    static void advance(Map<UUID,Exchange> books,long day) {
        books.replaceAll((id,b)->{ var copy=b.draft(); copy.day=day; return copy; });
    }
    static long total(Map<UUID,Exchange> books) {
        return books.values().stream().mapToLong(Exchange::census).sum();
    }
    static void migrant(boolean spirits) {
        var books=towns(spirits);
        books.get(a).change(migrant,CASH,15);
        long before=total(books);
        network(true).close(books,10);
        int due=spirits?12:20;
        advance(books,due-1);
        network(true).close(books,due-1);
        assert books.get(a).cash(migrant)==15;
        advance(books,due);
        network(false).close(books,due);
        assert books.get(z).cash(migrant)==0;
        var ambiguous=network(true);
        ambiguous.register(migrant,new PostalNetwork.Home(a,null,0,6,false));
        ambiguous.close(books,due);
        assert books.get(z).cash(migrant)==0;
        network(true).close(books,due);
        network(true).close(books,due);
        assert books.get(a).cash(migrant)==0 && books.get(z).cash(migrant)==14;
        assert books.get(a).firm(1).postage==1 && books.get(relay).firm(1).postage==0;
        assert total(books)==before;
    }
    static PostalNetwork family(boolean fed,boolean married) {
        var p=network(true);
        var day=new MarketDay(new Exchange());
        day.local=true;
        day.prices.put("grain",3L);
        day.people.add(new MarketDay.Resident(parent,22,2,80,fed,"baker",5));
        day.purses.put(parent,22L);
        day.households.dependent(parent);
        if(married) day.households.married(parent,partner);
        day.households.priceFood(day);
        day.households.support(day);
        p.register(a,day);
        p.register(partner,new PostalNetwork.Home(z,parent,0,6,false));
        return p;
    }
    public static void main(String[] args) {
        migrant(true);
        migrant(false);
        System.out.println("PASS two funded spirit hops vs ten courier days, one-way closure, conflicting registries and single postage");
        var books=towns(true);
        long before=total(books);
        assert family(true,true).close(books,10).isEmpty();
        assert books.get(z).remittances.asks.get(partner).amount()==6;
        assert !books.get(z).bulletin().contains(parent) && !books.get(z).bulletin().contains(a.toString());
        advance(books,11);
        assert family(true,true).close(books,11).isEmpty();
        advance(books,12);
        assert family(true,false).close(books,12).isEmpty();
        var hungry=new TreeMap<>(books);
        assert family(false,true).close(hungry,12).isEmpty() && total(hungry)==before;
        var broke=new TreeMap<>(books);
        broke.put(relay,new Exchange()); broke.get(relay).day=12;
        assert family(true,true).close(broke,12).isEmpty();
        var debt=new TreeMap<>(books);
        Exchange b=books.get(a).draft();
        debt.put(a,b);
        b.change(parent,CASH,21);
        b.found(parent,Trade.FACTORY,10);
        offer(b,parent,Kind.LOAN,"c2",1,6,1,7);
        take(b,HOARD,b.deals.get(b.next-1));
        assert due(b,parent)==7 && family(true,true).close(debt,12).isEmpty();
        var debits=family(true,true).close(books,12);
        assert debits.equals(Map.of(parent,3L));
        assert books.get(z).cash(partner)==2 && books.get(z).firm(1).postage==1;
        assert total(books)+22-debits.get(parent)==before+22;
        assert family(true,true).close(books,12).isEmpty();
        advance(books,13);
        var day=new MarketDay(books.get(z));
        day.local=true;
        day.people.add(new MarketDay.Resident(partner,0,2,15,false,"",0));
        day.run(new MarketDay.Conditions(14,90,false,false,2,2));
        assert day.purses.get(partner)==2 && books.get(z).cash(partner)==0;
        assert !books.get(z).bulletin().contains(partner);
        System.out.println("PASS actual spouse relief above dependent reserve, hunger, debt, failed relay and marriage veto, next purse and privacy");
    }
}
