package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static java.lang.Math.*;

/** One close. Reprice every unit at the same inventory boundary as a signed
 * player order. A fixing is a reference price, never executable depth. */
public final class LocalLots {
    @FunctionalInterface public interface Price { long unit(long available,boolean buying); }
    private final Exchange book;
    private final Map<String,Price> prices=new TreeMap<>();
    LocalLots(Exchange book) { this.book=book; }
    public void bind(String good,Price price) { prices.put(good,price); }
    long unit(String good,long available,boolean buy) {
        var curve=prices.get(good);
        return curve==null?book.quotes.getOrDefault(good,0L):curve.unit(available,buy);
    }
    long ask(String good) { return unit(good,book.get(TOWN,good),true); }
    long bid(String good) { return unit(good,book.get(TOWN,good),false); }
    record Lot(long units,long value) {}
    Lot purchase(String good,long requested,long funds,long overhead) {
        long total=0,n=0,stock=book.get(TOWN,good);
        while(n<min(100,min(requested,stock))) {
            long price=unit(good,stock-n,true);
            if(price<1 || price>funds-total-(n+1)*overhead) break;
            total=addExact(total,price);
            n++;
        }
        return new Lot(n,total);
    }
    long sell(Firm firm,String good,long requested,long needed) {
        long n=0,total=0,stock=book.get(TOWN,good);
        long budget=max(0,book.cash(TOWN)-Contracts.due(book,TOWN));
        long cap=min(100,min(requested,book.get(firm.key(),good)));
        while(n<cap && total<needed) {
            long price=unit(good,stock+n,false);
            if(price<=0 || price>budget-total) break;
            total=addExact(total,price);
            n++;
        }
        if(n>0) {
            book.send(firm.key(),TOWN,good,n);
            book.pay(TOWN,firm.key(),total);
            Contracts.income(book,firm.key(),total);
            book.ground.sold(book,firm,total);
        }
        return n;
    }
}
