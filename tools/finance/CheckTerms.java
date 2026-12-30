package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.CheckDesk.*;
import static com.cybersicilian.exile_commons.finance.Products.*;

public final class CheckTerms {
    private static int offer() {
        start();
        sign(owner,"manage 2 forward 5 ore 2 7 2 5");
        return book.next-1;
    }
    private static void start() {
        book=new Exchange(); book.day=1;
        book.quotes.put("ore",4L);
        for(String person:List.of(owner,buyer)) book.change(person,CASH,100);
        sign(owner,"found trader 20");
        sign(buyer,"found factory 20");
        book.change("f2","ore",3);
    }
    private static String action(String who,int firm,String label) {
        var s=get(who,firm);
        return defaults(actions(s,s.claims().getFirst()).stream().filter(f->f.label().equals(label)).findFirst().orElseThrow());
    }
    public static void main(String[] args) {
        if(!CheckTerms.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions");
        int id=offer();
        assert get(buyer,0).claims().isEmpty();
        String proposal="manage 5 counter "+id+" 4 1";
        assert sign(buyer,proposal).contains(DeskMoney.amount(9)+" total");
        assert book.cash(lock(id))==9 && book.get(lock(id),"ore")==2;
        CheckFinance.reject(()->sign(buyer,proposal));
        CheckFinance.reject(()->sign(buyer,"manage 5 take "+id));
        CheckFinance.reject(()->sign(owner,"agree "+id));
        assert !book.bulletin().contains("FORWARD");
        sign(owner,"manage 2 "+action(owner,2,"Decline"));
        assert book.cash("f5")==40 && book.cash(lock(id))==0;
        sign(buyer,proposal);
        sign(buyer,"manage 5 "+action(buyer,5,"Retract"));
        sign(buyer,proposal);
        Exchange expiry=book.draft();
        expiry.day+=5;
        settle(expiry);
        assert expiry.cash("f5")==40 && expiry.get("f2","ore")==3 && expiry.counters.isEmpty();
        expiry.audit();
        book=Exchange.load(book.save());
        sign(owner,"manage 2 "+action(owner,2,"Agree"));
        assert book.deals.get(id).live() && book.cash(lock(id))==8;
        assert book.cash("f2")==41 && book.cash("f5")==31;
        book.day+=5;
        settle(book);
        assert book.cash("f2")==49 && book.get("f5","ore")==2 && book.census()==200;
        book.audit();

        start();
        sign(owner,"buy c5 1 20");
        sign(owner,"offer mortgage c5 1 6 1 5");
        sign(buyer,action(buyer,0,"Take"));
        sign(owner,action(owner,0,"Repay"));
        assert book.get(owner,"c5")==1 && book.cash(buyer)==60 && book.deals.isEmpty();
        assert book.census()==200;
        System.out.println("PASS counteroffer escrow, refusal, refund, expiry, signed delivery, privacy, early loan service");

        start();
        book.firm(2).director="n-trader";
        book.firm(5).director="n-forge";
        command(book,"f2",new String[]{"forward","5","ore","1","8","1","5"});
        int key=book.next-1;
        for(int day=2;day<=3;day++) {
            book.day=day;
            new InstitutionalOrders(book,new MarketDay.Conditions(day,70,false,false,1,2)).trade();
            if(day==2) assert book.cash(lock(key))==5 && book.counters.containsKey(key);
            else assert book.deals.get(key).live() && book.deals.get(key).price()==4;
        }
        book.day=6;
        settle(book);
        assert book.get("f5","ore")==1 && book.census()==200;
        book.audit();
        assert book.firm(2).events.isEmpty() && book.firm(5).events.isEmpty();
        System.out.println("PASS resident forge counters an expensive forward, trader agrees, actual ore arrives");

        start();
        int venture=book.found(owner,Trade.VENTURE,2);
        var bank=book.firm(1);
        book.quotes.put("ore",10L);
        book.change(HOARD,CASH,60);
        bank.income=30;
        book.dividend(bank);
        assert book.cash("Vellum")==18 && book.cash("Tithe")==12;
        int rival=book.found(owner,Trade.BANK,12); Contracts.offer(book,"f"+rival,Kind.SAVINGS,CASH,1,8,1,7);
        BranchRecord.council(book,bank);
        assert bank.director.equals("Tithe") && book.get("Tithe","c"+venture)==1;
        assert book.cash("Vellum")==10 && book.cash("Tithe")==10;
        long total=book.census();
        book.danger=80;
        BranchRecord.council(book,bank);
        assert bank.director.equals("Vellum") && book.census()==total;
        book.day+=7;
        settle(book);
        book.audit();
        assert book.firm(rival).events.getFirst().result()==BranchRecord.Result.REPAID;
        assert book.bulletin().contains("VELLUM") && !book.bulletin().contains("Tithe");
        assert book.cash("Vellum")==19 && book.census()==total;
        System.out.println("PASS dividends fund two rival spirit strategies, savings repayment, distressed control and bounded statements");
    }
}
