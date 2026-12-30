package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

public final class CheckVenues {
    public static void main(String[] args) {
        Exchange b=new Exchange();
        b.day=1;
        for(String name:List.of("p-shop","p-bank","p-owner","p-buyer","n-buyer","n-saver")) b.change(name,CASH,1000);
        int desk=b.found("p-bank",Trade.EXCHANGE,5);
        int store=b.found("p-shop",Trade.SHOP,40,desk);
        String asset="c"+store;
        String previous=b.save().replaceAll(",\\\"venue\\\":[0-9]+","");
        assert Exchange.load(previous).orders.values().stream().allMatch(o->o.venue()==1);
        long primary=b.cash("f"+store);
        b.order("p-owner",asset,true,8,40);
        assert b.cash("f"+store)==primary+320 && b.firm(desk).commissions==0;
        b.order("p-owner",asset,false,2,50,desk);
        int sale=b.next-1;
        b.order("p-shop",asset,false,2,41,1);
        int cheap=b.next-1;
        var s=TradingDesk.view(b,"p-buyer",0,"Town",0,List.of());
        var stock=s.stocks().stream().filter(i->i.asset().equals(asset)).findFirst().orElseThrow();
        assert stock.asks().size()==2 && stock.asks().getFirst().venue()==1;
        var form=Products.order(s,stock,true);
        assert form.fields().getLast().choices().equals(List.of("best","1",""+desk));
        var ticket=new Products.Draft(s,stock,form);
        assert ticket.get(1)==41 && ticket.hint().contains(DeskMoney.amount(41));
        ticket.set(2,2);
        assert ticket.get(1)==50 && ticket.hint().contains(DeskMoney.amount(50));
        String directed=ticket.instruction();
        assert directed.equals("buy "+asset+" 1 50 "+desk);
        ticket.set(1,50);
        ticket.set(2,1);
        assert ticket.get(1)==50 && ticket.hint().contains(DeskMoney.amount(41));
        var writer=TradingDesk.view(b,"p-owner",0,"Town",0,List.of());
        var own=new Products.Draft(writer,stock,Products.order(writer,stock,true));
        own.set(2,2);
        assert own.get(1)==0 && own.hint().contains("Own ask");
        try { own.instruction(); throw new AssertionError(); }
        catch(IllegalArgumentException expected) { assert expected.getMessage().contains("Limit"); }
        own.set(2,0);
        assert own.get(1)==41;
        var empty=new Products.Draft(s,stock,Products.order(s,stock,false));
        empty.set(2,1);
        assert empty.get(1)==0 && empty.hint().contains("No bid");
        System.out.println("PASS desk-specific suggested limits, empty venues, own orders and preserved manual price");
        Exchange after=b.draft();
        after.act("p-buyer",0,b.revision,directed);
        assert TradingDesk.review(b,after,"p-buyer",directed,0,0).contains("fee on these fills "+DeskMoney.amount(1));
        assert after.cash("p-buyer")==950 && after.cash("p-owner")==729;
        assert after.orders.get(sale).units()==1 && after.orders.get(cheap).units()==2;
        assert after.firm(desk).commissions==1 && after.cash("f"+desk)==12;
        b=after.draft();
        b.order("n-buyer",asset,true,2,55);
        assert b.cash("n-buyer")==918 && b.firm(1).commissions==4 && b.cash("p-shop")==997;
        assert !b.orders.containsKey(cheap) && b.census()==6000;
        b.audit();
        assert !b.bulletin().contains("p-owner") && b.bulletin().contains("desks");
        System.out.println("PASS directed and consolidated venue choice, gross primary proceeds, seller fees, partial fill and migration");
        b.order("n-buyer",asset,true,1,36);
        int bid=b.next-1;
        assert b.orders.get(bid).venue()==desk;
        b.order("p-buyer",asset,true,1,33,1);
        int outside=b.next-1;
        offer(b,"f"+desk,Kind.BOND,CASH,1,20,2,2);
        take(b,"n-saver",b.deals.get(b.next-1));
        b.pay("f"+desk,TOWN,b.cash("f"+desk));
        b.day=3;
        settle(b);
        assert b.firms.get(desk).failed && !b.orders.containsKey(bid) && !b.orders.containsKey(sale);
        assert b.cash("n-buyer")==918 && b.get("p-owner",asset)==7;
        assert b.orders.containsKey(outside) && b.cash("p-buyer")==917;
        try { b.order("p-owner",asset,false,1,55,desk); throw new AssertionError(); }
        catch(IllegalArgumentException expected) { assert b.get("p-owner",asset)==7; }
        b.cancel("p-buyer",outside);
        assert b.draft().census()==6000 && b.cash("p-buyer")==950;
        System.out.println("PASS cheaper NPC resting desk, failed venue releases bid and stock, unrelated desk survives");
    }
}
