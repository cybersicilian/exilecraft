package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

/** One treasury purchase or one closed link separates the three outcomes.
 * Neither town may spend an expected remittance. */
public final class CheckContagion {
    static final UUID HOME=new UUID(0,301), MILL=new UUID(0,302);
    static final String BANK="f2";
    static Exchange deposits() {
        Exchange home=new Exchange();
        home.day=2;
        CheckControl.found(home,"n-banker",Trade.BANK,3);
        for(int i=0;i<3;i++) {
            String saver="n-saver"+i;
            home.change(saver,CASH,8);
            offer(home,BANK,Kind.SAVINGS,CASH,1,8,1,5);
            take(home,saver,home.deals.get(home.next-1));
        }
        assert home.cash(BANK)==30 && due(home,BANK)==27 && Banking.liquid(home,home.firm(2))==16;
        return home;
    }
    static long receipts(Exchange home) {
        return home.cash("n-saver0")+home.cash("n-saver1")+home.cash("n-saver2");
    }
    static void advance(Exchange home,Exchange mill) {
        offer(mill,BANK,Kind.BOND,CASH,1,8,1,4);
        home.dispatches.carry(MILL.toString(),mill,3,2,2,false);
        assert Correspondents.clear(HOME,home,MILL,mill,true)==null;
        home.day=mill.day=3;
    }
    static void run(boolean sale,boolean road,boolean export) {
        var home=deposits();
        var mill=CheckControl.business();
        long total=home.census()+mill.census();
        advance(home,mill);
        var pair=Correspondents.clear(HOME,home,MILL,mill,true);
        assert pair!=null && pair.principal()==8;
        home=pair.source().draft();
        mill=pair.destination().draft();
        assert home.cash(BANK)==22 && mill.cash(BANK)==24;
        assert Correspondents.clear(HOME,home,MILL,mill,true)==null;
        var shift=CheckControl.mill(mill,17,26);
        shift.treasury=sale?100:0;
        total+=shift.treasury;
        shift.run(CheckControl.day(4));
        long outside=shift.treasury+shift.purses.get("n-smith");
        assert shift.purses.get("n-smith")==2 && mill.cash(BANK)==(sale?30:4);
        home.day=mill.day=6;
        settle(mill);
        settle(home);
        assert mill.firms.get(2).failed!=sale;
        pair=Correspondents.clear(HOME,home,MILL,mill,road);
        if(road) {
            assert pair!=null && pair.recovered()==(sale?9:4);
            home=pair.source().draft();
            mill=pair.destination().draft();
        } else {
            assert pair==null && !home.branches.report(2).impaired();
            assert home.cash(BANK)==22 && home.firm(2).fees==0;
        }
        assert home.census()+mill.census()+outside==total;
        home.day=mill.day=7;
        settle(home);
        settle(mill);
        long gap=!road?5:sale?0:1;
        assert home.firms.get(2).failed==(gap!=0);
        assert receipts(home)==27-gap && home.estates.due(2)==gap;
        String filing=home.bulletin();
        assert !filing.contains("n-saver") && !filing.contains("n-banker") && !filing.contains(MILL.toString());
        if(gap==0) {
            assert home.cash(BANK)==4 && home.branches.report(2)==null;
            return;
        }
        assert home.branches.report(2).impaired()==!sale;
        if(export) System.out.println("BRIDGE "+filing);
        if(!sale) {
            // The remaining ingot is worth five at the receiver's counter.
            assert mill.get(BANK,"ingots")==1 && mill.estates.due(2)==5;
            mill.quotes.put("ingots",6L);
            mill.change("p-smith",CASH,5);
            total+=5;
            ReceiverSales.buy(mill,"p-smith",2,"ingots",1);
            assert mill.get("p-smith","ingots")==1;
        }
        home.day=mill.day=8;
        settle(mill);
        settle(home);
        pair=Correspondents.clear(HOME,home,MILL,mill,true);
        assert pair.recovered()==(sale?9:5);
        home=pair.source().draft();
        mill=pair.destination().draft();
        assert receipts(home)==27-gap;
        assert Correspondents.clear(HOME,home,MILL,mill,true)==null;
        home.day=9;
        settle(home);
        assert receipts(home)==27 && home.firms.get(2).failed && home.estates.due(2)==0;
        assert home.branches.report(2)==null && home.census()+mill.census()+outside==total;
    }
    static void noCredit() {
        var home=deposits();
        var mill=CheckControl.business();
        advance(home,mill);
        assert Correspondents.clear(HOME,home,MILL,mill,false)==null;
        long total=home.census()+mill.census()+100;
        var shift=CheckControl.mill(mill,17,26);
        shift.run(CheckControl.day(4));
        assert shift.purses.get("n-smith")==0 && shift.stock.get("ore")==1 && shift.stock.get("ingots")==0;
        assert home.cash(BANK)==30 && mill.cash(BANK)==16;
        home.day=mill.day=7;
        settle(home);
        settle(mill);
        assert receipts(home)==27 && !home.firm(2).failed && !mill.firm(2).failed;
        assert home.census()+mill.census()+shift.treasury==total;
    }
    static void competition() {
        var home=deposits();
        var mill=CheckControl.business();
        advance(home,mill);
        home.change(HOARD,CASH,17);
        var pair=Correspondents.clear(HOME,home,MILL,mill,true);
        assert pair.source().branches.owed(2);
        home.change(HOARD,CASH,5);
        pair=Correspondents.clear(HOME,home,MILL,mill,true);
        assert pair.source().branches.owed(1);
        var x=deposits();
        x.firm(2).director="p-manager";
        var draft=x.draft();
        draft.act("p-manager",0,draft.revision,"manage 2 branch 8");
        String preview=TradingDesk.review(x,draft,"p-manager","manage 2 branch 8",0,0);
        assert preview.contains("today "+DeskMoney.amount(8)) && preview.contains("depositors unpaid");
    }
    public static void main(String[] args) {
        noCredit();
        run(true,true,false);
        System.out.println("PASS same demand and treasury, missing loan leaves the smith idle and savings intact");
        run(true,false,false);
        System.out.println("PASS solvent remote issuer, closed road strands cash, local deposit default and later recovery");
        run(false,true,args.length>0);
        System.out.println("PASS remote factory default passes through a resident bank, ingot sale restores deposits once");
        competition();
        System.out.println("PASS branch lenders compete on available funds after courier arrival, director previews deposit risk");
    }
}
