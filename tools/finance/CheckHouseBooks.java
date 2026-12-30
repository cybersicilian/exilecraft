package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;

public final class CheckHouseBooks {
    public static void main(String[] args) {
        var id=new UUID(50,2);
        var h=HouseBooks.key(id);
        var b=new Exchange();
        b.day=2;
        b.change("p-warden",CASH,70);
        var before=b.draft();
        long purse=b.act(h,100,0,"deposit 60");
        assert purse==40 && b.cash(h)==60 && b.cash("p-warden")==70;
        assert TradingDesk.review(before,b,h,"deposit 60",100,purse).contains("On disband");
        b.act(h,purse,b.revision,"found bank 20");
        var s=TradingDesk.read(TradingDesk.view(b,h,0,"Port",purse,List.of("Private"),0,true).encode());
        assert s.house() && s.equityOnly() && s.accounts().equals(List.of(0,2)) && s.vault()==19;
        assert s.heirs().isEmpty() && !s.encode().contains(id.toString());
        assert Products.create(s,"c2").stream().noneMatch(f->f.verb().contains("offer"));
        assert !TradingDesk.view(b,"p-warden",0,"Port",70,List.of()).accounts().contains(2);
        try { TradingDesk.view(b,h,0,"Port",purse,List.of()); throw new AssertionError(); }
        catch(IllegalArgumentException expected) { assert b.cash(h)==19; }
        for(String instruction:List.of("will p"+id,"offer loan c2 1 1 1 4","offer put c2 1 3 1 7","subscribe 5")) {
            try { b.draft().act(h,purse,b.revision,instruction); throw new AssertionError(); }
            catch(IllegalArgumentException expected) { assert b.census()+purse==170; }
        }
        b.quotes.put("ore",2L);
        for(boolean buy:List.of(true,false)) {
            var trial=b.draft();
            if(!buy) trial.change(h,"ore",1);
            try { trial.spot(h,"ore",1,2,2,20,buy); throw new AssertionError(); }
            catch(IllegalArgumentException expected) { assert trial.cash(h)==19 && trial.get(h,"ore")== (buy?0:1); }
        }
        b.act(h,purse,b.revision,"manage 2 offer savings beads 1 8 1 5");
        b.act("p-warden",0,b.revision,"take "+(b.next-1));
        assert b.cash("p-warden")==62 && b.cash("f2")==48 && b.cash(h)==19;
        b.act(h,purse,b.revision,"buy c2 1 5");
        assert b.cash(h)==14;
        b=b.draft();
        b.houses.reconcile(b,id::equals);
        assert b.manages(h,2) && b.get(h,"c2")==2;
        b.houses.reconcile(b,k->false);
        assert !b.hasEstate(h) && !b.manages(h,2) && b.cash(TOWN)==19 && b.get(TOWN,"c2")==2;
        assert b.firm(2).director.equals(TOWN) && b.cash("f2")==48;
        b=b.draft();
        b.houses.reconcile(b,k->false);
        b.day=7;
        Contracts.settle(b);
        assert b.cash("p-warden")==71 && b.cash("f2")==39 && b.cash(TOWN)==19;
        assert !b.bulletin().contains(id.toString()) && b.census()+purse==170;
        b.audit();
        System.out.println("PASS house equity, separate Ledger, controlled bank accepts personal deposit, dissolution cancels bids and preserves service");
    }
}
