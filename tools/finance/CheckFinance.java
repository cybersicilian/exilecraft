package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** Standalone Java 21 acceptance probe. Run with -ea and Gson. */
public final class CheckFinance {
    static Exchange b;
    static final String A="player", B="n-resident", D="director";
    static void reset() {
        b=new Exchange(); b.day=1;
        for(String w:List.of(A,B,D)) assert b.act(w,100,b.revision,"deposit 100")==0;
        trade(D,"found venture 2");
    }
    static void trade(String who,String action) {
        Exchange draft=b.draft();
        draft.act(who,0,b.revision,action);
        b=draft;
        assert b.census()==300;
    }
    static void reject(Runnable r) {
        try { r.run(); throw new AssertionError("accepted"); }
        catch(IllegalArgumentException|ArithmeticException expected) { }
    }
    static void mature() { b.day+=5; settle(b); b.audit(); assert b.census()==300; }
    static void sign(String terms) {
        trade(A,"offer "+terms);
        trade(B,"take "+(b.next-1));
    }
    static void orders() {
        reset();
        String unchanged=b.save();
        reject(()->trade(A,"buy c2 100 2"));
        assert unchanged.equals(b.save());
        long rev=b.revision;
        trade(A,"buy c2 5 3");
        reject(()->b.draft().act(A,0,rev,"buy c2 5 3"));
        assert b.cash("f2")==14 && b.cash(A)==90 && b.get(A,"c2")==5;
        trade(B,"buy c2 3 2");
        trade(A,"sell c2 2 4");
        int id=b.next-1;
        trade(D,"sell c2 1 4");
        trade(B,"buy c2 1 5");
        assert b.cash(A)==94 && b.orders.get(id).units()==1;
        reject(()->trade(D,"cancel "+id));
        trade(A,"cancel "+id);
        trade(B,"buy c2 2 1");
        assert b.census()==300;
        trade(B,"cancel "+(b.next-1));
        assert b.save().equals(b.draft().save());
        reject(()->Exchange.load(b.save().replace("\"version\":1","\"version\":5")));
        b.inherit(A,"child");
        assert b.cash("child")==94 && b.get("child","c2")==4;
        System.out.println("PASS primary, secondary, partial FIFO, limit refund, cancellation, replay, migration, estate");
    }
    static void deeds() {
        reset(); trade(A,"buy c2 4 2"); sign("call c2 2 5 1 4");
        assert b.get(A,"c2")==2;
        trade(B,"exercise "+(b.next-1));
        assert b.get(B,"c2")==2;
        sign("put c2 1 5 1 4");
        trade(B,"exercise "+(b.next-1));
        assert b.get(A,"c2")==3;
        sign("put c2 1 5 1 4");
        int last=b.next-1;
        mature(); reject(()->trade(B,"exercise "+last));
        sign("short c2 1 2 1 4");
        trade(B,"return "+(b.next-1));
        assert b.get(A,"c2")==3;
        for(String kind:List.of("future","forward","swap")) {
            b.quotes.put("ore",3L); b.change(A,"ore",2);
            long stock=b.total("ore");
            sign(kind+" ore 2 3 1 4");
            b.quotes.put("ore",7L); mature();
            assert b.total("ore")==stock;
        }
        sign("credit beads 1 7 1 4");
        trade(B,"exercise "+(b.next-1)+" 2");
        assert b.cash("f2")==19;
        sign("loan c2 1 7 1 4");
        mature(); assert b.get(A,"c2")==3;
        trade(D,"manage 2 cancel 3");
        trade(D,"manage 2 offer convertible c2 2 4 1 4");
        trade(A,"take "+(b.next-1)); trade(A,"exercise "+(b.next-1));
        assert b.get(A,"c2")==5;
        trade(D,"manage 2 offer bond beads 1 5 40 4");
        trade(A,"take "+(b.next-1)); mature();
        assert b.firms.get(2).failed;
        System.out.println("PASS calls, puts, expiry, short, delivery, swap, credit, loan, conversion, bond default");
    }
    static MarketDay dawn(long day,boolean shut) {
        MarketDay m=new MarketDay(b);
        m.local=true; m.treasury=200;
        m.prices.put("grain",2L); m.prices.put("ore",10L);
        m.stock.put("grain",10L); m.stock.put("ore",1L);
        m.people.add(new MarketDay.Resident("n1",200,2,75,true,"miner",10));
        m.people.add(new MarketDay.Resident("n2",200,2,88,true,"weaver",10));
        m.people.add(new MarketDay.Resident("n3",200,2,88,false,"trade",10));
        m.run(new MarketDay.Conditions(day,95,false,shut,2,47));
        return m;
    }
    static void obligations() {
        reset();
        trade(A,"buy c2 3 2");
        trade(A,"sell c2 1 4");
        reject(()->trade(A,"buy c2 6 5"));
        b.quotes.put("ore",6L);
        var x=b.draft();
        x.spot(A,"ore",2,12,8,100,true);
        assert x.census()==288 && x.get(A,"ore")==2;
        x.spot(A,"ore",2,12,6,112,false);
        assert x.census()==300 && x.total("ore")==0;
        reject(()->x.spot(A,"ore",9,1,8,100,true));
        trade(B,"buy p2 2 3");
        long before=b.cash(B);
        trade(D,"dividend 2");
        assert b.cash(B)==before;
        b.pay(A,"f2",12); b.firm(2).income+=12;
        trade(D,"dividend 2");
        assert b.cash(B)==before+2 && b.firm(2).paid==12;
        trade(A,"elect 2");
        assert b.firm(2).director.equals(A);
        trade(B,"offer policy beads 1 7 1 4");
        trade(A,"manage 2 take "+(b.next-1));
        b.firm(2).lastLoss=3;
        mature();
        assert b.firm(2).news==News.DISPUTE;
        trade(B,"offer policy beads 1 7 2 4");
        trade(A,"manage 2 take "+(b.next-1));
        b.firm(2).lastLoss=9;
        mature();
        assert b.firm(2).news==News.RECOVERY;
        System.out.println("PASS spot stock, wash rejection, dividend waterfall, takeover, disputed and paid loss");
    }
    static void reports() {
        reset();
        b.quotes.put("ore",12L);
        b.pay(A,HOARD,8);
        Exchange recipient=new Exchange();
        recipient.dispatches.carry("branch",b,2,300,100,false);
        var news=recipient.draft().dispatches;
        assert news.estimate(1,4,true,false)==4;
        assert news.estimate(2,4,true,false)==6;
        assert news.estimate(2,4,false,false)==4;
        assert news.estimate(4,4,false,false)==6;
        trade(A,"rumour 40");
        assert b.dispatches.estimate(2,12,false,true)>12 && b.dispatches.estimate(2,12,false,false)==12;
        b.day=3; b.dispatches.dawn(b);
        assert b.firm(1).news==News.AUDIT && b.census()==300;
        System.out.println("PASS observation delay, branch priority, rumours and investigation");
    }
    static void world() {
        b=new Exchange();
        var m=dawn(1,false);
        assert m.purses.get("n3")==200 && b.issued("c2")>=3 && b.cash("f1")>0;
        assert b.firms.get(2).wages>0 && m.stock.get("grain")==9;
        assert b.act(A,10,b.revision,"deposit 10")==0;
        b.act(A,0,b.revision,"buy c2 2 2");
        String save=b.save();
        dawn(1,false); assert b.save().equals(save);
        dawn(2,true); assert b.firms.get(2).lastRun==1;
        String next=b.save();
        b=Exchange.load(save); dawn(2,true); assert b.save().equals(next);
        assert !b.bulletin().contains(A) && !b.bulletin().contains("n1");
        System.out.println("PASS offline NPC, protected needs, venture funding, fees, road closure, deterministic restart");
        System.out.println(b.bulletin());
    }
    public static void main(String[] args) {
        if(!CheckFinance.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions");
        orders(); deeds(); obligations(); reports(); world();
    }
}
