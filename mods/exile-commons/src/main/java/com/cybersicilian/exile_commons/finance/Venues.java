package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static java.lang.Math.*;

/** A directed instruction sees one desk. An undirected instruction sweeps
 * displayed prices across desks. The resting order determines the venue.
 * Round per share so splitting a fill cannot change the commission. */
final class Venues {
    private Venues() {}
    static int divisor(Firm f) {
        return switch(f.kind) {
            case EXCHANGE -> 50;
            case BROKER,COOP -> 40;
            case BANK -> 25;
            case HOARD -> 20;
            default -> throw new IllegalArgumentException("Choose a filing desk");
        };
    }
    static int route(Exchange b,int venue) {
        if(venue!=0) {
            require(Banking.registrar(b.firm(venue)),"Choose a solvent filing desk");
            return venue;
        }
        // Residual orders favour sound desks, then the lower posted commission.
        return b.firms.values().stream().filter(Banking::registrar)
            .min(Comparator.comparingInt((Firm f)->f.missed)
                .thenComparingInt(f->-divisor(f)).thenComparingInt(f->f.id)).orElseThrow().id;
    }
    static void close(Exchange b,Firm desk) {
        for(Order o:List.copyOf(b.orders.values())) if(o.venue()==desk.id) {
            b.cancel(o.who(),o.id());
            b.entry(o.who(),"Desk #"+desk.id+" closed · order "+o.id()+" released");
        }
    }
    static Comparator<Order> priority(boolean bid) {
        return Comparator.comparingLong((Order o)->bid?-o.price():o.price()).thenComparingInt(Order::id);
    }
    static List<TradingDesk.Level> levels(Exchange b,String asset,boolean bid) {
        record Key(int venue,long price) {}
        Set<Key> seen=new HashSet<>();
        return b.orders.values().stream().filter(o->o.bid()==bid && o.asset().equals(asset))
            .sorted(priority(bid)).filter(o->seen.add(new Key(o.venue(),o.price()))).limit(3).map(o->{
            long qty=b.orders.values().stream().filter(q->q.bid()==bid && q.asset().equals(asset) &&
                    q.venue()==o.venue() && q.price()==o.price()).mapToLong(Order::units).sum();
            return new TradingDesk.Level(o.price(),qty,o.venue(),divisor(b.firms.get(o.venue())));
        }).toList();
    }
    static long fee(Exchange b,Order resting,String seller,boolean primary,long units) {
        Firm desk=b.firm(resting.venue());
        return primary || seller.equals(desk.key())?0:multiplyExact(units,resting.price()/divisor(desk));
    }
    static long settle(Exchange b,Order resting,String seller,String escrow,boolean primary,long units) {
        Firm desk=b.firm(resting.venue());
        long fee=fee(b,resting,seller,primary,units);
        long net=subtractExact(multiplyExact(units,resting.price()),fee);
        b.pay(escrow,seller,net);
        if(fee>0) {
            b.pay(escrow,desk.key(),fee);
            Contracts.income(b,desk.key(),fee);
            Contracts.expense(b,seller,fee);
            desk.commissions=addExact(desk.commissions,fee);
            b.entry(desk.key(),"Cleared "+resting.asset()+" · commission +"+fee);
        }
        return fee;
    }
}
