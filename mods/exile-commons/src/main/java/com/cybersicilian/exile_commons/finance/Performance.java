package com.cybersicilian.exile_commons.finance;

import static com.cybersicilian.exile_commons.finance.DeskMoney.amount;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static java.lang.Math.*;

/** Account-specific attribution, never a custody account. Track signed share
 * movements so gifts, unrecorded basis and borrowed stock cannot create gains. */
public final class Performance {
    private record Ledger(long start,long units,long spent,long sold,long dividends) {}
    private Map<String,Map<String,Ledger>> books=new TreeMap<>();
    void restore() {
        books=new TreeMap<>(books);
        books.replaceAll((key,rows)->new TreeMap<>(rows));
    }
    void retire(String account) { books.remove(account); }
    void record(Exchange b,String who,String asset,long units,long spent,long sold,long dividends) {
        if(!HouseBooks.records(who) || who.equals("f"+asset.substring(1))) return;
        var ledger=books.computeIfAbsent(who,k->new TreeMap<>());
        var prev=ledger.getOrDefault(asset,new Ledger(b.day,0,0,0,0));
        ledger.put(asset,new Ledger(prev.start,addExact(prev.units,units),addExact(prev.spent,spent),
                addExact(prev.sold,sold),addExact(prev.dividends,dividends)));
    }
    void exchange(Exchange b,String asset,String buyer,String seller,long units,long gross,long fee) {
        record(b,buyer,asset,units,gross,0,0);
        record(b,seller,asset,-units,0,gross-fee,0);
    }
    public record Return(String asset,long start,long owned,long paid,long receipts,long dividends,
                         String status,Long change,long bidSize,long netBid) {
        private String gain() {
            if(change==null) return status;
            return (change>0?"↑ +":change<0?"↓ ":"= ")+amount(change)+
                (paid>0?String.format(Locale.ROOT," (%+.1f%%)",100.0*change/paid):"")+" · "+status;
        }
        public String row() { return asset+" · "+gain(); }
        public String details() {
            return row()+"\n"+(start<0?"No recorded cost history.":"Recorded since day "+start+
                " · paid "+amount(paid)+" · net sales "+amount(receipts)+" · dividends "+amount(dividends)+".")+
                "\nHolding "+owned+" · "+(bidSize==0?"No executable bid for free stock.":
                    "Current bids cover "+bidSize+" free shares for "+amount(netBid)+" after fees. Bids can change.")+
                "\nShare return includes founder fees and dividends. Option premiums and borrowing costs are separate. "+
                "Open shares use the last trade, up to two days old. A mark is an estimate. Unmatched holdings have no return.";
        }
    }
    List<Return> statement(Exchange b,String who,List<TradingDesk.Stock> stocks) {
        List<Return> result=new ArrayList<>();
        var ledger=books.getOrDefault(who,Map.of());
        for(var s:stocks) {
            var asset=s.asset();
            var l=ledger.get(asset);
            if(who.equals("f"+asset.substring(1)) || l==null && s.owned()==0) continue;
            if(l==null) l=new Ledger(-1,0,0,0,0);
            boolean borrowed=b.deals.values().stream().anyMatch(d->d.live() && d.kind()==Contracts.Kind.SHORT &&
                d.asset().equals(asset) && (d.writer().equals(who)||d.holder().equals(who)));
            var last=s.tape().isEmpty()?null:s.tape().getLast();
            String status;
            Long change=null;
            if(borrowed) status="On loan";
            else if(l.units!=s.owned() || l.spent==0) status="Basis unknown";
            else if(s.owned()>0 && !s.closed() && (last==null || b.day-last.day()>2))
                status=last==null?"No price":"Stale · day "+last.day();
            else {
                change=addExact(l.sold,l.dividends)-l.spent;
                if(s.owned()==0) status="Realised";
                else if(s.closed()) status="Closed · zero equity";
                else {
                    change=addExact(change,multiplyExact(s.owned(),last.price()));
                    status="Marked · day "+last.day();
                }
            }
            long qty=0,net=0;
            if(!s.closed() && s.free()>0 && b.orders.size()<512)
                for(var o:b.orders.values().stream().filter(o->o.bid()&&o.asset().equals(asset))
                        .sorted(Venues.priority(true)).toList()) {
                    if(o.who().equals(who)) break;
                    long take=min(o.units(),s.free()-qty);
                    long fee=Venues.fee(b,o,who,false,take);
                    net=addExact(net,multiplyExact(take,o.price())-fee);
                    qty+=take;
                    if(qty==s.free()) break;
                }
            result.add(new Return(asset,l.start,s.owned(),l.spent,l.sold,l.dividends,status,change,qty,net));
        }
        return result;
    }
}
