package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;
import static com.cybersicilian.exile_commons.finance.CheckControl.*;

/** Letters travel A ← B ← C. Lenders send actual cash in the opposite
 * direction. Only the sale of one ingot differs between paired outcomes. */
public final class CheckRefinancing {
    static final UUID A=new UUID(0,401),B=new UUID(0,402),C=new UUID(0,403);
    static final String BANK="f2", SAVER="n-depositor";
    static Exchange desk(String owner,Trade kind,int price,int term) {
        var b=new Exchange();
        b.day=2;
        found(b,owner,kind,price);
        b.change(SAVER,CASH,40);
        offer(b,BANK,Kind.SAVINGS,CASH,1,40,1,term);
        take(b,SAVER,b.deals.get(b.next-1));
        return b;
    }
    static Correspondents.Pair first(String owner,int interest) {
        var branch=desk(owner,Trade.BANK,2,6);
        var mill=business();
        offer(mill,BANK,Kind.BOND,CASH,1,10,interest,8);
        branch.dispatches.carry(C.toString(),mill,3,2,2,false);
        assert Correspondents.clear(B,branch,C,mill,true)==null;
        branch.day=mill.day=3;
        if(owner.startsWith("p")) {
            assert Correspondents.clear(B,branch,C,mill,true)==null;
            branch.act(owner,0,branch.revision,"manage 2 branch 10");
        }
        var pair=Correspondents.clear(B,branch,C,mill,true);
        assert pair!=null && pair.principal()==10;
        assert pair.source().cash(BANK)==34 && pair.destination().cash(BANK)==26;
        return pair;
    }
    static void close(Exchange b,long day) {
        var m=new MarketDay(b);
        m.local=true; m.treasury=10;
        m.run(day(day));
        assert m.treasury==10;
        var saved=b.save();
        m.run(day(day));
        assert saved.equals(b.save());
    }
    static void date(long day,Exchange... books) {
        for(var book:books) {
            book.day=day;
            settle(book);
            book.audit();
        }
    }
    static void chain(boolean sale,boolean export) {
        var a=desk("n-a",Trade.BANK,1,11);
        var first=first("n-b",3);
        var b=first.source().draft();
        var c=first.destination().draft();
        long total=a.census()+b.census()+c.census();
        close(b,4);
        assert b.firm(2).bill==null;
        close(b,5);
        int issue=b.firm(2).bill.serial();
        var request=b.deals.get(issue);
        assert request.face()==7 && request.balance()==8 && request.end()==12 && !request.live();
        assert b.cash(BANK)==34;
        assert b.save().equals(b.draft().save());
        a.dispatches.carry(B.toString(),b,6,2,2,false);
        a.day=b.day=5;
        assert Correspondents.clear(A,a,B,b,true)==null;
        a.day=b.day=6;
        assert Correspondents.clear(A,a,B,b,false)==null;
        var rescue=Correspondents.clear(A,a,B,b,true);
        assert rescue!=null && rescue.principal()==7;
        a=rescue.source().draft();
        b=rescue.destination().draft();
        assert Correspondents.clear(A,a,B,b,true)==null;
        assert a.cash(BANK)==35 && b.cash(BANK)==41 && Banking.liquid(b,b.firm(2))==0;
        String filing=b.bulletin();
        assert !filing.contains(A.toString()) && !filing.contains(C.toString()) && !filing.contains(SAVER);
        if(export) System.out.println("RELAY "+filing);
        var shift=mill(c,18,28);
        shift.treasury=sale?100:0;
        total+=shift.treasury;
        shift.run(day(6));
        long outside=shift.treasury+shift.purses.get("n-smith");
        assert shift.purses.get("n-smith")==2 && c.cash(BANK)==(sale?33:5) : c.cash(BANK);
        date(8,a,b,c);
        assert b.cash(SAVER)==41 && b.cash(BANK)==0;
        date(10,a,b,c);
        assert c.firms.get(2).failed==!sale;
        assert Correspondents.clear(B,b,C,c,false)==null && b.cash(BANK)==0;
        var paid=Correspondents.clear(B,b,C,c,true);
        assert paid.recovered()==(sale?13:5);
        b=paid.source().draft(); c=paid.destination().draft();
        assert Correspondents.clear(B,b,C,c,true)==null;
        date(12,a,b,c);
        var back=Correspondents.clear(A,a,B,b,true);
        assert back.recovered()==(sale?8:5);
        a=back.source().draft(); b=back.destination().draft();
        date(13,a,b,c);
        assert a.cash(SAVER)==(sale?41:40);
        assert a.firms.get(2).failed==!sale && b.firms.get(2).failed==!sale;
        assert b.estates.due(2)==(sale?0:3) && a.estates.due(2)==(sale?0:1);
        assert a.census()+b.census()+c.census()+outside==total;
        if(sale) return;
        assert c.estates.due(2)==8 && c.get(BANK,"ingots")==1;
        c.quotes.put("ingots",10L);
        c.change("p-buyer",CASH,8); total+=8;
        ReceiverSales.buy(c,"p-buyer",2,"ingots",1);
        assert c.get("p-buyer","ingots")==1;
        date(14,a,b,c);
        var recovery=Correspondents.clear(B,b,C,c,true);
        assert recovery.recovered()==8;
        b=recovery.source().draft(); c=recovery.destination().draft();
        assert b.estates.due(2)==3 && a.cash(SAVER)==40;
        date(15,a,b,c);
        var remittance=Correspondents.clear(A,a,B,b,true);
        assert remittance.recovered()==3;
        a=remittance.source().draft(); b=remittance.destination().draft();
        assert Correspondents.clear(A,a,B,b,true)==null;
        assert a.cash(SAVER)==40;
        date(16,a,b,c);
        assert a.cash(SAVER)==41 && b.cash(SAVER)==41;
        for(var town:List.of(a,b,c)) assert town.estates.due(2)==0 && town.firms.get(2).failed && town.branches.report(2)==null;
        assert a.census()+b.census()+c.census()+outside==total;
    }
    static void refuse() {
        var b=first("n-b",1).source();
        close(b,5);
        assert b.firm(2).bill==null;
        var pilot=first("n-b",3);
        b=pilot.source();
        var c=pilot.destination();
        close(b,5);
        var cautious=desk("n-a",Trade.COOP,5,11);
        cautious.dispatches.carry(B.toString(),b,6,2,2,false);
        b.day=cautious.day=6;
        assert Correspondents.clear(A,cautious,B,b,true)==null;
        assert Banking.headroom(cautious,cautious.firm(2))>=14;
        date(8,b,c);
        assert b.firms.get(2).failed && b.cash(SAVER)==34 && b.estates.due(2)==7;
        assert b.firms.get(2).bill==null;
    }
    static void managed() {
        var b=first("p-chair",3).source();
        close(b,5);
        assert b.firm(2).bill==null;
        var mine=TradingDesk.view(b,"p-chair",2,"Ford",0,List.of());
        assert mine.gap().draw()==7;
        var ticket=Products.create(mine,"c2").stream().filter(f->f.verb().equals("bridge now")).findFirst().orElseThrow();
        String command="manage 2 "+ticket.instruction(new int[0]);
        var draft=b.draft();
        draft.act("p-chair",0,b.revision,command);
        String review=TradingDesk.review(b,draft,"p-chair",command,0,0);
        assert review.contains("Repay "+DeskMoney.amount(8)) && review.contains("day 12") && review.contains("Deposits rank first");
        assert TradingDesk.view(b,"p-other",0,"Ford",0,List.of()).gap()==null;
        var offer=draft.deals.get(draft.firm(2).bill.serial());
        var paid=draft.draft();
        paid.change("p-subscriber",CASH,7);
        var settled=paid.draft();
        settled.act("p-subscriber",0,paid.revision,"take "+offer.id());
        String risk=TradingDesk.review(paid,settled,"p-subscriber","take "+offer.id(),0,0);
        assert risk.contains("Bridge bond") && risk.contains("No lien") && settled.cash(BANK)==41;
        paid.pay("p-subscriber",BANK,7);
        assert Refinancing.opportunity(paid,paid.firm(2))==null;
        Refinancing.review(paid,paid.firm(2),false);
        assert !paid.deals.containsKey(offer.id()) && paid.firm(2).bill==null;
    }
    public static void main(String[] args) {
        chain(true,args.length>0);
        System.out.println("PASS three towns, a delivered bridge and two paid savings accounts");
        chain(false,false);
        System.out.println("PASS one unsold ingot, two bank failures, arrears and two genuine recoveries");
        refuse();
        managed();
        System.out.println("PASS no spread, uninsurable gap, cooperative refusal, managed request and stale cancellation");
    }
}
