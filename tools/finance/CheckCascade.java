package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

public final class CheckCascade {
    private static Exchange opening() {
        var b=new Exchange();
        b.day=1;
        for(String p:List.of("n-trader","n-bank","n-forge","p-depositor","p-buyer")) b.change(p,CASH,40);
        b.found("n-trader",Trade.TRADER,1);
        b.found("n-bank",Trade.BANK,1);
        b.found("n-forge",Trade.FACTORY,14);
        b.quotes.put("ore",10L);
        offer(b,"f5",Kind.SAVINGS,CASH,1,8,1,2);
        take(b,"p-depositor",b.deals.get(b.next-1));
        offer(b,"f2",Kind.BOND,CASH,1,8,1,1);
        take(b,"f5",b.deals.get(b.next-1));
        b.change("n-miner","ore",1);
        b.send("n-miner","f2","ore",1);
        b.pay("f2","n-miner",10);
        b.firm(2).inputs=10;
        b.day=2;
        settle(b);
        assert b.firm(5).missed==0 && b.estates.due(2)==9 && b.census()==200;
        return b.draft();
    }
    private static MarketDay shift(Exchange b,boolean staffed) {
        var m=new MarketDay(b);
        m.local=true;
        m.prices.putAll(Map.of("ore",10L,"ingots",16L));
        m.stock.put("ore",0L);
        m.stock.put("ingots",0L);
        m.people.add(new MarketDay.Resident("n-smith",0,2,60,true,"smith",0));
        if(!staffed) m.onDuty.add("n-smith");
        m.run(new MarketDay.Conditions(3,95,false,false,1,81));
        assert b.census()+m.purses.get("n-smith")+m.treasury==200;
        return m;
    }
    static String ticket(Exchange b) {
        var s=TradingDesk.read(TradingDesk.view(b,"p-buyer",0,"Port",0,List.of()).encode());
        assert s.lots().size()==1;
        var lot=s.lots().getFirst();
        assert lot.available()==1 && lot.each()==8 && lot.issuer()==2;
        return Products.receiver(lot).instruction(new int[]{1});
    }
    public static void main(String[] args) {
        var b=opening();
        var failed=b.draft();
        var replay=b.draft();
        var m=shift(b,true);
        shift(replay,true);
        assert b.save().equals(replay.save());
        assert b.get("f8","ingots")==1 && b.total("ore")==0 && m.purses.get("n-smith")==2;
        assert b.firm(8).inputs==8 && b.cash("p-depositor")==41 && b.cash("f5")==1;
        assert b.estates.due(2)==1 && b.estates.due(5)==0 && b.firms.get(2).proceeds==8;
        assert !b.bulletin().contains("p-depositor");
        if(args.length>0) System.out.println("CASCADE "+b.bulletin());
        var idle=shift(failed,false);
        assert idle.purses.get("n-smith")==0 && failed.firms.get(5).failed;
        assert failed.cash("p-depositor")==34 && failed.get("f2","ore")==1 && failed.estates.due(5)==7;
        System.out.println("PASS staffed factory purchases one receiver lot and prevents bank failure, unstaffed control loses seven on deposit");
        var draft=failed.draft();
        String order=ticket(failed);
        draft.act("p-buyer",0,failed.revision,order);
        assert TradingDesk.review(failed,draft,"p-buyer",order,0,0).contains("1 ore × "+DeskMoney.amount(8)+" = "+DeskMoney.amount(8));
        assert draft.cash("p-buyer")==32 && draft.get("p-buyer","ore")==1;
        assert ReceiverSales.list(draft).isEmpty();
        try { draft.act("p-buyer",0,draft.revision,order); throw new AssertionError(); }
        catch(IllegalArgumentException expected) { assert draft.census()==200; }
        draft=draft.draft();
        draft.day=4;
        settle(draft);
        assert draft.cash("p-depositor")==41 && draft.estates.due(5)==0;
        assert draft.firms.get(5).failed && draft.estates.due(2)==1 && draft.total("ore")==1;
        draft.audit();
        System.out.println("PASS graphical final sale and rejection of resale, recovered bond pays outstanding depositor once, failed bank stays shut");
    }
}
