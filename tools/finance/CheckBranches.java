package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

public final class CheckBranches {
    private static final UUID west=new UUID(0,1),east=new UUID(0,2);
    private static Exchange a,z;
    private static String officer="p-director";
    private static void setup() {
        a=new Exchange(); z=new Exchange();
        a.day=z.day=10;
        a.change(officer,CASH,100);
        a.found(officer,Trade.BANK,20);
        z.change(HOARD,CASH,9);
        offer(z,TOWN,Kind.SOVEREIGN,CASH,1,10,1,6);
        a.dispatches.carry(east.toString(),z,11,10,2,false);
    }
    static Correspondents.Pair link(boolean open) {
        return Correspondents.clear(west,a,east,z,open);
    }
    private static void move(long day) {
        a.day=z.day=day;
        settle(a); settle(z);
    }
    public static void main(String[] args) {
        if(!CheckBranches.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions");
        setup();
        move(11);
        assert link(true)==null;
        a.act(officer,0,a.revision,"manage 2 branch 10");
        assert link(true)==null; // The human-managed bank has no spirit channel.
        a.change(HOARD,CASH,30);
        assert link(false)==null;
        String prior=a.save(),next=z.save();
        var pair=link(true);
        assert pair!=null && pair.principal()==10 && a.save().equals(prior) && z.save().equals(next);
        assert pair.source().cash(HOARD)==21 && pair.destination().cash(TOWN)==10;
        a=pair.source().draft(); z=pair.destination().draft();
        assert link(true)==null;
        assert a.census()+z.census()==139;
        z.pay(HOARD,TOWN,1);
        move(16);
        assert link(false)==null && a.cash(HOARD)==21 && z.census()==19;
        pair=link(true);
        assert pair.recovered()==11 && pair.source().cash(HOARD)==32;
        a=pair.source().draft(); z=pair.destination().draft();
        assert link(true)==null && a.census()+z.census()==139;
        assert !a.bulletin().contains(east.toString()) && !z.bulletin().contains(west.toString());
        System.out.println("PASS rapid spirit letter, dual draft, closed route, persisted remittance, exact joint census and replay");
        setup();
        move(15);
        assert link(true)==null; // An offer with one day left is too late to underwrite.
        setup();
        command(z,TOWN,new String[]{"close","2"});
        offer(z,TOWN,Kind.SOVEREIGN,CASH,1,8,1,12);
        z.day=11; a.dispatches.carry(east.toString(),z,12,1,1,false);
        move(12);
        assert link(true)==null;
        a.act(officer,0,a.revision,"manage 2 branch 8");
        a.act(officer,0,a.revision,"manage 2 recall now");
        assert link(true)==null;
        a.act(officer,0,a.revision,"manage 2 branch 8");
        pair=link(true);
        assert pair!=null && pair.principal()==8;
        a=pair.source(); z=pair.destination();
        z.pay(TOWN,HOARD,6);
        move(22);
        pair=link(true);
        assert pair.recovered()==2 && pair.source().firm(2).fees==6 && pair.source().firm(2).news==News.DEFAULT;
        assert pair.source().census()+pair.destination().census()==109;
        setup();
        a.act(officer,0,a.revision,"manage 2 branch 10");
        a.inherit(officer,"p-successor");
        assert a.branches.statement(2).isEmpty();
        System.out.println("PASS correspondent deadline, revocation, separate bank authorization, actual default and lender loss");
    }
}
