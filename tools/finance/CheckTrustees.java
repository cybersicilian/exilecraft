package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.MarketDay.*;

public final class CheckTrustees {
    static final String parent="p-parent",child="p-child",kin="n-kin",client="n-planner";
    static void denied(Runnable r) {
        try { r.run(); throw new AssertionError("Accepted"); } catch(IllegalArgumentException expected) {}
    }
    static Exchange setup() {
        Exchange b=new Exchange();
        b.day=1;
        CheckControl.found(b,"n-banker",Trade.BANK,7);
        CheckControl.found(b,parent,Trade.SHOP,8);
        b.change(parent,CASH,50);
        b.change(child,CASH,10);
        b.order(parent,"c2",true,2,3);
        offer(b,parent,Kind.LOAN,"c5",1,4,1,5);
        take(b,"f2",b.deals.get(b.next-1));
        b.quotes.put("ore",4L);
        b.change(parent,"ore",1);
        b.act(parent,0,b.revision,"invite 1 ore 1 5 1 5",new UUID(0,5));
        String buyer=b.invited.get(b.next-1);
        b.change(buyer,CASH,10);
        b.act(buyer,0,b.revision,"counter "+(b.next-1)+" 3 1");
        assert b.cash(buyer)==6;
        return b;
    }
    static Products.Form ticket(Exchange b,String verb) {
        var s=TradingDesk.view(b,parent,0,"Salt Bay",0,List.of("Heir"));
        return Products.create(s,"c2").stream().filter(i->i.verb().equals(verb)).findFirst().orElseThrow();
    }
    static boolean rests(Exchange b,String who) {
        return b.orders.values().stream().anyMatch(o->who.equals(o.who()));
    }
    static Exchange household(boolean family,boolean fed) {
        var b=new Exchange();
        b.day=1;
        CheckControl.found(b,"n-banker",Trade.COOP,8);
        b.change(client,CASH,5);
        b.order(client,"p2",true,1,5);
        var m=new MarketDay(b);
        m.treasury=40;
        m.local=true;
        m.households.married(client,kin);
        if(family) m.households.married(kin,client);
        m.households.temperament(client,-10);
        m.people.add(new Resident(client,300,2,50,fed,"farmer",0));
        m.run(CheckControl.day(2));
        return b;
    }
    public static void main(String[] args) {
        var b=setup();
        long money=b.census(),free=b.cash(parent);
        String buyer=b.invited.get(b.next-1);
        String request=ticket(b,"trustee").instruction(new int[]{0});
        assert request.equals("trustee 2");
        var hoard=b.draft();
        CheckControl.found(hoard,"n-builder",Trade.TRADER,2);
        var menu=TradingDesk.read(TradingDesk.view(hoard,parent,0,"Salt Bay",0,List.of("Heir")).encode());
        String alternate=Products.succession(menu).orElseThrow().instruction(new int[]{1});
        assert alternate.equals("trustee 1");
        hoard.act(parent,0,hoard.revision,alternate);
        var own=TradingDesk.view(hoard,parent,0,"Salt Bay",0,List.of("Heir"));
        var other=TradingDesk.view(hoard,child,0,"Salt Bay",0,List.of("Parent"));
        assert own.trustee()==1 && other.trustee()==0 && !other.encode().contains(parent);
        hoard.inherit(parent,child);
        assert hoard.firm(1).probate==1 && hoard.cash("f1")==4 && !rests(hoard,child);
        System.out.println("PASS funded Hoard competes with the private bank, private portfolio appointment and actual fee");
        var signed=b.draft();
        signed.act(parent,0,b.revision,request);
        assert signed.cash(parent)==free-1 && signed.census()==money && signed.cash("f2")==b.cash("f2");
        assert TradingDesk.review(b,signed,parent,request,0,0).contains("Signed debts");
        denied(()->signed.act(parent,0,b.revision,request));
        denied(()->signed.act(parent,0,signed.revision,request));
        denied(()->b.draft().act(parent,0,b.revision,"trustee 1"));
        denied(()->b.draft().act("n-banker",0,b.revision,"trustee 2"));
        var revoked=signed.draft();
        revoked.act(parent,0,revoked.revision,ticket(revoked,"revoke trustee").instruction(new int[0]));
        assert revoked.cash(parent)==free && revoked.census()==money;
        System.out.println("PASS private appointment, exact fee, revision, duplicate, conflict, thin bank and full revocation");
        var filed=signed.draft();
        filed.inherit(parent,child);
        assert !rests(filed,child) && filed.get(child,"ore")==1 && filed.cash(buyer)==10 && filed.counters.isEmpty();
        assert filed.cash(child)==10+free+6-1 && due(filed,child)==5 && filed.get(child,"c5")==1;
        assert filed.firm(2).probate==1 && filed.census()==money;
        var again=filed.draft();
        again.inherit(parent,child);
        assert again.cash(child)==filed.cash(child) && again.firm(2).probate==1 && again.census()==money;
        assert !filed.bulletin().contains(parent) && !filed.bulletin().contains(child) && !filed.bulletin().contains(buyer);
        if(args.length>0) System.out.println("PROBATE "+filed.bulletin());
        System.out.println("PASS trustee cancels bid and funded counter, refunds buyer, preserves loan and pledge, exactly one fee on replay");
        var distressed=signed.draft();
        distressed.firm(2).missed++;
        distressed.inherit(parent,child);
        revoked.inherit(parent,child);
        assert rests(distressed,child) && rests(revoked,child) && distressed.firm(2).probate==0;
        assert distressed.cash(child)==revoked.cash(child) && distressed.cash(buyer)==6 && distressed.census()==money;
        System.out.println("PASS distressed trustee returns escrow and preserves ordinary inheritance and funded instructions");
        var a=household(true,true);
        assert a.trustees.selected(client)==2;
        assert household(false,true).trustees.selected(client)==0 && household(true,false).trustees.selected(client)==0;
        var needy=a.draft();
        var m=new MarketDay(needy);
        m.local=true;
        m.treasury=40;
        m.people.add(new Resident(client,0,2,50,false,"farmer",0));
        m.run(CheckControl.day(3));
        assert needy.trustees.selected(client)==0 && m.purses.get(client)>=1 && needy.firm(2).probate==0;
        a.inherit(client,kin);
        assert a.firm(2).probate==1 && !rests(a,kin);
        System.out.println("PASS married offline household engages co-op, estranged and hungry abstain, distress releases fee before death");
    }
}
