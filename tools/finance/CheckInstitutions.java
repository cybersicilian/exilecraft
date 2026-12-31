package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.Exchange.Trade.*;

public final class CheckInstitutions {
    private static Exchange b;
    private static Firm firm(Trade kind,int capital) {
        String owner="n-director-"+b.next;
        b.change(owner,CASH,capital*2+1);
        return b.firm(b.found(owner,kind,capital));
    }
    private static void start() {
        b=new Exchange();
        b.day=10;
        b.quotes.putAll(Map.of("ore",5L,"ingots",13L,"produce",4L));
    }
    private static Deal signed(Kind kind) {
        return b.deals.values().stream().filter(d->d.live() && d.kind()==kind).findFirst().orElseThrow(()->new AssertionError(kind));
    }
    private static void day(boolean storm) {
        long total=b.census();
        new InstitutionalOrders(b,new MarketDay.Conditions(b.day,50,storm,false,1,3)).trade();
        settle(b);
        b.audit();
        assert total==b.census();
        assert !b.bulletin().contains("n-director");
    }
    private static void close(Deal d) {
        long sum=b.census();
        b=Exchange.load(b.save());
        b.day=d.end();
        settle(b);
        assert !b.deals.containsKey(d.id()) && b.census()==sum;
        b.audit();
    }
    private static long production(boolean finance) {
        start();
        Firm supplier=firm(TRADER,10),mill=firm(FACTORY,10);
        b.change(supplier.key(),"ore",1);
        long before=b.census();
        if(finance) {
            day(false);
            var d=signed(Kind.FORWARD);
            assert b.invited.get(d.id()).equals(mill.key()) && b.get(supplier.key(),"ore")==0;
            assert !b.bulletin().contains("FORWARD");
            close(d);
        } else b.day+=3;
        var m=new MarketDay(b);
        m.local=true;
        m.treasury=60;
        m.prices.putAll(b.quotes);
        m.stock.put("ore",0L);
        m.stock.put("ingots",0L);
        for(int i=0;i<2;i++) m.people.add(new MarketDay.Resident("n"+i,0,2,80,true,"smith",10));
        m.run(new MarketDay.Conditions(14,90,false,false,0,3));
        long wages=m.purses.values().stream().mapToLong(Long::longValue).sum();
        assert m.treasury+wages+b.census()==before+60;
        assert m.stock.get("ingots")== (finance?1:0);
        assert b.get(mill.key(),"ore")==0;
        return wages;
    }
    private static void physical() {
        assert production(true)==2 && production(false)==0;
        start();
        var seller=firm(TRADER,10);
        var factory=firm(FACTORY,10);
        b.change(TOWN,"ore",6);
        day(true);
        var future=signed(Kind.FUTURE);
        assert b.get(TOWN,"ore")==5 && b.cash(TOWN)==5;
        close(future);
        assert b.get(factory.key(),"ore")==1 && b.cash(seller.key())==21;
        start();
        var mine=firm(VENTURE,12);
        var buyer=firm(FACTORY,10);
        b.change(mine.key(),"ore",1);
        Exchange origin=new Exchange();
        origin.day=9;
        origin.quotes.put("ore",1L);
        b.dispatches.carry("secret",origin,10,2,1,false);
        day(false);
        assert b.deals.isEmpty();
        b.day++;
        day(false);
        var swap=signed(Kind.SWAP);
        b.quotes.put("ore",8L);
        close(swap);
        assert b.cash(buyer.key())==22 && b.cash(mine.key())==22;
        System.out.println("PASS one financed ingot and two wages versus zero, physical future and courier-driven swap");
    }
    private static void letters() {
        start();
        var seller=firm(TRADER,10);
        var buyer=firm(TRADER,10);
        b.change(seller.key(),"produce",2); b.quotes.put("meals",10L);
        day(false);
        assert b.deals.isEmpty();
        b.change(Exchange.HOARD,CASH,30);
        day(false);
        var letter=signed(Kind.CREDIT);
        assert letter.writer().equals(Exchange.HOARD) && letter.holder().equals(buyer.key());
        b.day++;
        day(false);
        assert !b.deals.containsKey(letter.id()) && b.get(buyer.key(),"produce")==1;
        assert b.cash(seller.key())==24 && b.cash(buyer.key())==15;
        System.out.println("PASS undercapitalized Hoard refuses, funded credit pays the supplier for one existing lot");
    }
    /** Stock held by another charter is not an offer to sell. The buyer
     * must still find a willing seller at the moment of exchange. */
    private static void supplierConsent() {
        for(String change:List.of("player","election","missed","expanded")) {
            start();
            var seller=firm(TRADER,10);
            var buyer=firm(TRADER,10);
            b.change(seller.key(),"produce",2);
            b.quotes.put("meals",10L);
            b.change(Exchange.HOARD,CASH,30);
            boolean before=change.equals("player");
            Deal letter=null;
            if(!before) {
                day(false);
                letter=signed(Kind.CREDIT);
                assert letter.holder().equals(buyer.key()) && b.cash(lock(letter.id()))==8;
            }
            switch(change) {
                case "player","election" -> {
                    b.change("p-chair",CASH,30);
                    b.order("p-chair","c"+seller.id,true,3,10);
                    b.elect("p-chair",seller,"p-chair");
                    assert b.manages("p-chair",seller.id);
                }
                case "missed" -> seller.missed=1;
                case "expanded" -> seller.scale=2;
            }
            long held=b.cash(seller.key()),total=b.census();
            b=Exchange.load(b.save());
            b.day++;
            day(false);
            assert b.get(seller.key(),"produce")==2 && b.cash(seller.key())==held:change;
            assert b.get(buyer.key(),"produce")==0 && b.census()==total:change;
            if(before) {
                assert b.deals.values().stream().noneMatch(Deal::live) && b.cash(buyer.key())==20;
            } else {
                assert letter.equals(b.deals.get(letter.id())) && b.cash(lock(letter.id()))==8;
                close(letter);
                assert b.cash(buyer.key())==19 && b.cash(seller.key())==held;
                assert b.cash(lock(letter.id()))==0 && b.get(seller.key(),"produce")==2;
                String saved=b.save();
                settle(b);
                assert b.save().equals(saved) && b.census()==total;
            }
        }
        System.out.println("PASS supplier consent at subscription and payment, genuine election, arrears, production reserve, reload, expiry and retry");
    }
    private static void options() {
        start();
        var issuer=firm(SHOP,4);
        var seller=firm(INDEX,16);
        var broker=firm(BROKER,16);
        String a="c"+issuer.id;
        b.order(seller.key(),a,true,1,4);
        b.change("n-bid",CASH,6+8*4);
        issuer.wages=5;
        b.order("n-bid",a,true,8,4);
        day(false);
        Deal loan=signed(Kind.SHORT);
        assert b.get(broker.key(),a)==0 && b.get("n-bid",a)==8;
        b.order("n-bid",a,false,1,2);
        b.day=loan.end()-1;
        day(false);
        assert b.get(seller.key(),a)==1 && !b.deals.containsKey(loan.id());
        start();
        issuer=firm(SHOP,4);
        var fund=firm(FUND,20);
        var bank=firm(Trade.BANK,20);
        b.order(fund.key(),"c2",true,1,4);
        issuer.income=10;
        b.change("n-bid",CASH,8*4);
        b.order("n-bid","c2",true,8,4);
        day(false);
        assert b.deals.values().stream().anyMatch(d->d.kind()==Kind.PUT && !d.live());
        b.cancel("n-bid",b.best("c2",true,"").id());
        b.danger=75;
        day(false);
        Deal put=signed(Kind.PUT);
        b.day++;
        day(false);
        assert b.get(bank.key(),"c2")==1 && !b.deals.containsKey(put.id());

        start();
        issuer=firm(SHOP,4);
        bank=firm(Trade.BANK,20);
        fund=firm(FUND,20);
        b.order(bank.key(),"c2",true,1,4);
        day(false);
        issuer.income=20;
        b.change("n-bid",CASH,64);
        b.order("n-bid","c2",true,8,8);
        day(false);
        var call=signed(Kind.CALL);
        b.day++;
        day(false);
        assert !b.deals.containsKey(call.id()) && b.get(fund.key(),"c2")==1;
        System.out.println("PASS index lending, short sale and buyback, cash-secured protection and covered call exercise");
    }
    private static void capital() {
        start();
        var factory=firm(FACTORY,2);
        var fund=firm(FUND,20);
        factory.lastRun=7;
        factory.income=10;
        day(false);
        Deal convertible=signed(Kind.CONVERTIBLE);
        assert b.cash(factory.key())==8;
        close(convertible);
        assert b.cash(fund.key())==41;
        for(Trade collateral:List.of(SHOP,WORKSHOP)) {
            start();
            factory=firm(FACTORY,8);
            Firm shop=firm(collateral,12);
            Firm bank=firm(Trade.BANK,25);
            b.order(factory.key(),"c"+shop.id,true,1,12);
            factory.lastRun=9;
            if(collateral==SHOP) factory.income=10;
            b.change("n-bid",CASH,120);
            b.order("n-bid","c"+shop.id,true,8,12);
            day(false);
            Deal request=b.deals.values().stream().filter(d->d.kind()==(collateral==SHOP?Kind.MORTGAGE:Kind.LOAN)).findFirst().orElseThrow();
            assert request.daily()==(collateral==SHOP);
            assert Banking.accepts(b,bank,request);
            take(b,bank.key(),request);
            if(request.daily()) {
                long before=b.cash(bank.key());
                b.day+=2;
                settle(b);
                assert b.cash(bank.key())==before+1;
                assert b.deals.get(request.id()).balance()==4;
            }
            b.pay(factory.key(),TOWN,b.cash(factory.key()));
            close(request);
            assert b.get(bank.key(),"c"+shop.id)==1 && b.firms.get(factory.id).failed;
        }
        System.out.println("PASS funded conversion right and repayment, bank screening and default seizure for loan and mortgage");
    }
    public static void main(String[] args) {
        if(!CheckInstitutions.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions");
        physical(); letters(); supplierConsent(); options(); capital();
    }
}
