package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

public final class CheckCrown {
    static void trial(String mode,boolean export) {
        var b=CheckControl.business();
        int rival=mode.equals("rival")?CheckControl.found(b,"n-private",Trade.BANK,20):0;
        if(mode.equals("failed")) {
            int old=CheckControl.found(b,"p-lost",Trade.BANK,10);
            b.firm(old).association=Associations.Charter.CROWN;
            for(var o:List.copyOf(b.orders.values())) if(o.who().equals("f"+old)) b.cancel(o.who(),o.id());
            b.firms.get(old).failed=true;
        }
        offer(b,"f2",Kind.BOND,CASH,1,8,1,6);
        int loan=b.next-1;
        var m=CheckControl.mill(b,17,26);
        m.treasury=mode.equals("poor")?120:150;
        m.crownSeat=!mode.equals("outside");
        m.shortage=mode.equals("hungry");
        if(mode.equals("plague")) Perils.record(b,Perils.Cause.PLAGUE,2,0);
        if(mode.equals("war")) Perils.record(b,Perils.Cause.WAR,2,0);
        if(mode.equals("busy")) m.onDuty.add("n-smith");
        long total=b.census()+m.treasury;
        m.run(CheckControl.day(3));
        boolean granted=mode.equals("royal");
        boolean funded=granted || rival!=0;
        assert m.stock.get("ingots")== (funded?1:0):mode;
        assert m.purses.get("n-smith")== (funded?2:0):mode;
        assert m.treasury==(mode.equals("poor")?120:150)-(granted?21:0)-(funded?9:0):mode;
        assert b.census()+m.treasury+m.purses.get("n-smith")==total;
        var banks=b.firms.values().stream().filter(f->!f.failed && f.association==Associations.Charter.CROWN).toList();
        assert banks.size()==(granted?1:0);
        if(!granted) {
            if(rival!=0) assert b.deals.get(loan).holder().equals("f"+rival);
            return;
        }
        var bank=banks.getFirst();
        assert b.get(TOWN,"c"+bank.id)==2 && bank.director.equals(TOWN);
        long clearing=Banking.counter(b,"f2").id==bank.id?1:0;
        assert b.cash(bank.key())==12+clearing && b.deals.get(loan).holder().equals(bank.key());
        assert b.cash(HOARD)==4-clearing && b.cash("f2")==30;
        String report=b.bulletin();
        assert report.contains("CROWN") && !report.contains("n-smith") && !report.contains("p-original");
        if(export) System.out.println("CROWN "+report);
        b=b.draft();
        b.day=8;
        settle(b);
        assert b.cash(bank.key())==21+clearing && b.firm(bank.id).earnings()==1+clearing;
        offer(b,TOWN,Kind.SOVEREIGN,CASH,1,5,1,4);
        assert !Banking.accepts(b,b.firm(bank.id),b.deals.get(b.next-1));
        assert b.census()+m.treasury+2==total;
    }
    public static void main(String[] args) {
        trial("royal",args.length>0);
        System.out.println("PASS kingdom seat subscribes actual treasury shares, funds a shift and collects interest without self-financing");
        for(String mode:List.of("outside","poor","hungry","busy","failed","rival","war","plague")) trial(mode,false);
        System.out.println("PASS no royal charter outside the seat, with thin reserves, hunger, no labour, a past failure or private credit");
    }
}
