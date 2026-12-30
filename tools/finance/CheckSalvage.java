package com.cybersicilian.exile_commons.finance;

import java.util.*;
import static com.cybersicilian.exile_commons.finance.Exchange.*;
import static com.cybersicilian.exile_commons.finance.Contracts.*;

public final class CheckSalvage {
    static Exchange start(String leader,String director) {
        var b=new Exchange();
        b.day=1;
        b.change(leader,CASH,41);
        b.change(director,CASH,61);
        b.found(leader,Trade.VENTURE,20);
        b.found(director,Trade.FACTORY,30);
        b.quotes.put("ore",5L);
        return b;
    }
    static MarketDay shift(Exchange b,int day,boolean lost,boolean hungry) {
        var m=new MarketDay(b);
        m.local=true;
        m.stock.put("grain",1L);
        m.stock.put("ore",0L);
        m.stock.put("ingots",0L);
        m.prices.putAll(Map.of("grain",1L,"ore",5L,"ingots",13L));
        for(String trade:List.of("miner","smith"))
            m.people.add(new MarketDay.Resident("n-"+trade,0,2,40,!hungry,trade,0));
        long salt=0;
        while((new Random(salt^(2L<<32)^day*7919L).nextInt(100)<5)!=lost) salt++;
        m.run(new MarketDay.Conditions(day,90,false,false,1,salt));
        return m;
    }
    static void run(boolean backed,boolean loss,boolean export) {
        var b=start("n-leader","n-forge");
        if(!backed) b.firm(5).reserve=45;
        var repeat=b.draft();
        long supply=b.census();
        var m=shift(b,2,loss,false);
        var other=shift(repeat,2,loss,false);
        assert b.save().equals(repeat.save()) && m.purses.equals(other.purses);
        long paid=m.purses.values().stream().mapToLong(Long::longValue).sum();
        assert paid+m.treasury+b.census()==supply;
        assert m.stock.get("grain")==0;
        var result=b.writs.last("f2");
        if(!backed) {
            assert result==null && paid==2 && b.get("f5","ingots")==0;
        } else if(loss) {
            assert result.result()==Expeditions.Outcome.LOST && paid==2 && b.get("f5","ore")==0;
            assert b.cash("f5")==61 && b.total("ore")==0;
        } else {
            assert result.result()==Expeditions.Outcome.ASSAY && result.award()==15;
            assert result.wages()==3 && paid==7 && b.get("f5","ingots")==1;
            assert b.get("f5","ore")==2 && b.get("f2","ore")==2 && b.firm(5).inputs==15;
            assert b.firm(2).income==15 && b.firm(2).fees==3 && b.firm(2).wages==5;
            if(export) System.out.println("ASSAY "+b.bulletin());
        }
        assert b.deals.values().stream().noneMatch(Salvage::ore);
        assert !b.bulletin().contains("n-leader");
        b.audit();
    }
    static Exchange signed() {
        var b=start("p-venture","p-mill");
        var s=TradingDesk.view(b,"p-mill",5,"Port",0,List.of());
        var form=Products.create(s,"c2").stream().filter(f->f.label().equals("Expedition Writ")).findFirst().orElseThrow();
        String order="manage 5 "+form.instruction(new int[]{1,1,16,2,5});
        var original=b.draft();
        b.act("p-mill",0,b.revision,order);
        assert TradingDesk.review(original,b,"p-mill",order,0,0).contains("3 fresh ore");
        var open=TradingDesk.view(b,"p-venture",2,"Port",0,List.of()).claims().getFirst();
        assert open.terms().contains("3 fresh ore") && open.action().equals("Take");
        original=b.draft();
        b.act("p-venture",0,b.revision,"manage 2 "+open.instruction());
        assert TradingDesk.review(original,b,"p-venture","manage 2 "+open.instruction(),0,0).contains("Crew bonus 4");
        assert !b.writs.carries("p-venture") && !b.writs.witness(b,"p-venture",1,true,false,false);
        return b.draft();
    }
    public static void main(String[] args) {
        run(false,false,false);
        run(true,true,false);
        run(true,false,args.length>0);
        System.out.println("PASS offline forge finances fresh ore, three delivered, one ingot and seven wages vs no ingot and two wages, casualty refund and replay");
        var b=signed();
        b.change("f2","ore",3);
        shift(b,2,false,true);
        assert Salvage.signed(b,"f2")!=null && b.get("f2","ore")==3;
        var idle=b.draft();
        idle.day=6;
        settle(idle);
        assert idle.cash("f5")==62 && idle.writs.last("f2").result()==Expeditions.Outcome.LAPSED;
        var old=Salvage.signed(b,"f2");
        var m=shift(b,4,false,false);
        assert b.writs.last("f2").result()==Expeditions.Outcome.ASSAY && b.get("f2","ore")==4;
        assert m.stock.get("ore")==1 && b.get("f5","ore")==2;
        try { Salvage.close(b,old,b.firm(2),b.firm(2).clerk,5); throw new AssertionError(); }
        catch(IllegalArgumentException expected) { b.audit(); }
        System.out.println("PASS both graphical ore writ tickets, separate quest proof, hungry crew, expiry, guild priority, reload and double filing denial");
    }
}
