package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.CheckDesk.*;

public final class CheckRecovery {
    private static void start(Trade kind) {
        book=new Exchange();
        book.day=1;
        for(String p:List.of(owner,buyer,"n-saver","n-other")) book.change(p,CASH,100);
        book.found(owner,kind,4);
    }
    private static int borrow(String writer,Kind type,String creditor,long principal,long interest,long term) {
        offer(book,writer,type,CASH,1,principal,interest,term);
        int id=book.next-1;
        take(book,creditor,book.deals.get(id));
        return id;
    }
    private static void distress() {
        start(Trade.BANK);
        int deposit=borrow("f2",Kind.SAVINGS,buyer,8,1,4);
        int other=borrow("f2",Kind.SAVINGS,"n-saver",8,1,4);
        book.pay("f2",owner,16);
        var s=get(buyer,0);
        assert Products.actions(s,s.claims().getFirst()).stream().anyMatch(f->f.verb().equals("redeem "+deposit));
        assert sign(buyer,"redeem "+deposit).contains("Forfeit 1");
        assert book.cash(buyer)==100 && book.firm(2).news==News.RUN;
        CheckFinance.reject(()->sign("n-saver","redeem "+other));
        book.day=5;
        settle(book);
        assert book.firms.get(2).failed && book.estates.due(2)==9 && book.cash("f2")==0;
        assert book.census()==400;
        System.out.println("PASS early withdrawal forfeits interest, next depositor faces illiquidity, no bailout");
    }
    private static void absence() {
        start(Trade.BANK);
        int first=borrow("f2",Kind.SAVINGS,"n-saver",8,1,4);
        int second=borrow("f2",Kind.SAVINGS,"n-other",8,1,4);
        book.pay("f2",owner,16);
        book.pay("n-saver",owner,92);
        book.pay("n-other",owner,92);
        var m=new MarketDay(book);
        for(String key:List.of("n-saver","n-other")) m.people.add(new MarketDay.Resident(key,0,1,20,false,"farmer",0));
        m.local=true; m.treasury=10;
        m.run(new MarketDay.Conditions(2,90,false,false,1,9));
        assert m.purses.get("n-saver")==8 && m.purses.get("n-other")==0;
        assert !book.deals.containsKey(first) && book.deals.containsKey(second);
        assert book.census()+m.treasury+8==410;
        System.out.println("PASS offline hungry depositor recovers real principal, second withdrawal refused");
    }
    private static void recovery() {
        start(Trade.BANK);
        book.quotes.put("grain",3L);
        book.change("f2","grain",2);
        book.found(buyer,Trade.SHOP,2);
        book.order("f2","c5",true,1,2);
        borrow("f2",Kind.SAVINGS,buyer,8,1,4);
        borrow("f2",Kind.BOND,"n-saver",8,1,4);
        book.pay("f2",owner,20);
        book.day=5;
        settle(book);
        assert book.estates.due(2)==16 && book.cash(buyer)==89;
        assert get(buyer,0).recoveries().size()==1;
        book.inherit(buyer,"p-heir");
        book=book.draft();
        assert book.estates.owed("p-heir") && !book.estates.owed(buyer);
        var m=new MarketDay(book); m.local=true;
        m.treasury=10; m.stock.put("grain",0L); m.needed.put("grain",2L); m.prices.put("grain",3L);
        m.run(new MarketDay.Conditions(6,90,false,false,1,9));
        assert m.treasury==4 && m.stock.get("grain")==2 && book.cash("p-heir")==95;
        assert book.estates.due(2)==10 && book.cash("n-saver")==92;
        CheckFinance.reject(()->book.draft().act(owner,0,book.revision,"manage 2 buy c5 1 1"));
    }
    private static void resumed() {
        recovery();
        assert book.estates.due(2)==10;
        // The primary offering must clear before an estate bid can rest.
        book.order("n-other","c5",true,7,2);
        book.order("n-other","c5",true,1,4);
        book.day++;
        settle(book);
        assert book.cash("p-heir")==96 && book.cash("n-saver")==95 && book.estates.due(2)==6;
        book.pay(owner,"f2",6);
        book.day++;
        settle(book);
        assert book.estates.due(2)==0 && book.cash("n-saver")==101;
        assert book.census()==406;
        String save=book.save();
        settle(book);
        assert save.equals(book.save());
        assert !book.bulletin().contains("p-heir");
        System.out.println("PASS shortage-backed estate purchase, late outside bid, deposit priority, succession and final recovery");
    }
    public static void main(String[] args) {
        if(!CheckRecovery.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions");
        distress(); absence(); resumed();
    }
}
