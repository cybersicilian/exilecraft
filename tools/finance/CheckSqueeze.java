package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.Exchange.Trade.*;

public final class CheckSqueeze {
    private static Firm open(Exchange b,Trade trade,int price) {
        String who="n-chief-"+b.next;
        b.change(who,CASH,2L*price+1);
        return b.firm(b.found(who,trade,price));
    }
    private static void run(Exchange b) {
        long supply=b.census();
        new InstitutionalOrders(b,new MarketDay.Conditions(b.day,90,false,false,1,2)).trade();
        settle(b);
        assert b.census()==supply;
        b.audit();
    }
    private static void squeeze(boolean scarce,boolean export) {
        Exchange b=new Exchange();
        b.day=1;
        Firm shop=open(b,SHOP,4);
        var lenders=List.of(open(b,INDEX,16),open(b,INDEX,16));
        var brokers=List.of(open(b,BROKER,16),open(b,BROKER,16));
        for(var lender:lenders) b.order(lender.key(),"c2",true,1,4);
        b.change("p-corner",CASH,32);
        b.order("p-corner","c2",true,8,4);
        shop.wages=5;
        long total=b.census();
        run(b);
        assert b.get("p-corner","c2")==8;
        assert b.deals.values().stream().filter(d->d.kind()==Kind.SHORT && d.live()).count()==2;
        b.order("p-corner","c2",false,scarce?1:2,8);
        b=b.draft();
        b.day=4;
        run(b);
        assert b.cash("p-corner")== (scarce?8:16);
        assert b.tape.getLast().price()==8 && b.calls.isEmpty();
        assert b.deals.values().stream().filter(d->d.kind()==Kind.SHORT && d.live()).count()== (scarce?1:0);
        if(scarce) {
            var d=b.deals.values().stream().filter(Deal::live).findFirst().orElseThrow();
            assert b.cash(lock(d.id()))==8 && b.get(d.holder(),"c2")==0;
        }
        b=b.draft();
        b.day=5;
        run(b);
        int failed=0,returned=0;
        for(var f:brokers) for(var event:b.firm(f.id).events) if(event.kind()==Kind.SHORT) {
            if(event.result()==BranchRecord.Result.DEFAULT) failed++;
            if(event.result()==BranchRecord.Result.RETURNED) returned++;
        }
        assert returned==(scarce?1:2) && failed==(scarce?1:0);
        assert b.get(lenders.get(0).key(),"c2")+b.get(lenders.get(1).key(),"c2")==returned;
        assert b.shortSales.isEmpty();
        for(var broker:brokers) {
            var firm=b.firm(broker.id);
            assert firm.earnings()==-5 && b.cash(firm.key())==27;
            b.dividend(firm);
            assert firm.paid==0;
        }
        assert b.issued("c2")==10 && b.census()==total;
        String filing=b.bulletin();
        assert !filing.contains("p-corner") && !filing.contains("n-chief") && filing.contains("RETURNED");
        assert filing.contains("DEFAULT")==scarce;
        if(export) System.out.println("SQUEEZE "+filing);
    }
    private static void gain() {
        var b=new Exchange();
        b.day=1;
        open(b,SHOP,4);
        var broker=open(b,BROKER,25);
        b.change("p-lender",CASH,4);
        b.change("p-bid",CASH,320);
        b.order("p-lender","c2",true,1,4);
        b.order("p-bid","c2",true,8,40,1);
        offer(b,"p-lender",Kind.SHORT,"c2",1,40,1,4);
        int id=b.next-1;
        String who=broker.key();
        long total=b.census();
        b.act(broker.director,0,b.revision,"manage "+broker.id+" short "+id);
        assert broker.earnings()==-3 && b.cash(who)==47 && b.firm(1).commissions==2;
        b.dividend(broker);
        assert broker.paid==0;
        b.order("p-bid","c2",false,1,25,1);
        b=b.draft();
        var firm=b.firm(broker.id);
        b.act(firm.director,0,b.revision,"manage "+firm.id+" cover "+id);
        assert b.cash(who)==62 && firm.earnings()==12 && b.get("p-lender","c2")==1;
        assert b.firm(1).commissions==3;
        b.dividend(firm);
        assert firm.paid==12 && b.cash(who)==50 && b.census()==total;
        b.audit();
    }
    private static void player() {
        var b=new Exchange();
        b.day=1;
        open(b,SHOP,4);
        b.change("p-lender",CASH,8);
        b.change("p-borrower",CASH,9);
        b.change("p-bid",CASH,4);
        b.change("p-second",CASH,28);
        b.order("p-lender","c2",true,2,4);
        b.order("p-bid","c2",true,1,4);
        b.order("p-second","c2",true,7,4);
        offer(b,"p-lender",Kind.SHORT,"c2",2,4,1,4);
        int id=b.next-1;
        var first=TradingDesk.view(b,"p-borrower",0,"Port",0,List.of());
        var open=Products.actions(first,first.claims().getFirst()).stream()
            .filter(f->f.label().equals("Borrow and Sell")).findFirst().orElseThrow();
        var original=b.draft();
        b.act("p-borrower",0,b.revision,CheckDesk.defaults(open));
        String disclosure=TradingDesk.review(original,b,"p-borrower",CheckDesk.defaults(open),0,0);
        assert disclosure.contains("sell 2 c2 for "+DeskMoney.amount(8)) && disclosure.contains("lock "+DeskMoney.amount(8)+" margin");
        b.order("p-bid","c2",false,1,6);
        String action="cover "+id;
        String before=b.save();
        CheckFinance.reject(()->b.act("p-borrower",0,b.revision,action));
        assert b.save().equals(before);
        b.order("p-second","c2",false,1,7);
        var poor=b.draft();
        poor.pay("p-borrower","p-second",4);
        String unchanged=poor.save();
        CheckFinance.reject(()->poor.act("p-borrower",0,poor.revision,action));
        assert unchanged.equals(poor.save());
        var s=TradingDesk.view(b,"p-borrower",0,"Port",0,List.of());
        var button=Products.actions(s,s.claims().getFirst()).stream().filter(f->f.label().equals("Buy to Cover")).findFirst().orElseThrow();
        assert CheckDesk.defaults(button).equals(action);
        CheckFinance.reject(()->b.draft().act("p-lender",0,b.revision,action));
        var draft=b.draft();
        draft.act("p-borrower",0,b.revision,action);
        String review=TradingDesk.review(b,draft,"p-borrower",action,0,0);
        assert review.contains("2 asks for "+DeskMoney.amount(13)) && review.contains(DeskMoney.amount(8)+" margin and "+DeskMoney.amount(5)+" free cash");
        assert review.contains("Net after fees "+DeskMoney.amount(-6));
        assert b.cash("p-borrower")==8 && draft.cash("p-borrower")==3;
        assert draft.get("p-lender","c2")==2 && draft.census()==b.census();
        assert draft.cash("p-bid")==6 && draft.cash("p-second")==7;
        assert draft.cash(lock(id))==0 && !draft.deals.containsKey(id);
        CheckFinance.reject(()->draft.act("p-borrower",0,draft.revision,action));
        draft.audit();
    }
    public static void main(String[] args) {
        gain();
        System.out.println("PASS borrower pays both posted fees, no dividend on an open short, real net profit after buyback and reload");
        player();
        System.out.println("PASS buy to cover across two asks, posted cash, insufficient depth, identity and repeat refusal");
        squeeze(false,false);
        squeeze(true,Arrays.asList(args).contains("--export"));
        System.out.println("PASS two brokers compete for one share, last print doubles margin, one default vs two successful returns");
    }
}
