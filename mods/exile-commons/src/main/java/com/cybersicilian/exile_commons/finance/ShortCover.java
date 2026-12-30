package com.cybersicilian.exile_commons.finance;

import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;

import java.util.*;
import static java.lang.Math.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** Commit margin directly to a complete return. Never release a naked balance
 * or leave an uncovered resting bid. All actual fills use the ordinary book. */
final class ShortCover {
    private ShortCover() {}
    record Sale(long gross,long commission) {
        long net(Deal d,long close) { return gross-commission-d.fee()-close; }
    }
    /** Pair a loan with its particular fill. Other share sales have no identifiable
     * borrowing basis, so their proceeds must never be guessed from the last price. */
    static boolean open(Exchange b,Deal d,String who) {
        if(d.kind()!=Kind.SHORT || d.live() || who.equals(d.writer()) ||
                who.equals("f"+d.asset().substring(1)) || b.orders.size()>=512 ||
                b.firms.get(Integer.parseInt(d.asset().substring(1))).failed) return false;
        Order bid=b.best(d.asset(),true,"");
        if(bid==null || bid.units()<d.units() || Banking.control(b,bid.who()).equals(Banking.control(b,who)) ||
                b.cash(who)<d.face()+d.fee()) return false;
        long fee=Venues.fee(b,bid,who,false,d.units());
        take(b,who,d);
        b.order(who,d.asset(),false,d.units(),bid.price());
        b.shortSales.put(d.id(),new Sale(multiplyExact(bid.price(),d.units()),fee));
        return true;
    }
    static void realize(Exchange b,Deal d,long close) {
        Sale sale=b.shortSales.remove(d.id());
        if(sale==null) return;
        // Lending and execution fees already entered the operating statement.
        long change=sale.gross()-close;
        if(change>0) income(b,d.holder(),change);
        if(change<0) expense(b,d.holder(),-change);
        b.entry(d.holder(),"Short #"+d.id()+" · sold "+sale.gross()+" · close "+close+
            " · fees "+(sale.commission()+d.fee())+" · net "+sale.net(d,close));
    }
    record Fill(long size,long price) {}
    record Quote(List<Fill> fills,long units,long cost,long posted) {
        String terms(Deal d) {
            return "Buy "+units+" "+d.asset()+" across "+fills.size()+" asks for "+amount(cost)+", up to "+
                amount(fills.getLast().price())+" each. Use "+amount(min(cost,posted))+" margin"+
                (cost>posted?" and "+amount((cost-posted))+" free cash.":". Release "+amount((posted-cost))+" excess.")+
                " Return "+d.units()+" shares now and close the loan. The fee is spent.";
        }
    }

    static Quote quote(Exchange b,Deal d) {
        String buyer=d.holder();
        long shortage=d.units()-b.get(buyer,d.asset());
        if(shortage<=0 || b.orders.size()>=512 || buyer.equals("f"+d.asset().substring(1)) ||
                b.firms.get(Integer.parseInt(d.asset().substring(1))).failed) return null;
        long posted=b.cash(lock(d.id())),available=b.cash(buyer);
        if(buyer.startsWith("f")) {
            var firm=b.firms.get(Integer.parseInt(buyer.substring(1)));
            if(firm.failed) return null;
            available=min(b.free(firm),Banking.liquid(b,firm));
        }
        long cost=0,needed=shortage;
        var fills=new ArrayList<Fill>();
        for(var ask:b.orders.values().stream().filter(o->!o.bid() && o.asset().equals(d.asset()))
                .sorted(Venues.priority(false)).toList()) {
            if(Banking.control(b,buyer).equals(Banking.control(b,ask.who()))) return null;
            long units=min(needed,ask.units());
            cost=addExact(cost,multiplyExact(units,ask.price()));
            if(cost-posted>available) return null;
            fills.add(new Fill(units,ask.price()));
            needed-=units;
            if(needed==0) return new Quote(List.copyOf(fills),shortage,cost,posted);
        }
        return null;
    }
    static boolean execute(Exchange b,Deal d) {
        Quote plan=quote(b,d);
        if(plan==null) return false;
        String who=d.holder();
        b.pay(lock(d.id()),who,min(plan.posted(),plan.cost()));
        for(Fill f:plan.fills()) b.order(who,d.asset(),true,f.size(),f.price());
        require(b.get(who,d.asset())>=d.units(),"Cover book changed");
        if(plan.units()==d.units()) realize(b,d,plan.cost());
        command(b,who,new String[]{"return",""+d.id()});
        b.entry(who,"Covered #"+d.id()+" · "+plan.units()+" "+d.asset()+" for "+plan.cost()+" · returned "+d.units());
        return true;
    }
}
