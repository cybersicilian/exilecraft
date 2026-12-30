package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

/** Security-local trading days outlive the town's rolling transaction tape.
 * A day with no fill has no close. Never backfill volume from a partial tape. */
final class MarketHistory {
    private record Close(long day,long price,long volume,long primary,Long subsequent) {}
    private record Premium(long day,long expiry,boolean put,long strike,long size,long fee) {}
    private Map<String,List<Close>> sessions=new TreeMap<>();
    private Map<String,List<Premium>> premiums=new TreeMap<>();

    void restore() {
        sessions=new TreeMap<>(sessions);
        premiums=new TreeMap<>(premiums);
    }
    void trade(Print fill) {
        var rows=sessions.computeIfAbsent(fill.asset(),key->new ArrayList<>());
        Close prior=rows.isEmpty()?null:rows.getLast();
        long volume=fill.units(),primary=fill.primary()?volume:0;
        if(prior!=null) {
            require(prior.day<=fill.day(),"Trading date moved backwards");
            if(prior.day==fill.day()) {
                rows.removeLast();
                volume=Math.addExact(prior.volume,volume);
                primary=Math.addExact(prior.primary,primary);
            }
        }
        rows.add(new Close(fill.day(),fill.price(),volume,primary,0L));
        if(rows.size()>28) rows.removeFirst();
    }
    /** Cash per share after each trading day. Null on legacy closes with no
     * payout evidence. Exclude the start date regardless of the order of fills. */
    void distribute(String asset,long day,long each) {
        var rows=sessions.get(asset);
        if(rows!=null) rows.replaceAll(r->r.day>=day || r.subsequent==null?r:
                new Close(r.day,r.price,r.volume,r.primary,Math.addExact(r.subsequent,each)));
    }
    TradingDesk.Week week(Exchange b,String asset) {
        var rows=sessions.get(asset);
        if(rows==null || rows.isEmpty() || rows.getLast().day!=b.day || b.issued(asset)==0 ||
            b.firms.get(Integer.parseInt(asset.substring(1))).failed) return null;
        for(var r:rows) if(r.day==b.day-7 && r.subsequent!=null)
            return new TradingDesk.Week(r.price,rows.getLast().price,r.subsequent);
        return null;
    }
    void option(Contracts.Deal d,long day) {
        // Only institutional public issues. No customer, writer identifier,
        // order number, private offer, inferred quote or unexecuted premium.
        if(!d.writer().startsWith("f")) return;
        var rows=premiums.computeIfAbsent(d.asset(),key->new ArrayList<>());
        rows.addFirst(new Premium(day,d.end(),d.kind()==Contracts.Kind.PUT,d.price(),d.units(),d.fee()));
        if(rows.size()>8) rows.removeLast();
    }
    long mark(Exchange b,String asset,long fallback) {
        var rows=sessions.get(asset);
        if(rows!=null && !rows.isEmpty()) return rows.getLast().price;
        return b.tape.reversed().stream().filter(t->t.asset().equals(asset)).findFirst().map(Print::price).orElse(fallback);
    }
    List<long[]> daily(String asset) {
        var rows=sessions.get(asset);
        if(rows==null || rows.isEmpty()) return null;
        return rows.reversed().stream().map(r->new long[]{r.day,r.price,r.volume,r.primary}).toList();
    }
    List<long[]> options(String asset) {
        var rows=premiums.get(asset);
        if(rows==null || rows.isEmpty()) return null;
        return rows.stream().map(r->new long[]{r.day,r.expiry,r.put?1:0,r.strike,r.size,r.fee}).toList();
    }
    List<TradingDesk.Tick> chart(Exchange b,String asset) {
        var rows=sessions.get(asset);
        if(rows!=null && !rows.isEmpty()) return rows.subList(Math.max(0,rows.size()-16),rows.size()).stream()
            .map(r->new TradingDesk.Tick(r.day,r.price,r.volume)).toList();
        List<TradingDesk.Tick> ticks=new ArrayList<>();
        for(Print p:b.tape.reversed()) if(p.asset().equals(asset)) {
            ticks.addFirst(new TradingDesk.Tick(p.day(),p.price(),p.units()));
            if(ticks.size()==16) break;
        }
        return ticks;
    }
}
