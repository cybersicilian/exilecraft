package com.cybersicilian.exile_commons.finance;

import java.util.List;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

public final class CheckService {
    private static Exchange open(String who,Kind kind) {
        var b=new Exchange();
        b.day=2;
        b.change("p-shop",CASH,41);
        b.found("p-shop",Trade.SHOP,20);
        b.change(who,CASH,41);
        int borrower=b.found(who,Trade.FACTORY,20);
        assert borrower==5;
        b.order("f5","c2",true,1,20);
        b.change(HOARD,CASH,20);
        offer(b,"f5",kind,"c2",1,10,2,6);
        take(b,HOARD,b.deals.get(b.next-1));
        b.audit();
        assert b.census()==102;
        return b;
    }
    private static void service(Kind k) {
        String owner="p-borrower";
        var b=open(owner,k);
        var d=b.deals.get(b.next-1);
        var s=TradingDesk.view(b,owner,5,"Port",0,List.of());
        var entry=s.claims().stream().filter(c->c.id()==d.id()).findFirst().orElseThrow();
        var form=Products.actions(s,entry).stream().filter(a->a.label().equals("Instalment")).findFirst().orElseThrow();
        String cmd="manage 5 "+form.instruction(new int[]{4});
        var draft=b.draft();
        draft.act(owner,0,b.revision,cmd);
        assert TradingDesk.review(b,draft,owner,cmd,0,0).contains("Still due 8");
        try { draft.act(owner,0,b.revision,cmd); throw new AssertionError(); }
        catch(IllegalArgumentException expected) { assert due(draft,"f5")==8; }
        b=draft.draft();
        assert b.cash(HOARD)==16 && b.firm(1).income==2 && b.get(lock(d.id()),"c2")==1;
        assert b.bulletin().contains("true,4]") && !b.bulletin().contains(owner);
        var failure=b.draft();
        failure.pay("f5",TOWN,24);
        failure.day=8;
        settle(failure);
        assert failure.get(HOARD,"c2")==1 && failure.firm(1).fees==4 && failure.cash(HOARD)==18;
        assert failure.census()==102;
        b.inherit(owner,"p-heir");
        b.act("p-heir",0,b.revision,"manage 5 repay "+d.id());
        assert b.firm(1).income==4 && b.cash(HOARD)==24 && b.get("f5","c2")==1;
        assert b.firm(5).fees==2 && b.census()==102;
    }
    private static void npc() {
        var b=open("n-director",Kind.MORTGAGE);
        int id=b.next-1;
        b.day=3;
        new InstitutionalOrders(b,new MarketDay.Conditions(3,90,false,false,0,1)).trade();
        assert b.deals.get(id).prepaid()==0;
        b.change("p-customer",CASH,30);
        b.pay("p-customer","f5",30);
        income(b,"f5",30);
        b.day=4;
        new InstitutionalOrders(b,new MarketDay.Conditions(4,90,false,false,0,1)).trade();
        assert b.deals.get(id).prepaid()==2 && due(b,"f5")==10;
        b=b.draft();
        b.day=6;
        new InstitutionalOrders(b,new MarketDay.Conditions(6,90,false,false,0,1)).trade();
        assert !b.deals.containsKey(id) && b.get("f5","c2")==1 && b.census()==132;
        b.audit();
    }
    public static void main(String[] args) {
        service(Kind.MORTGAGE);
        service(Kind.LOAN);
        System.out.println("PASS principal payment, private ticket, stale signature, reduced default loss and inherited final release");
        npc();
        System.out.println("PASS resident borrower protects working capital then voluntarily services and closes after real income");
    }
}
