package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

public final class CheckCapital {
    static Exchange found(String owner) {
        var b=new Exchange();
        b.day=1;
        b.change(owner,CASH,101);
        b.found(owner,Trade.FACTORY,50);
        b.quotes.put("ingots",12L);
        return b;
    }
    static MarketDay shift(Exchange b,long day,int workers,long ingots,long price) {
        long before=b.census();
        var m=new MarketDay(b);
        m.treasury=200;
        m.local=true;
        m.prices.putAll(Map.of("ore",2L,"ingots",price));
        m.stock.putAll(Map.of("ore",10L,"ingots",ingots));
        for(int i=0;i<workers;i++) m.people.add(new MarketDay.Resident("n"+i,0,2,90,true,"smith",0));
        m.run(new MarketDay.Conditions(day,90,false,false,1,2));
        long payroll=m.purses.values().stream().mapToLong(Long::longValue).sum();
        assert b.census()+m.treasury+payroll==before+200;
        b.audit();
        return m;
    }
    public static void main(String[] args) {
        var b=found("p-chief");
        var ticket=TradingDesk.view(b,"p-chief",0,"Town",0,List.of());
        assert Products.create(ticket,"c2").stream().anyMatch(a->a.verb().equals("expand"));
        var draft=b.draft();
        draft.act("p-chief",0,b.revision,"expand 2");
        assert TradingDesk.review(b,draft,"p-chief","expand 2",0,0).contains("Hold "+DeskMoney.amount(17));
        b=draft.draft();
        assert b.cash("f2")==83 && b.cash(HOARD)==1 && b.firm(2).scale==1;
        assert Products.create(TradingDesk.view(b,"p-chief",0,"Town",0,List.of()),"c2")
            .stream().anyMatch(a->a.verb().equals("halt"));
        var revoked=b.draft();
        revoked.act("p-chief",0,revoked.revision,"halt 2");
        assert revoked.cash("f2")==100 && revoked.census()==101;
        var debtor=b.draft();
        debtor.change("p-bank",CASH,10);
        Contracts.offer(debtor,"f2",Contracts.Kind.BOND,CASH,1,10,1,2);
        Contracts.take(debtor,"p-bank",debtor.deals.get(debtor.next-1));
        debtor.pay("f2",TOWN,debtor.cash("f2"));
        debtor.day=3;
        Contracts.settle(debtor);
        assert debtor.cash("p-bank")==11 && debtor.cash("f2")==6 && debtor.firm(2).work==null;
        assert debtor.census()==111;
        debtor.audit();
        System.out.println("PASS receiver cancels unbuilt extension to repay a real maturing lender");
        var late=b.draft();
        shift(late,8,0,1,12);
        assert late.cash("f2")==100 && late.firm(2).work==null;
        assert shift(b,2,0,1,12).stock.get("ingots")==1;
        assert shift(b.draft(),3,1,1,13).purses.get("n0")==2;
        assert shift(b.draft(),3,1,0,12).purses.get("n0")==2;
        var m=shift(b,3,1,1,10);
        assert b.cash("f2")==85 && m.stock.get("ingots")==0 && m.treasury==211;
        assert m.purses.get("n0")==4 && b.firm(2).wages==4 && b.firm(2).scale==2 && b.firm(2).work==null;
        assert b.cash(HOARD)==1 && b.bulletin().contains("\"plant\":[2,0,0]");
        var output=shift(b,4,1,0,10);
        assert output.stock.get("ingots")==2 && output.purses.get("n0")==4;
        assert shift(revoked,4,1,0,10).stock.get("ingots")==1;
        System.out.println("PASS capped construction, full refund, no double shift, no free capacity, wage and treasury receipts, twice the output");
        var npc=found("n-chief");
        for(int i=2;i<=4;i++) shift(npc,i,1,0,12);
        assert npc.firm(2).earnings()==21;
        MarketDay delivery=shift(npc,5,2,1,12);
        assert npc.firm(2).scale==2 && delivery.purses.get("n0")==4 && delivery.purses.get("n1")==4;
        assert delivery.stock.get("ingots")==2;
        System.out.println("PASS offline director reinvests surplus in real materials and two separately paid shifts");
    }
}
